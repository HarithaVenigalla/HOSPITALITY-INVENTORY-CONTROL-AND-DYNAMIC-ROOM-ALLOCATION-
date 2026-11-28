# PS016 – Hospitality Inventory Control & Dynamic Room Reservation Platform (Grand Vista)

> **Course:** SOA Programming and Microservices (24SDCS03A)  
> **Academic Year:** 2026–2027  
> **Target Framework:** Java 21 | Spring Boot 3.3.4 | Spring Cloud 2023.0.3 | Maven  
> **Architecture:** Decoupled Microservices, Eureka Service Registry, Spring Cloud API Gateway, Database-Per-Service (PostgreSQL), Saga Orchestration with Idempotency & Compensating Transactions.

---

## 1. Project Overview & Architectural Design

The **Grand Vista Hospitality Platform** is an enterprise-grade cloud-native microservices solution engineered for dynamic room reservations, automated inventory control, occupancy-based dynamic pricing, secure token-based authentication (JWT), and resilient transaction orchestration.

```mermaid
flowchart TD
    Client["Client / Postman / Browser"]
    
    subgraph EdgeLayer ["Edge & Discovery Layer"]
        Gateway["Spring Cloud API Gateway<br/>(Port 8080)<br/>CORS | JWT Validation | Role Enforcement"]
        Eureka["Netflix Eureka Server<br/>(Port 8761)<br/>Service Discovery & Registry"]
    end

    subgraph ServiceLayer ["Core Microservices Domain"]
        AuthSvc["Auth Service<br/>(Port 8081)<br/>BCrypt | JWT Generation"]
        RoomSvc["Room Service<br/>(Port 8082)<br/>Inventory | Dynamic Pricing | Holds"]
        BookingSvc["Booking Service<br/>(Port 8083)<br/>Saga Orchestrator | Idempotency"]
        PaymentSvc["Payment Service<br/>(Port 8084)<br/>Simulated Provider | Idempotent Txns"]
    end

    subgraph DataLayer ["Database-Per-Service (PostgreSQL 16)"]
        AuthDB[("auth_db")]
        RoomDB[("room_db")]
        BookingDB[("booking_db")]
        PaymentDB[("payment_db")]
    end

    Client -->|HTTP / REST| Gateway
    Gateway -->|lb://auth-service| AuthSvc
    Gateway -->|lb://room-service| RoomSvc
    Gateway -->|lb://booking-service| BookingSvc
    Gateway -->|lb://payment-service| PaymentSvc

    AuthSvc -.->|Heartbeat / Discovery| Eureka
    RoomSvc -.->|Heartbeat / Discovery| Eureka
    BookingSvc -.->|Heartbeat / Discovery| Eureka
    PaymentSvc -.->|Heartbeat / Discovery| Eureka
    Gateway -.->|Route Lookup| Eureka

    BookingSvc -->|Hold / Confirm / Release| RoomSvc
    BookingSvc -->|Initiate / Verify Payment| PaymentSvc

    AuthSvc --> AuthDB
    RoomSvc --> RoomDB
    BookingSvc --> BookingDB
    PaymentSvc --> PaymentDB
```

---

## 2. Microservice Registry & Port Allocation

| Microservice | Port | Service ID in Eureka | Primary Responsibility | Backing Database |
| :--- | :---: | :--- | :--- | :--- |
| **Eureka Server** | `8761` | `eureka-server` | Service Registry, Heartbeat monitoring, and Dashboard | None |
| **API Gateway** | `8080` | `api-gateway` | Single entry point, CORS, JWT Signature verification, RBAC routing | None |
| **Auth Service** | `8081` | `auth-service` | User registration, BCrypt password hashing, signed JWT issuance | `auth_db` |
| **Room Service** | `8082` | `room-service` | Inventory catalog, occupancy dynamic pricing, temporary reservation holds | `room_db` |
| **Booking Service**| `8083` | `booking-service` | Distributed Saga orchestrator, booking lifecycles, compensation rollback | `booking_db` |
| **Payment Service**| `8084` | `payment-service` | Idempotent simulated payment gateway, transaction logs | `payment_db` |

> [!NOTE]
> All services strictly use standard `application.properties` configuration files without YAML or XML bean definitions, adhering to the syllabus requirements.

---

## 3. Distributed Business Workflow (Saga Orchestration)

