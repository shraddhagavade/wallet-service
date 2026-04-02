# Wallet Service

Spring Boot 3 wallet service implementing the PDF task requirements:

- `POST /api/v1/wallet` to deposit or withdraw against an existing wallet
- `GET /api/v1/wallets/{walletId}` to fetch the current balance
- PostgreSQL persistence with Liquibase migrations
- Dockerized app + database launched with Docker Compose
- Integration tests covering endpoints and concurrent updates

## API

### Apply operation

```http
POST /api/v1/wallet
Content-Type: application/json

{
  "walletId": "550e8400-e29b-41d4-a716-446655440000",
  "operationType": "DEPOSIT",
  "amount": 1000.00
}
```

### Fetch wallet

```http
GET /api/v1/wallets/550e8400-e29b-41d4-a716-446655440000
```

## Concurrency approach

Updates for the same wallet are executed inside a transaction using a pessimistic write lock
(`SELECT ... FOR UPDATE` via JPA). This serializes concurrent modifications per wallet and
prevents lost updates or accidental negative balances under load.

## Local run

```bash
mvn clean test
mvn clean package
docker compose up --build
```

## Configuration

Application and database settings are environment-driven. Useful variables:

- `APP_PORT`
- `POSTGRES_PORT`
- `POSTGRES_DB`
- `POSTGRES_USER`
- `POSTGRES_PASSWORD`
- `DB_POOL_SIZE`
- `DB_MIN_IDLE`
- `DB_CONNECTION_TIMEOUT_MS`
- `DB_VALIDATION_TIMEOUT_MS`

## Test Results

The service was verified locally with:
- successful application startup on port `8080`
- successful `GET /api/v1/wallets/{walletId}`
- successful `POST /api/v1/wallet` for deposit and withdraw
- proper error responses for invalid requests, wallet not found, and insufficient funds
- PostgreSQL running in Docker
- Liquibase migration applied successfully

## Screenshots

### Application startup
![Application startup](docs/screenshots/app-started.png)

### Get wallet
![Get wallet](docs/screenshots/get-wallet.png)

### Deposit wallet
![Deposit wallet](docs/screenshots/deposit-wallet.png)

### Error response
![Error response](docs/screenshots/error-response.png)
