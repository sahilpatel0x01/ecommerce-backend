# E-Commerce Backend

A RESTful e-commerce backend built with **Java 21** and **Spring Boot 3**. It provides
secure, JWT-based authentication with role-based access for customers and administrators,
and REST APIs for managing products, categories, carts, and orders.

This project was built as a portfolio/learning project to practice building a production-style
Spring Boot REST API end to end.

## Tech stack

- Java 21, Spring Boot 3.4
- Spring Web (REST controllers)
- Spring Data JPA / Hibernate
- Spring Security + JSON Web Tokens (JJWT)
- Bean Validation (Jakarta Validation)
- MySQL (runtime database)
- H2 in-memory database (used by the test suite)
- JUnit 5, Spring Boot Test, MockMvc

## Features

- **Authentication & authorization** — register and log in; a signed JWT is returned and sent as
  a `Bearer` token on later requests. Two roles: `CUSTOMER` (default) and `ADMIN`.
- **Catalog** — products and categories. Anyone can browse; only an `ADMIN` can create, update,
  or delete catalog data.
- **Cart** — each customer has one cart; add items, remove items, view the cart with a running total.
- **Orders** — place an order from the cart (stock is checked and decremented, unit prices are
  captured at purchase time), view your own order history, and (as admin) list all orders and
  change an order's status.
- **Validation & error handling** — request bodies are validated, and a global exception handler
  returns a consistent JSON error shape for every error.

## Data model

```
User (1) ──── (1) Cart ──< CartItem >── Product >── Category
  │                                        │
  └──< Order ──< OrderItem >───────────────┘
```

- `User` — name, unique email, hashed password (BCrypt), role, created timestamp.
- `Category` — unique name, description.
- `Product` — name, description, price, stock quantity, category.
- `Cart` / `CartItem` — a customer's cart and its lines.
- `Order` / `OrderItem` — a placed order, its lines, total amount, status, created timestamp.
- `OrderStatus` — `PENDING`, `PAID`, `SHIPPED`, `DELIVERED`, `CANCELLED`.

## Running locally

### Prerequisites
- JDK 21
- Maven 3.9+
- MySQL 8 (or change the datasource settings)

### Configuration
Settings live in `src/main/resources/application.properties` and read from environment variables,
so **no credentials are committed**. Override as needed:

| Variable           | Purpose                               | Default (dev)                      |
|--------------------|---------------------------------------|------------------------------------|
| `DB_URL`           | JDBC URL                              | `jdbc:mysql://localhost:3306/ecommerce?createDatabaseIfNotExist=true` |
| `DB_USERNAME`      | DB user                               | `root`                             |
| `DB_PASSWORD`      | DB password                           | `root`                             |
| `JWT_SECRET`       | Base64 256-bit signing secret         | a placeholder — **set your own**   |
| `JWT_EXPIRATION_MS`| Token lifetime in ms                  | `86400000` (24h)                   |
| `ADMIN_EMAIL`      | Seed an admin on startup (optional)   | unset                              |
| `ADMIN_PASSWORD`   | Seed admin password (optional)        | unset                              |

### Start
```bash
mvn spring-boot:run
```
The API starts on `http://localhost:8080`.

To create an admin account on first run:
```bash
ADMIN_EMAIL=admin@shop.local ADMIN_PASSWORD='choose-a-strong-one' mvn spring-boot:run
```

### Tests
The test suite runs against an in-memory H2 database and needs no MySQL:
```bash
mvn test
```

## API overview

Base URL: `/api`

### Auth
| Method | Path             | Auth | Description                    |
|--------|------------------|------|--------------------------------|
| POST   | `/auth/register` | none | Register a customer, returns a JWT |
| POST   | `/auth/login`    | none | Log in, returns a JWT          |

### Products (read public, writes admin-only)
| Method | Path             | Auth  | Description                               |
|--------|------------------|-------|-------------------------------------------|
| GET    | `/products`      | none  | List products (`?categoryId=`, `?search=`, paged) |
| GET    | `/products/{id}` | none  | Get one product                           |
| POST   | `/products`      | admin | Create a product                          |
| PUT    | `/products/{id}` | admin | Update a product                          |
| DELETE | `/products/{id}` | admin | Delete a product                          |

### Categories (read public, writes admin-only)
| Method | Path               | Auth  | Description        |
|--------|--------------------|-------|--------------------|
| GET    | `/categories`      | none  | List categories    |
| GET    | `/categories/{id}` | none  | Get one category   |
| POST   | `/categories`      | admin | Create a category  |
| PUT    | `/categories/{id}` | admin | Update a category  |
| DELETE | `/categories/{id}` | admin | Delete a category  |

### Cart (authenticated customer)
| Method | Path                      | Description                 |
|--------|---------------------------|-----------------------------|
| GET    | `/cart`                   | View your cart              |
| POST   | `/cart/items`             | Add an item `{productId, quantity}` |
| DELETE | `/cart/items/{productId}` | Remove an item              |
| DELETE | `/cart`                   | Empty the cart              |

### Orders
| Method | Path                           | Auth     | Description                    |
|--------|--------------------------------|----------|--------------------------------|
| POST   | `/orders`                      | customer | Place an order from the cart   |
| GET    | `/orders`                      | customer | Your order history             |
| GET    | `/orders/{id}`                 | customer | One of your orders             |
| GET    | `/admin/orders`                | admin    | List all orders                |
| PUT    | `/admin/orders/{id}/status`    | admin    | Update an order's status       |

### Profile
| Method | Path         | Auth | Description               |
|--------|--------------|------|---------------------------|
| GET    | `/users/me`  | any  | The current user's profile |

## Example

```bash
# Register
curl -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"name":"Sam","email":"sam@example.com","password":"secret123"}'

# Response: {"token":"<jwt>","tokenType":"Bearer","email":"sam@example.com","role":"CUSTOMER"}

# Use the token
curl http://localhost:8080/api/users/me -H "Authorization: Bearer <jwt>"
```

A ready-to-import Postman collection is in [`docs/ecommerce-backend.postman_collection.json`](docs/ecommerce-backend.postman_collection.json).
It saves the JWT from login/register into a collection variable automatically.

## Project structure

```
src/main/java/com/sahil/ecommerce
├── config        # Security configuration, startup admin seeding
├── controller    # REST controllers
├── dto           # Request/response records
├── entity        # JPA entities
├── exception     # Custom exceptions + global handler
├── repository    # Spring Data JPA repositories
├── security      # JWT service, auth filter, user details
└── service       # Business logic
```

