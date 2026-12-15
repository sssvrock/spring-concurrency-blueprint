# ⚡ Spring Boot Concurrency Blueprint: Java 21 Virtual Threads vs. Spring WebFlux

A production-grade reference architecture comparing **Java 21 Virtual Threads (Project Loom)**, **Spring WebFlux (Reactive + R2DBC)**, and **Traditional Platform Threads (Spring MVC)** under high-concurrency I/O workloads—complete with HikariCP connection-pool backpressure protection, parallel mobile dashboard fan-out, and profile-driven execution.

**Maintained by:** [Vinod Kumar Sakala](https://www.linkedin.com/in/vinod-kumar-sakala) | [GitHub Portfolio](https://github.com/sssvrock)

---

## 🏗 System Architecture

```mermaid
flowchart LR
    Client[Android / Mobile Client] --> Router[Spring Boot 3 API]
    subgraph Profile-Driven Concurrency Engines
        Router -->|--spring.profiles.active=platform| PT[Tomcat Platform Threads<br/>Max Pool: 200]
        Router -->|--spring.profiles.active=virtual| VT[Java 21 Virtual Threads<br/>Project Loom]
        Router -->|--spring.profiles.active=reactive| WF[Spring WebFlux<br/>Netty Event Loop]
    end
    VT --> Guard[Semaphore Rate Guard<br/>Permits = HikariCP Max Pool]
    Guard --> JDBC[(JDBC / HikariCP Pool)]
    WF --> R2DBC[(Non-Blocking R2DBC Pool)]
```

---

## 🎯 Why This Blueprint Exists

Enabling `spring.threads.virtual.enabled=true` removes the OS thread-per-request bottleneck, but it also removes the implicit throttling that a 200-thread Tomcat pool previously provided. Under a sudden burst of 5,000+ concurrent mobile requests, unbounded virtual threads immediately queue against your database connection pool (`HikariCP`), causing connection timeout storms.

This repository demonstrates how to engineer high-concurrency Spring Boot backends safely:
1. **Single API Contract, Three Execution Models:** Toggle between `platform`, `virtual`, and `reactive` profiles on the exact same REST endpoints (`/api/v1/concurrency/**`).
2. **HikariCP Pool Protection via `Semaphore`:** Bounds concurrent database access to match `hikari.maximum-pool-size` while parking excess virtual threads cheaply in JVM memory.
3. **Parallel Mobile Dashboard Fan-Out:** Executes independent downstream profile and feed calls concurrently to minimize tail latency for mobile clients.

---

## ⚖️ Architectural Comparison: Platform Threads vs. Virtual Threads vs. WebFlux

| Dimension | Traditional Platform Threads (Spring MVC) | Java 21 Virtual Threads + Semaphore Guard | Spring WebFlux (Project Reactor + R2DBC) |
| :--- | :--- | :--- | :--- |
| **Execution Model** | 1 HTTP request = 1 OS thread (blocks during I/O) | Lightweight JVM-managed threads; unmounts from carrier OS thread on I/O | Non-blocking event loop on a small fixed pool (typically 1 thread per CPU core) |
| **Memory Footprint** | High (~1 MB stack per OS thread; caps out around 200–500 threads) | Low (~few KB per virtual thread; scales to tens of thousands of concurrent tasks) | Minimal (flat memory profile even under 10k+ concurrent connections) |
| **Throughput (I/O-Bound)** | Low–Moderate (throttled once Tomcat worker pool saturates) | High (matches reactive throughput for standard REST + DB workloads) | Very High (excels at sustained high-concurrency & streaming workloads) |
| **Backpressure & DB Safety** | Implicitly throttled by fixed Tomcat thread pool size | **Requires explicit `Semaphore` guard** sized to `HikariCP` pool to avoid timeouts | Built-in reactive backpressure (`Flux` / `Mono` + R2DBC) end-to-end |
| **Code Style & Debugging** | Imperative, linear code; clean stack traces & standard `ThreadLocal` | Imperative, linear code; standard JUnit testing & readable stack traces | Functional/reactive pipelines (`Mono`/`Flux`); steeper learning curve & `StepVerifier` testing |
| **Ecosystem Compatibility** | Full JDBC, JPA/Hibernate, and blocking SDK support | Full JDBC, JPA/Hibernate, and blocking SDK support (watch for `synchronized` pinning) | Requires non-blocking drivers (R2DBC, reactive Redis/Kafka); blocking calls stall event loops |
| **Best Use Case** | Low-to-moderate traffic CRUD services or legacy Java <21 apps | **Default choice for modern Spring Boot 3+ REST APIs & microservice orchestration** | High-throughput SSE/WebSocket streaming, API gateways, and reactive Kafka pipelines |

---

## 📊 Reference Benchmark Characteristics (Burst I/O Workload)

*Note: Exact throughput and latency numbers depend on CPU core count, JVM heap allocation, and database engine (in-memory H2 vs. containerized PostgreSQL). Run your own load tests locally against each profile to compare behavior on your hardware.*

| Active Spring Profile | Concurrency Behavior Under 1,000+ Burst Requests | Risk Without Tuning |
| :--- | :--- | :--- |
| **`platform`** (`tomcat.threads.max=200`) | Requests queue at Tomcat connector; steady DB usage (~20 connections) but higher p95/p99 tail latency | Thread pool exhaustion (`503` or socket queue delays) |
| **`virtual` (Unbounded)** | Accepts all connections instantly; all 1,000+ threads hit `HikariCP` simultaneously | `SQLTransientConnectionException: Connection is not available` |
| **`virtual` (With `Semaphore(20)`)** | Accepts all connections; excess virtual threads park cleanly on `Semaphore` until a DB connection frees | Minimal risk when `db-permits <= hikari.maximum-pool-size` |
| **`reactive` (`WebFlux + R2DBC`)** | Non-blocking event loop schedules I/O callbacks asynchronously with minimal heap overhead | Any accidental blocking call inside a `map`/`flatMap` stalls Netty workers |

---

## 🚀 Quick Start (Zero-Dependency Local Setup)

This blueprint ships with **H2 in-memory JDBC & R2DBC** configured by default so you can run and benchmark all three profiles immediately without Docker or external database setup.

### Prerequisites
- **Java 21+** (`java -version`)
- **Gradle Wrapper** (included: `.\gradlew` on Windows, `./gradlew` on macOS/Linux)

### 1. Run With Java 21 Virtual Threads + Semaphore Guard
```bash
# Windows PowerShell
.\gradlew bootRun --args="--spring.profiles.active=virtual"

# macOS / Linux
./gradlew bootRun --args="--spring.profiles.active=virtual"
```

### 2. Run With Spring WebFlux (Reactive + R2DBC)
```bash
# Windows PowerShell
.\gradlew bootRun --args="--spring.profiles.active=reactive"

# macOS / Linux
./gradlew bootRun --args="--spring.profiles.active=reactive"
```

### 3. Run With Traditional Platform Threads
```bash
# Windows PowerShell
.\gradlew bootRun --args="--spring.profiles.active=platform"
```

---

## 🧪 API Endpoints & Verification

Once the server is running on `http://localhost:8080`, test both endpoints across profiles:

### 1. Semaphore-Guarded Database I/O
```bash
curl "http://localhost:8080/api/v1/concurrency/io-bound?delayMs=50"
```
**Sample Response (`virtual` profile):**
```json
{
  "model": "VIRTUAL_THREAD_GUARDED",
  "threadName": "VirtualThread[#42]/runnable@ForkJoinPool-1-worker-1",
  "isVirtualThread": true,
  "executionTimeMs": 53,
  "payloadSummary": "DB check=1 | Available permits=19",
  "timestamp": "2026-12-14T10:30:00Z"
}
```

### 2. Parallel Mobile Dashboard Fan-Out
Simulates fetching user profile (`40ms`) and activity feed (`50ms`) concurrently—completing in `~55ms` instead of `90ms` sequentially:
```bash
curl "http://localhost:8080/api/v1/concurrency/mobile-fanout/user-101"
```

---

## 📂 Project Structure

```text
src/main/java/com/vinodsakala/virtualthread/
├── controller/
│   ├── ServletConcurrencyController.java   # Active on 'platform' & 'virtual' profiles
│   └── ReactiveConcurrencyController.java  # Active on 'reactive' WebFlux profile
├── service/
│   └── VirtualThreadGuardService.java      # Semaphore DB rate guard + parallel fan-out
└── dto/
    └── ConcurrencyMetricsResponse.java     # Thread & latency diagnostic payload
```

---

## 🤝 Contributing & Good First Issues

Contributions from backend and mobile engineers are welcome! Check the **Issues** tab for tickets labeled `good first issue`:
- [ ] Add Micrometer + Prometheus metrics exposing `Semaphore` queue wait-time and `HikariCP` active connections
- [ ] Add a lightweight Kotlin + Jetpack Compose client in `/android-client` to benchmark mobile tail latency
- [ ] Add a Spring AI streaming endpoint comparing Virtual Threads vs. WebFlux Server-Sent Events (SSE)

---

## 📄 License
Licensed under the MIT License.