The reservation platform guarantees data consistency across distinct databases using a **Synchronous Saga Orchestrator** in `booking-service`:

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Guest Client
    participant GW as API Gateway (8080)
    participant BK as Booking Service (8083)
    participant RM as Room Service (8082)
    participant PM as Payment Service (8084)

    Guest->>GW: POST /api/v1/bookings (JWT + IdempotencyKey)
    GW->>BK: Forward with X-User-Id & X-User-Role headers
    BK->>BK: Check IdempotencyKey in local DB (avoid duplicates)
    
    BK->>RM: POST /api/v1/rooms/internal/hold (RoomID, Dates)
    RM->>RM: Lock & verify no overlapping reservations/active holds
    RM-->>BK: HoldResponse (holdToken, totalPrice, expiresAt: 10 mins)
    
    BK->>BK: Save Booking (status: PENDING_PAYMENT)
    BK->>PM: POST /api/v1/payments/process (BookingID, Amount, IdempotencyKey)
    
    alt Payment SUCCESS
        PM-->>BK: PaymentResponse (status: SUCCESS, txnRef)
        BK->>BK: Update Booking (status: CONFIRMED, paymentRef)
        BK->>RM: POST /api/v1/rooms/internal/hold/{token}/confirm?bookingId={id}
        RM->>RM: Convert Hold to RoomReservation (status: CONFIRMED)
        BK-->>Guest: 201 Created: Booking Confirmed!
    else Payment FAILED or Timeout (Compensating Transaction)
        PM-->>BK: PaymentResponse (status: FAILED, reason)
        BK->>BK: Update Booking (status: PAYMENT_FAILED)
        BK->>RM: POST /api/v1/rooms/internal/hold/{token}/release
        RM->>RM: Mark Hold as RELEASED (inventory instantly freed)
        BK-->>Guest: 201 Created: Booking Failed (Payment Declined, Hold Released)
    end
