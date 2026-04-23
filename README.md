# 🏋️ Fitness Microservices Backend

Production-oriented backend for a fitness platform built as independent Spring Boot microservices.  
The system separates identity/profile management, activity tracking, and AI-powered recommendations behind a secured API Gateway, with centralized configuration and service discovery for resilient distributed deployment.

## 🧭 Architecture Overview

This repository follows a classic Spring Cloud microservices topology:

- `configserver` provides centralized runtime configuration from `classpath:/config`.
- `eureka` is the service registry for dynamic discovery.
- `gateway` is the single secured ingress point (JWT resource server + route orchestration).
- Domain services (`userservice`, `activityservice`, `aiservice`) register with Eureka and load config from Config Server.

Communication patterns:

- Synchronous: Gateway routes external requests to services; `activityservice` and `gateway` call `userservice` via load-balanced `WebClient` (`http://USER-SERVICE`).
- Asynchronous: `activityservice` publishes events to RabbitMQ topic exchange; `aiservice` consumes and persists recommendations.

Distributed system concepts in use: service discovery, centralized config, API gateway, async event processing, and independent data stores per service.

## 🧩 Services Breakdown

### `userservice` (port `8081`)
- Purpose: user registration, profile retrieval, and identity validation.
- Responsibilities:
  - `POST /api/users/register`
  - `GET /api/users/{userId}`
  - `GET /api/users/{userId}/validate`
- Tech:
  - Spring Boot + Spring MVC
  - Spring Data JPA
  - PostgreSQL
  - Eureka Client + Config Client

### `activityservice` (port `8082`)
- Purpose: track user fitness activities.
- Responsibilities:
  - `POST /api/activities`
  - `GET /api/activities`
  - `GET /api/activities/{activityId}`
  - Validates user via `userservice`
  - Publishes activity events to RabbitMQ (`fitness.exchange` / `activity.tracking`)
- Tech:
  - Spring Boot + Spring MVC
  - Spring Data MongoDB
  - Spring AMQP (RabbitMQ)
  - WebClient (load-balanced)
  - Eureka Client + Config Client

### `aiservice` (port `8083`)
- Purpose: generate and serve AI recommendations from tracked activities.
- Responsibilities:
  - Consumes activity events with `@RabbitListener`
  - Calls Gemini API and parses structured response
  - Persists recommendations
  - Exposes:
    - `GET /api/recommendations/user/{userId}`
    - `GET /api/recommendations/activity/{activityId}`
- Tech:
  - Spring Boot (web + reactive client usage)
  - Spring Data MongoDB
  - Spring AMQP (RabbitMQ)
  - WebClient
  - Gemini API integration (`GEMINI_API_URL`, `GEMINI_API_KEY`)
  - Eureka Client + Config Client

### `gateway` (port `8080`)
- Purpose: secure entrypoint and API routing.
- Responsibilities:
  - Routes:
    - `/api/users/**` → `lb://USER-SERVICE`
    - `/api/activities/**` → `lb://ACTIVITY-SERVICE`
    - `/api/recommendations/**` → `lb://AI-SERVICE`
  - Enforces JWT auth (`oauth2ResourceServer().jwt()`)
  - Syncs Keycloak-authenticated users to `userservice` through `KeycloakUserSyncFilter`
  - Injects `X-User-ID` header for downstream services
- Tech:
  - Spring Cloud Gateway (WebFlux)
  - Spring Security OAuth2 Resource Server
  - WebClient (load-balanced)
  - Eureka Client + Config Client

### `configserver` (port `8888`)
- Purpose: centralized service configuration.
- Responsibilities:
  - Serves `activity-service.yml`, `ai-service.yml`, `api-gateway.yml`, `user-service.yml`
  - Native profile with local classpath config store
- Tech:
  - Spring Cloud Config Server

### `eureka` (port `8761`)
- Purpose: service registry and discovery.
- Responsibilities:
  - Eureka Server for registration and lookup
- Tech:
  - Spring Cloud Netflix Eureka Server

## 🔄 Request Flow

### Synchronous API flow
Client → API Gateway (`:8080`) → Target Service (`user/activity/ai`) → Database → Response

### Activity + AI async flow
Client → API Gateway → `activityservice` (store in MongoDB) → RabbitMQ event → `aiservice` consumer → Gemini API call → Recommendation stored in MongoDB → Client fetches recommendation via Gateway

## 🛠️ Tech Stack

- Java 17
- Maven (per-service wrappers included)
- Spring Boot
- Spring Cloud Config Server
- Spring Cloud Netflix Eureka
- Spring Cloud Gateway (WebFlux)
- Spring Security OAuth2 Resource Server (JWT)
- Spring Data JPA + PostgreSQL
- Spring Data MongoDB
- RabbitMQ (AMQP)
- WebClient (service-to-service and external API calls)
- Google Gemini API (AI recommendations)
- Lombok

## ✅ Features

- 🔎 Service discovery with Eureka
- ⚙️ Centralized configuration via Config Server
- 🚪 API routing and single ingress through Gateway
- 🔐 JWT-based gateway security + Keycloak claim-based user sync
- 🔗 Inter-service communication with load-balanced `WebClient`
- 📨 Event-driven processing with RabbitMQ
- 🤖 AI recommendation pipeline using Gemini API

## 🚀 Setup Instructions

### Prerequisites

- JDK 17
- Maven (or use each service’s `mvnw`)
- PostgreSQL (for `userservice`)
- MongoDB (for `activityservice` and `aiservice`)
- RabbitMQ
- Keycloak realm/JWK endpoint matching:
  - `http://localhost:8181/realms/fitness-oauth2/protocol/openid-connect/certs`
- Environment variables for AI service:
  - `GEMINI_API_URL`
  - `GEMINI_API_KEY`

### Run without Docker

Start services in this order:

1. `configserver`
```bash
cd configserver
./mvnw spring-boot:run
```

2. `eureka`
```bash
cd eureka
./mvnw spring-boot:run
```

3. `userservice`
```bash
cd userservice
./mvnw spring-boot:run
```

4. `activityservice`
```bash
cd activityservice
./mvnw spring-boot:run
```

5. `aiservice`
```bash
cd aiservice
./mvnw spring-boot:run
```

6. `gateway`
```bash
cd gateway
./mvnw spring-boot:run
```

### Run with Docker

`docker-compose.yml` is **not present** in this repository currently, so containerized orchestration is not yet available out of the box.

## 📁 Project Structure

```text
fitness-microservices-backend/
├─ configserver/        # Spring Cloud Config Server + shared *.yml configs
├─ eureka/              # Eureka discovery server
├─ gateway/             # API Gateway, JWT auth, Keycloak user sync filter
├─ userservice/         # User domain + PostgreSQL (JPA)
├─ activityservice/     # Activity tracking + MongoDB + RabbitMQ publisher
└─ aiservice/           # AI recommendation engine + RabbitMQ consumer + Gemini
```

## 📈 Future Improvements

1. Add resilience patterns (Circuit Breaker, Retry, TimeLimiter) via Spring Cloud CircuitBreaker/Resilience4j for user-validation and Gemini calls.
2. Introduce observability stack: Micrometer + Prometheus + Grafana + centralized logs (ELK/Loki).
3. Add distributed tracing (OpenTelemetry + Zipkin/Tempo) across gateway and microservices.
4. Harden auth model: token-to-user mapping consistency, role-based authorization at service boundaries, and secret management with Vault/KMS.
5. Provide first-class deployment assets (`Dockerfile`s + `docker-compose.yml` + health/readiness probes + CI/CD pipeline).

