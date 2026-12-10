# TradeWise AI

TradeWise AI is a microservices-based trading platform project. The repository contains Spring Boot services for API routing, users, market data, orders, portfolios, and notifications, plus an `ai-service` directory. MySQL, Redis, and Kafka are provided as local development dependencies through Docker Compose.

## Repository layout

| Directory | Purpose |
| --- | --- |
| `api-gateway/` | Spring Cloud Gateway application |
| `user-service/` | Registration, login, user profiles, and user funds |
| `market-data-service/` | Stock list and current price endpoints |
| `order-service/` | Order service module |
| `portfolio-service/` | Portfolio service module |
| `notification-service/` | Notification service module |
| `ai-service/` | Reserved for the AI service (currently no implementation) |
| `docker-compose.yml` | Local MySQL, Redis, and Kafka infrastructure |

## Prerequisites

- Docker Desktop with Docker Compose
- Java 21
- PowerShell (commands below use the Windows Maven wrapper scripts)

## Configuration

The Spring services read database and JWT secrets from environment variables. Create a `.env` file in the repository root (it is ignored by Git) with local development values:

```dotenv
MYSQL_ROOT_PASSWORD=choose-a-local-password
JWT_SECRET=replace-with-a-long-random-secret
```

Keep real credentials out of source control. The supplied Compose file uses `MYSQL_ROOT_PASSWORD` for the MySQL container; the user and market data services use it to connect to MySQL. The user service also requires `JWT_SECRET`.

## Start local infrastructure

From the repository root:

```powershell
docker compose up -d
docker compose ps
```

This starts MySQL on port `3306`, Redis on `6379`, and Kafka on `9092`. Data for MySQL is persisted in the `mysql-data` Docker volume.

## Run the services

The Compose file starts infrastructure only. Run each implemented Spring Boot service in a separate terminal from its module directory. For example:

```powershell
cd user-service
.\mvnw.cmd spring-boot:run
```

The user service listens on `http://localhost:8081`; the market data service listens on `http://localhost:8082`. To start another Spring module, change into its directory and run `.\mvnw.cmd spring-boot:run`. The gateway, order, portfolio, and notification modules do not currently declare server ports or routes in their checked-in `application.yaml` files.

## Available endpoints

These endpoints are exposed directly by the service modules:

### Users — `http://localhost:8081`

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/v1/users/register` | Register a user |
| `POST` | `/api/v1/users/login` | Log in |
| `GET` | `/api/v1/users/me` | Get the user identified by the `X-User-Id` header |
| `POST` | `/api/v1/users/{userId}/funds/add?amount={amount}` | Add funds |

### Market data — `http://localhost:8082`

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/api/v1/market/stocks` | Get stocks with current prices |
| `GET` | `/api/v1/market/stocks/{symbol}` | Get a stock price |
| `GET` | `/api/v1/market/stocks/list` | List available stocks |

## Stop infrastructure

```powershell
docker compose down
```

To also remove the persisted MySQL volume, run `docker compose down -v`.
