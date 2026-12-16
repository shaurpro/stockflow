# StockFlow

An order and inventory REST API in Java and Spring Boot. Products are stored across several warehouses. Each order is filled from as few warehouses as possible, and stock is never oversold, even when many customers order at once.

**Tech:** Java 21, Spring Boot 3.5, JdbcTemplate (plain SQL), H2 or PostgreSQL, JUnit 5

## Features

- **No overselling:** orders lock the stock rows they need inside one database transaction.
- **No deadlocks between orders:** every order locks products in increasing id order.
- **All or nothing:** if one product is unavailable, the whole order is undone.
- **Safe retries:** repeating a request with the same `Idempotency-Key` returns the original order.
- **Fewest warehouses:** a greedy algorithm with a heap picks the warehouses for each product.

## Run it

You need JDK 21 and Maven. IntelliJ IDEA includes Maven, so there you can open the folder and run `StockFlowApplication`.

```
mvn test
mvn spring-boot:run
```

The API starts at `http://localhost:8080` with an in-memory H2 database and three warehouses: 1 Delhi, 2 Mumbai, 3 Bengaluru. Data is lost when the app stops.

You can browse the tables at `http://localhost:8080/h2-console` with JDBC URL `jdbc:h2:mem:stockflow`, user `sa` and an empty password.

### With PostgreSQL

```
docker compose up -d
mvn spring-boot:run "-Dspring-boot.run.profiles=postgres"
```

## Endpoints

| Method and path | What it does | Success | Errors |
|---|---|---|---|
| `POST /products` | Create a product | 201 | 400, 409 duplicate SKU |
| `GET /products/{id}/stock` | Show stock per warehouse | 200 | 404 |
| `PUT /warehouses/{id}/stock` | Set the available quantity | 200 | 400, 404 |
| `POST /orders` | Place an order (needs `Idempotency-Key` header) | 201, or 200 for a repeat | 400, 404, 409 not enough stock |
| `GET /orders/{id}` | Read an order | 200 | 404 |
| `POST /orders/{id}/cancel` | Cancel and return the stock | 200 | 404, 409 already cancelled |

Ready-made requests are in [`requests.http`](requests.http). IntelliJ IDEA Ultimate runs that file directly, as does VS Code with the REST Client extension.

### Example

With 5 units in Delhi and 10 in Mumbai, order 12:

```
POST /orders
Idempotency-Key: demo-1

{"items": [{"productId": 1, "quantity": 12}]}
```

```
201 Created
Location: /orders/1

{"id": 1, "status": "PLACED", "createdAt": "2026-12-16T10:38:32.229046Z",
 "allocations": [{"productId": 1, "warehouseId": 1, "quantity": 2},
                 {"productId": 1, "warehouseId": 2, "quantity": 10}]}
```

Ordering 4 more is refused, because only 3 are left:

```
409 Conflict

{"status": 409, "error": "Conflict", "message": "Product 1: requested 4 but only 3 available"}
```

## Design

```
controller   HTTP and JSON only
    |
service      business rules, allocation algorithm, transactions
    |
repository   SQL only
    |
database     products, warehouses, stock, orders, allocations
```

**Placing an order**

1. Combine repeated products and sort them by id.
2. Start a transaction and insert the order. A unique key blocks duplicates.
3. For each product, lock its stock rows with `SELECT ... FOR UPDATE`.
4. Choose warehouses, reduce the stock and save the allocations.
5. Commit, which releases the locks. Any error undoes everything.

**Allocation** takes from the warehouse with the most stock first. For one product this always uses the fewest warehouses, because the k largest warehouses hold at least as much as any other k. Building the heap costs O(n), and each warehouse used costs O(log n).

## Tests

`mvn test` runs 16 tests:

- `WarehouseAllocatorTest`: the algorithm, including a comparison with brute force on 2000 random cases
- `OrderConcurrencyTest`: 50 threads competing for 10 units, opposite-order orders, duplicate requests and double cancels
- `ApiTest`: every endpoint, including its error cases

## Limits

- No login or user accounts.
- Warehouses are fixed at startup. There is no endpoint to add one.
- Each product is allocated separately, so an order with several products may use more warehouses in total than the best possible combination.
- Orders for the same product wait for each other. This keeps stock correct, but limits throughput for a very popular product.
