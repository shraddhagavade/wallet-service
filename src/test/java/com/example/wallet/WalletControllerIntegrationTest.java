package com.example.wallet;

import com.example.wallet.domain.Wallet;
import com.example.wallet.repository.WalletRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WalletControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        walletRepository.deleteAll();
    }

    @Test
    void shouldDepositAndReturnUpdatedBalance() throws Exception {
        UUID walletId = UUID.randomUUID();
        walletRepository.save(new Wallet(walletId, new BigDecimal("100.00")));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "walletId": "%s",
                                  "operationType": "DEPOSIT",
                                  "amount": 25.00
                                }
                                """.formatted(walletId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(walletId.toString()))
                .andExpect(jsonPath("$.balance").value(125.00));

        mockMvc.perform(get("/api/v1/wallets/{walletId}", walletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(125.00));
    }

    @Test
    void shouldReturnConflictWhenFundsAreInsufficient() throws Exception {
        UUID walletId = UUID.randomUUID();
        walletRepository.save(new Wallet(walletId, new BigDecimal("50.00")));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "walletId": "%s",
                                  "operationType": "WITHDRAW",
                                  "amount": 75.00
                                }
                                """.formatted(walletId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Insufficient funds for wallet " + walletId));
    }

    @Test
    void shouldReturnNotFoundWhenWalletDoesNotExist() throws Exception {
        UUID walletId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/wallets/{walletId}", walletId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Wallet not found: " + walletId));
    }

    @Test
    void shouldReturnBadRequestForInvalidJson() throws Exception {
        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"walletId\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request validation failed"));
    }

    @Test
    void shouldSerializeConcurrentUpdatesForSameWallet() throws Exception {
        UUID walletId = UUID.randomUUID();
        walletRepository.save(new Wallet(walletId, new BigDecimal("100.00")));

        int parallelRequests = 20;
        ExecutorService executor = Executors.newFixedThreadPool(parallelRequests);
        CountDownLatch ready = new CountDownLatch(parallelRequests);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < parallelRequests; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return mockMvc.perform(post("/api/v1/wallet")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("""
                                            {
                                              "walletId": "%s",
                                              "operationType": "DEPOSIT",
                                              "amount": 10.00
                                            }
                                            """.formatted(walletId)))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                }));
            }

            ready.await();
            start.countDown();

            for (Future<Integer> future : futures) {
                assertThat(future.get()).isEqualTo(200);
            }
        } finally {
            executor.shutdownNow();
        }

        String responseBody = mockMvc.perform(get("/api/v1/wallets/{walletId}", walletId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(objectMapper.readTree(responseBody).get("balance").decimalValue())
                .isEqualByComparingTo("300.00");
    }
}
