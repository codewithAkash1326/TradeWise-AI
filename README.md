# TradeWise AI

TradeWise is a locally runnable trading application made of a Spring Cloud API Gateway, Java services for users, market data, orders, and portfolios, plus an AI chat service and a private MCP tool server. The gateway is the client entry point: Postman and other clients send requests to port `8080`; the gateway forwards requests to the relevant service and validates JWTs on protected routes.

## Services and ports

| Component | Local address | Purpose |
| --- | --- | --- |
| API Gateway | `http://localhost:8080` | Public HTTP API entry point and JWT validation |
| User service | `http://localhost:8081` | Registration, login, token refresh, profile, and funds |
| Market data service | `http://localhost:8082` | Stock list and current prices; also backs market WebSocket traffic |
| Order service | `http://localhost:8083` | Place and retrieve orders |
| Portfolio service | `http://localhost:8084` | Retrieve the signed-in user's holdings and portfolio summary |
| Notification service | `http://localhost:8085` | Kafka consumer; no public HTTP API is configured in the gateway |
| AI service | `http://localhost:8000` | Authenticated chat sessions and messages |
| MCP server | `http://127.0.0.1:8001/mcp` | Private tools used by the AI service; not a public gateway route |
| MySQL | `localhost:3306` | Relational data for the Java services |
| AI PostgreSQL | `localhost:5433` | AI chat session/message data and LangGraph checkpoints |
| Redis | `localhost:6379` | Market-data cache and related service use |
| Kafka | `localhost:9092` | Order and portfolio events, plus notifications |
| Qdrant | `localhost:6333` | Vector index for the customer guide used by MCP |

The gateway routes are configured in `api-gateway/src/main/resources/application.yaml`. This project uses the Spring Cloud Gateway WebFlux starter and its current route property prefix, `spring.cloud.gateway.server.webflux.routes`.

## Requirements

- Java 21
- Python 3.11 or newer
- Docker Desktop with Docker Compose
- A Groq API key for AI chat
- A base64-encoded JWT signing secret shared by the gateway and user service

## Environment configuration

Create a root `.env` file in the project folder. Python services load it directly, and Docker Compose uses it for container settings. Spring services do not automatically read `.env`; export the Spring variables in each PowerShell window before starting the Java service.

Example values (replace secrets with your own):

```dotenv
MYSQL_ROOT_PASSWORD=replace-with-your-mysql-password
AI_POSTGRES_PASSWORD=replace-with-your-ai-database-password
JWT_SECRET=replace-with-a-base64-encoded-secret-of-at-least-32-bytes
GROQ_API_KEY=replace-with-your-groq-api-key
MCP_SERVICE_TOKEN=replace-with-a-long-random-private-token

# Required by order-service and portfolio-service for their internal Java calls.
USER_SERVICE_URL=http://localhost:8081
MARKET_SERVICE_URL=http://localhost:8082
PORTFOLIO_SERVICE_URL=http://localhost:8084

# Optional; these match the local defaults.
DATABASE_URL=postgresql+asyncpg://tradewise:replace-with-your-ai-database-password@localhost:5433/tradewise_ai
MCP_URL=http://localhost:8001/mcp
QDRANT_URL=http://localhost:6333
ORDER_SERVICE_URL=http://localhost:8083
IDLE_MINUTES=15
```

`JWT_SECRET` must be valid Base64 because the gateway decodes it before validating tokens. Use the same value for the gateway and user service. The `DATABASE_URL` password must match `AI_POSTGRES_PASSWORD`; URL-encode special characters in the password if needed. Keep `MCP_SERVICE_TOKEN` private. The AI service sends it to the MCP server; it is not a Postman credential.

For PowerShell, set Spring variables in each Java service terminal. Example (use the values from your `.env`):

```powershell
$env:MYSQL_ROOT_PASSWORD = "your-mysql-password"
$env:JWT_SECRET = "your-base64-jwt-secret"
$env:USER_SERVICE_URL = "http://localhost:8081"
$env:MARKET_SERVICE_URL = "http://localhost:8082"
$env:PORTFOLIO_SERVICE_URL = "http://localhost:8084"
```

