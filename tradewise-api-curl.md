# TradeWise API Gateway cURL

Set the gateway URL and a JWT first. Registration, login, refresh, and AI health are public; the other HTTP requests need a bearer token. The gateway adds `X-User-Id` from the JWT, so do not set that header yourself.

```bash
BASE_URL="http://localhost:8080"
TOKEN="paste-jwt-here"
```

## Users

```bash
curl -X POST "$BASE_URL/api/v1/users/register" -H "Content-Type: application/json" -d '{"email":"user@example.com","password":"change-me","firstName":"Jane","lastName":"Doe","initialDeposit":10000}'
```

```bash
curl -X POST "$BASE_URL/api/v1/users/login" -H "Content-Type: application/json" -d '{"email":"user@example.com","password":"change-me"}'
```

```bash
curl -X POST "$BASE_URL/api/v1/users/refresh" -H "Content-Type: application/json" -d '{"refreshToken":"paste-refresh-token-here"}'
```

```bash
curl "$BASE_URL/api/v1/users/me" -H "Authorization: Bearer $TOKEN"
```

```bash
curl -X POST "$BASE_URL/api/v1/users/USER_ID/funds/add?amount=1000" -H "Authorization: Bearer $TOKEN"
```

## Market data

```bash
curl "$BASE_URL/api/v1/market/stocks" -H "Authorization: Bearer $TOKEN"
curl "$BASE_URL/api/v1/market/stocks/AAPL" -H "Authorization: Bearer $TOKEN"
curl "$BASE_URL/api/v1/market/stocks/list" -H "Authorization: Bearer $TOKEN"
```

## Orders

```bash
curl -X POST "$BASE_URL/api/v1/orders" -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"symbol":"AAPL","type":"BUY","quantity":1}'
curl "$BASE_URL/api/v1/orders?page=0&size=10" -H "Authorization: Bearer $TOKEN"
curl "$BASE_URL/api/v1/orders/ORDER_ID" -H "Authorization: Bearer $TOKEN"
```

## Portfolio

```bash
curl "$BASE_URL/api/v1/portfolio/me" -H "Authorization: Bearer $TOKEN"
```

## AI chat

```bash
curl -X POST "$BASE_URL/api/v1/ai/sessions" -H "Authorization: Bearer $TOKEN"
curl -X POST "$BASE_URL/api/v1/ai/sessions/SESSION_ID/messages" -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"text":"Summarize my portfolio."}'
curl -X DELETE "$BASE_URL/api/v1/ai/sessions/SESSION_ID" -H "Authorization: Bearer $TOKEN"
curl "$BASE_URL/api/v1/ai/health"
```

## WebSocket

The gateway also has `/ws/**` for WebSocket upgrades, which is not a cURL HTTP endpoint. Connect with a WebSocket client to `ws://localhost:8080/ws/...`; the concrete path depends on the market-data WebSocket handler.