```

### Critical Consistency Rules
1. **No Phantom Confirmations:** A booking is *never* marked `CONFIRMED` until a verified payment `SUCCESS` transaction is persisted.
2. **Double-Booking Prevention:** Rooms cannot be double-booked. Overlapping dates are validated atomically:
   $$\text{Overlap Condition: } (ExistingCheckIn < RequestedCheckOut) \land (ExistingCheckOut > RequestedCheckIn)$$
3. **Automated Compensation:** If payment fails or network times out, the saga automatically triggers `RoomClient.releaseHold(holdToken)` to immediately release inventory for other users.
4. **Idempotency Guarantee:** Duplicate requests containing the same `idempotencyKey` return the existing transaction record without duplicate billing or inventory depletion.

---

## 4. Dynamic Pricing Engine

The `room-service` dynamically calculates room rates based on real-time hotel occupancy:

### Mathematical Formula
$$OccupancyRate = \frac{\text{Active Bookings \& Holds in Hotel}}{\text{Total Active Rooms in Hotel}}$$

$$Multiplier = 1.0 + (OccupancyRate \times DemandFactor)$$

$$Price_{dynamic} = \text{clamp}\Big(BasePrice \times Multiplier, \; MinPriceLimit, \; MaxPriceLimit\Big)$$

### Configuration Boundaries (Configured in `application.properties`)
- **Demand Factor:** `0.50`
- **Min Multiplier Ceiling:** `0.80` (Off-peak floor discount)
- **Max Multiplier Ceiling:** `2.50` (Peak-surge maximum ceiling)

---

## 5. Security & Role-Based Access Control (RBAC)

1. **Password Hashing:** Passwords are encrypted using BCrypt (`BCryptPasswordEncoder`). Plaintext passwords are never stored.
2. **HMAC-SHA256 JWT:** Signed with a 256-bit cryptographically secure key.
3. **Gateway Authorization Filter:**
   - Public Endpoints: `/api/v1/auth/**`, `/api/v1/rooms/search`, `/api/v1/rooms`
   - Guest & Admin: `/api/v1/bookings/**`, `/api/v1/payments/**`
   - Admin Only: `/api/v1/rooms/admin/**`, `/api/v1/bookings/admin/**`
4. **Header Propagation:** The API Gateway extracts token claims and injects HTTP headers downstream:
   - `X-User-Id`
   - `X-User-Email`
   - `X-User-Role`

### Pre-configured Demo Accounts
| Role | Email | Password | Purpose |
| :--- | :--- | :--- | :--- |
| **Administrator** | `admin@grandvista.com` | `Admin@123` | Room creation, pricing overrides, viewing all bookings |
| **Guest** | `guest@grandvista.com` | `Guest@123` | Searching rooms, creating reservations, checking status |

---

## 6. End-to-End API Documentation

All requests pass through the **API Gateway at `http://localhost:8080`**.

### A. Authentication Service (`/api/v1/auth`)
#### 1. Register Guest
- **POST** `/api/v1/auth/register`
- **Auth:** Public
- **Request:**
```json
{
  "fullName": "Jane Doe",
  "email": "jane@example.com",
  "password": "Password@123",
  "role": "GUEST"
}
```
- **Response (201 Created):**
```json
{
  "id": 2,
  "fullName": "Jane Doe",
  "email": "jane@example.com",
  "role": "GUEST",
  "createdAt": "2026-10-29T11:30:00"
}
```

#### 2. User Login
- **POST** `/api/v1/auth/login`
- **Auth:** Public
- **Request:**
```json
{
  "email": "guest@grandvista.com",
  "password": "Guest@123"
}
```
- **Response (200 OK):**
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "tokenType": "Bearer",
  "userId": 2,
  "email": "guest@grandvista.com",
  "fullName": "John Guest",
  "role": "GUEST",
  "expiresInMs": 86400000
}
```

---

### B. Room Service (`/api/v1/rooms`)
#### 3. Search Available Rooms with Dynamic Pricing
- **GET** `/api/v1/rooms/search?checkInDate=2026-11-10&checkOutDate=2026-11-14&hotelName=Grand Vista Oceanfront`
- **Auth:** Public / Guest
- **Response (200 OK):**
```json
[
  {
    "id": 1,
    "hotelName": "Grand Vista Oceanfront",
    "roomNumber": "101",
    "roomType": "STANDARD",
    "capacity": 2,
    "basePrice": 120.00,
    "currentPrice": 120.00,
    "active": true
  }
]
```

#### 4. Create Room (Admin Only)
- **POST** `/api/v1/rooms/admin`
- **Auth:** `Bearer <adminToken>` (Role: `ADMIN`)
- **Request:**
```json
{
  "hotelName": "Grand Vista Oceanfront",
  "roomNumber": "401",
  "roomType": "SUITE",
  "capacity": 4,
  "basePrice": 450.00
}
```

---

### C. Booking Service (`/api/v1/bookings`)
#### 5. Create Booking (Orchestrates Saga)
- **POST** `/api/v1/bookings`
- **Auth:** `Bearer <guestToken>` (Role: `GUEST` or `ADMIN`)
- **Request:**
```json
{
  "roomId": 1,
  "checkInDate": "2026-11-10",
  "checkOutDate": "2026-11-14",
  "idempotencyKey": "idem-uuid-001",
  "simulatePaymentFailure": false
}
```
- **Response (201 Created):**
```json
{
  "id": 1,
  "guestId": 2,
  "roomId": 1,
  "hotelName": "Grand Vista Oceanfront",
  "roomNumber": "101",
  "checkInDate": "2026-11-10",
  "checkOutDate": "2026-11-14",
  "totalPrice": 480.00,
  "bookingStatus": "CONFIRMED",
  "idempotencyKey": "idem-uuid-001",
  "paymentReference": "TXN-1761718293-8A2F9B1C",
  "message": "Booking successfully confirmed! Payment processed.",
  "createdAt": "2026-10-29T11:45:00"
}
```

#### 6. Simulate Payment Failure & Compensation
- **POST** `/api/v1/bookings`
- **Auth:** `Bearer <guestToken>`
- **Request:**
```json
{
  "roomId": 2,
  "checkInDate": "2026-11-10",
  "checkOutDate": "2026-11-14",
  "idempotencyKey": "idem-uuid-fail-002",
  "simulatePaymentFailure": true
}
```
- **Response (201 Created):**
```json
{
  "id": 2,
  "guestId": 2,
  "roomId": 2,
  "hotelName": "Grand Vista Oceanfront",
  "roomNumber": "102",
  "checkInDate": "2026-11-10",
  "checkOutDate": "2026-11-14",
  "totalPrice": 480.00,
  "bookingStatus": "PAYMENT_FAILED",
  "idempotencyKey": "idem-uuid-fail-002",
  "paymentReference": null,
  "message": "Booking failed: Payment was declined (Card declined: simulated academic payment failure). Room hold released.",
  "createdAt": "2026-10-29T11:46:00"
}
```

---

## 7. How to Run the Project

### Option A: Running with Docker Compose (Recommended for Full Stack)
1. Ensure Docker Desktop is running.
2. In the project root, build and start all containers:
   ```bash
   # Copy environment file
   cp .env.example .env

   # Package the jar files
   mvn clean package -DskipTests

   # Launch PostgreSQL, Eureka, Gateway, and all 4 microservices
   docker compose up --build -d
   ```
3. Open Eureka Dashboard in your browser:
   `http://localhost:8761`
   Verify all client services (`AUTH-SERVICE`, `ROOM-SERVICE`, `BOOKING-SERVICE`, `PAYMENT-SERVICE`, `API-GATEWAY`) appear as **UP**.

---

### Option B: Running in Spring Tool Suite (STS) / IntelliJ IDEA

1. **Import the Project:**
   - In STS, choose **File -> Import... -> Existing Maven Projects**.
   - Browse to the `grandvista-hospitality-platform` folder.
   - Select all sub-modules (`eureka-server`, `api-gateway`, `auth-service`, `room-service`, `booking-service`, `payment-service`) and click **Finish**.

2. **Start PostgreSQL:**
   - Run a local PostgreSQL instance on port `5432` with username `postgres` and password `postgres`.
   - Run the script in `init-postgres.sql` to initialize `auth_db`, `room_db`, `booking_db`, and `payment_db`.

3. **Start the Applications in Order:**
   - **Step 1:** Right click `eureka-server` -> **Run As -> Spring Boot App** (Wait for port `8761`).
   - **Step 2:** Start `auth-service` -> **Run As -> Spring Boot App** (Port `8081`).
   - **Step 3:** Start `room-service` -> **Run As -> Spring Boot App** (Port `8082`).
   - **Step 4:** Start `payment-service` -> **Run As -> Spring Boot App** (Port `8084`).
   - **Step 5:** Start `booking-service` -> **Run As -> Spring Boot App** (Port `8083`).
   - **Step 6:** Start `api-gateway` -> **Run As -> Spring Boot App** (Port `8080`).

---

### Option C: Executing Automated Tests

All services include isolated JUnit 5 and AssertJ tests that run with an in-memory H2 database profile, requiring no external PostgreSQL dependencies during builds:

```bash
cd grandvista-hospitality-platform
mvn clean test
```

**Verified Test Results:**
- `eureka-server`: Context startup verified.
- `api-gateway`: Route configuration and filter factory verified.
- `auth-service`: BCrypt password hashing, registration, duplicate checks, login token validation, `@DataJpaTest` repository operations verified.
- `room-service`: Dynamic pricing calculation bounds ($0.8\times$ to $2.5\times$), availability search, overlapping date conflicts, hold creation verified.
- `booking-service`: End-to-end Saga workflow, payment failure compensation, and idempotency key safety verified.
- `payment-service`: Idempotent payment processing, simulation modes, and transaction persistence verified.
- **Overall Build Status:** `SUCCESS` across all 7 reactor projects.

---

## 8. Postman Collection

Import the included file:
`Postman_Collection.json`
into Postman. It includes preconfigured environment variables (`baseUrl`, `adminToken`, `guestToken`) and automated test scripts that save JWT tokens on login.

---

## 9. Viva Voce Examination Questions & Answers

#### Q1: Why is an API Gateway essential in this microservices architecture?
**Answer:** The API Gateway acts as a single reverse proxy entry point (`port 8080`). It prevents clients from having to know individual internal ports (`8081`, `8082`, etc.), handles Cross-Origin Resource Sharing (CORS), terminates or validates JWT tokens once at the boundary, and forwards authenticated claims (`X-User-Id`, `X-User-Role`) downstream, avoiding duplicated security logic.

#### Q2: What is the Database-Per-Service pattern, and why was it used?
**Answer:** Each microservice (`auth`, `room`, `booking`, `payment`) connects exclusively to its own dedicated database (`auth_db`, `room_db`, etc.). This enforces loose coupling, prevents hidden inter-service dependencies at the SQL schema level, allows independent scaling, and ensures that a schema change in one service does not break another.

#### Q3: How do you maintain data consistency across services without 2-Phase Commit (2PC)?
**Answer:** 2-Phase Commit introduces high latency, synchronous locks, and single-points-of-failure in cloud environments. Instead, we use the **Saga Pattern with Synchronous Orchestration**. The `booking-service` coordinates local transactions: it acquires a temporary hold on inventory, attempts payment, and if payment fails, immediately executes an explicit compensating transaction (`roomClient.releaseHold(...)`) to release the inventory.

#### Q4: How is double-booking prevented when multiple guests book the same room concurrently?
**Answer:** We prevent conflicts through two layers:
1. An overlapping date interval query:
   $$(ExistingCheckIn < RequestedCheckOut) \land (ExistingCheckOut > RequestedCheckIn)$$
2. A temporary reservation hold record (`RoomHold`) created atomically before payment with an expiry timestamp (10 minutes). Concurrent requests attempting to hold the same room for overlapping dates are rejected with a `409 Conflict / RoomUnavailableException`.

#### Q5: What is Idempotency, and why is it critical in payment and booking microservices?
**Answer:** An idempotent operation can be called multiple times without changing the result beyond the initial application. In distributed networks, packet loss or timeouts can cause clients to retry requests. By enforcing a unique `idempotencyKey`, our `booking-service` and `payment-service` detect duplicate requests and return the existing transaction record rather than charging the guest twice or reserving duplicate inventory.

#### Q6: How does Spring Cloud Eureka work with Spring Cloud LoadBalancer?
**Answer:** Each microservice registers with Eureka Server during startup by sending its hostname, IP, and port. The Eureka server maintains a registry table. When `booking-service` uses `@LoadBalanced RestTemplate` to call `http://room-service`, Spring Cloud LoadBalancer intercepts the call, queries the Eureka registry for healthy instances of `room-service`, and balances the traffic across available instances.