Each variable only applies to the current PowerShell window and processes started from it. The gateway and user service need `JWT_SECRET`; the Java services using MySQL need `MYSQL_ROOT_PASSWORD`; order and portfolio services also need their service URL variables listed above.

## Start the application locally

Start the infrastructure containers from the project root:

```powershell
docker compose up -d mysql redis kafka ai-postgres qdrant
```

Wait until the containers are healthy. Then start the Java services in separate PowerShell windows. In every Java window, set the required environment variables first, `cd` to the service folder, and run its Spring Boot app:

```powershell
cd user-service
.\mvnw.cmd spring-boot:run
```

```powershell
cd market-data-service
.\mvnw.cmd spring-boot:run
```

```powershell
cd portfolio-service
.\mvnw.cmd spring-boot:run
```

```powershell
cd order-service
.\mvnw.cmd spring-boot:run
```

```powershell
cd api-gateway
.\mvnw.cmd spring-boot:run
```

Start `notification-service` only if you want to run the Kafka notification consumer:

```powershell
cd notification-service
.\mvnw.cmd spring-boot:run
```

Run the AI service and MCP server in their own PowerShell windows. Both load the root `.env` file.

**AI service**

```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn main:app --reload --port 8000
```

**MCP server**

```powershell
cd mcp-server
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
python server.py
```

The MCP server creates the Qdrant collection from `mcp-server/documents/tradewise-customer-guide.pdf` when it starts. It embeds the guide locally, so the first startup may take longer while the embedding model is downloaded. The MCP server binds to `127.0.0.1` and is intended for local AI-service access, not direct client access.

Start order matters: infrastructure first, then Java services, then the AI and MCP services, and finally the gateway. The gateway can start earlier, but requests will fail until the destination service is listening. If Python reports a missing package, make sure the `.venv` is active in that terminal and install the service's `requirements.txt` there.

To stop a service, press `Ctrl+C` in its terminal. Stop the containers with:

```powershell
docker compose down
```

## API authentication and gateway behavior

Registration, login, refresh, and the AI health route are configured as public routes. Other HTTP API routes require:

```http
Authorization: Bearer <access-token>
```

The gateway validates the JWT using `JWT_SECRET`, reads the `userId` claim, and forwards it as `X-User-Id`. Do not manually supply `X-User-Id` in Postman. The AI service uses this forwarded identity to associate sessions with the signed-in user.

The gateway rejects paths containing `/internal/`. Internal portfolio and user endpoints are therefore not part of the public API. The MCP server is also not routed through the gateway; the AI service calls it with the private service token and forwarded user identity.

## Public HTTP API

All paths below are relative to `http://localhost:8080`.

### Users

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/users/register` | Public | Create an account. Body: `email`, `password`, `firstName`, `lastName`; optional `initialDeposit` (defaults to `10000`). |
| `POST` | `/api/v1/users/login` | Public | Authenticate with `email` and `password`; returns access and refresh tokens. |
| `POST` | `/api/v1/users/refresh` | Public | Exchange a `refreshToken` for refreshed authentication tokens. |
| `GET` | `/api/v1/users/me` | Bearer token | Return the authenticated user's profile. |
| `POST` | `/api/v1/users/{userId}/funds/add?amount=1000` | Bearer token | Add the specified amount to the user's funds. `amount` is a query parameter. |

### Market data

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/market/stocks` | Bearer token | List stocks with current prices. |
| `GET` | `/api/v1/market/stocks/{symbol}` | Bearer token | Get the current price for a symbol, such as `AAPL`. |
| `GET` | `/api/v1/market/stocks/list` | Bearer token | List available tradable stocks. |

### Orders

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/orders` | Bearer token | Place an order. Body: `symbol`, `type` (`BUY` or `SELL`), and `quantity` (at least 1). The gateway supplies the user identity. |
| `GET` | `/api/v1/orders?page=0&size=10` | Bearer token | List the authenticated user's orders. |
| `GET` | `/api/v1/orders/{orderId}` | Bearer token | Get one order, if it belongs to the authenticated user. |

### Portfolio

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/portfolio/me` | Bearer token | Return the authenticated user's holdings and portfolio totals. |

### AI chat

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/ai/sessions` | Bearer token | Create a chat session; response contains `session_id`. |
| `POST` | `/api/v1/ai/sessions/{sessionId}/messages` | Bearer token | Send a message. Body: `{"text":"Your question"}`; text must be 1–4000 characters. |
| `DELETE` | `/api/v1/ai/sessions/{sessionId}` | Bearer token | Close a session owned by the authenticated user. |
| `GET` | `/api/v1/ai/health` | Public | Check the AI service health through the gateway. |

The AI agent can read the user's portfolio and orders and search the customer guide. It does not place or cancel orders and does not provide personalized buy or sell advice. Sessions are owned by the authenticated user, and idle sessions are closed after `IDLE_MINUTES` (15 by default).

### WebSocket

The gateway has a JWT-protected `/ws/**` route forwarded to market data. The exact WebSocket endpoint depends on the market-data WebSocket handler. Connect using a WebSocket client and `ws://localhost:8080/ws/...`; ordinary HTTP cURL requests are not suitable for WebSocket upgrades.

## Postman

Import `tradewise-api.postman_collection.json` using **Postman → Import → Files**. Set the collection variables:

| Variable | Example | Meaning |
| --- | --- | --- |
| `baseUrl` | `http://localhost:8080` | Gateway URL. Do not add a trailing slash. |
| `token` | Your access JWT | Used by protected requests. |
| `sessionId` | Value returned by Create session | Used by AI message and close requests. |
| `orderId` | Value returned by Place order | Used by Get order. |
| `userId` | Your user ID | Used by Add funds. |

Register or log in first. Copy the access token from the auth response into `token`, then send the protected requests. The `tradewise-api-curl.md` file contains matching cURL examples.

## Data and service notes

- Java services use MySQL and create/update their tables with Hibernate at startup.
- Market data uses Redis and publishes price/order related events to Kafka.
- Portfolio consumes Kafka events and maintains holdings. Order processing calls the user, market, and portfolio Java services directly inside the backend network.
- AI chat data and LangGraph state use PostgreSQL. The AI service also calls the private MCP server for portfolio, order, and customer-guide tools.
- MCP exposes `get_my_holdings`, `get_my_orders`, and `search_knowledge_base` to the AI service. Each tool checks `MCP_SERVICE_TOKEN` and the forwarded user ID.
- The customer-guide collection is rebuilt from the configured PDF every time the MCP server starts.

## Troubleshooting

- **Gateway returns 404 for a known API path:** confirm the API Gateway was restarted after changes to `application.yaml`, and that it is using the current `spring.cloud.gateway.server.webflux.routes` configuration. Check that `baseUrl` is `http://localhost:8080` with no trailing slash.
- **Gateway cannot connect to a service:** start the target service and verify its configured port. Gateway routes forward user, market, order, portfolio, and AI requests to ports `8081`, `8082`, `8083`, `8084`, and `8000` respectively.
- **Gateway or user service fails during startup:** ensure `JWT_SECRET` is set in that PowerShell window and is valid Base64. The same value must be used by both services.
- **Java database connection fails:** make sure MySQL is running and `MYSQL_ROOT_PASSWORD` matches the container's root password.
- **Order or portfolio service fails to start:** set the required service URL variables (`USER_SERVICE_URL`, `MARKET_SERVICE_URL`, and `PORTFOLIO_SERVICE_URL`) in that service's PowerShell window.
- **AI service cannot connect to PostgreSQL or Qdrant:** start `ai-postgres` and `qdrant` with Docker Compose and confirm the connection values in `.env`.
- **AI chat cannot use MCP tools:** start the MCP server, confirm it listens on `127.0.0.1:8001`, and ensure `MCP_SERVICE_TOKEN` matches in both Python services.
- **MCP startup is slow:** the embedding model may need its first download, and the customer-guide PDF is indexed at startup.
