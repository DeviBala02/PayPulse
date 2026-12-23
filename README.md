# PayPulse

**An event-driven payment monitoring platform that detects stuck payments, explains why they are stuck, and refunds the safe ones automatically.**

Built with Java 21, Spring Boot, Spring Security (JWT), Hibernate, MySQL, MongoDB, Redis, Kafka and Docker.

---

## The problem

In a payment system, one payment passes through several services. If something fails halfway (for example, money is debited but the bank never confirms), the customer is out of pocket and nobody is told. Operations teams then search logs by hand to find out what happened.

## What PayPulse does

1. **Moves money safely.** Debits and credits accounts in a single database transaction and records every movement in an immutable ledger.
2. **Records every step.** Each payment gets a timeline of events (initiated, debited, credited, completed...).
3. **Watches the clock.** If a payment does not finish within an SLA (default 30 seconds), it is marked as stuck.
4. **Explains the cause.** Ops sees a plain-English root cause next to the timeline.
5. **Fixes the safe cases.** A payment that was debited but never confirmed is reversed automatically. Anything unclear is escalated to a person.

## Screenshots

### Sign in
![Sign in](docs/screenshots/login.jpg)

### Merchant view: send payments and see only your own
![Merchant dashboard](docs/screenshots/merchant_dashboard.jpg)

### Ops view: counters, all payments, and the full timeline with root cause
A payment that got stuck, was detected, and was refunded automatically:

![Ops dashboard](docs/screenshots/ops_dashboard.jpg)

### Admin view
![Admin dashboard](docs/screenshots/admin_dashboard.jpg)

## Architecture

```
Browser --> nginx (:3000) --> api-service (:8080) --> MySQL   (accounts, payments, ledger, outbox)
                                    |
                              outbox publisher
                                    v
                                  Kafka  (payment.events)
                                    v
                             processor-service (:8081) --> MongoDB (timeline per payment)
                                    |                  --> Redis   (SLA timers)
                          stuck? send REVERSE command
                                    v
                                  Kafka  (payment.commands) --> api-service refunds the payer
```

| Part | Job |
|---|---|
| **dashboard** (nginx) | The web page. Forwards `/api/` and `/processor/` to the services |
| **api-service** | Login, payments, ledger, refunds. The only service that changes money |
| **processor-service** | Stores timelines, runs SLA timers, detects stuck payments, requests refunds |
| **MySQL** | Money: accounts, payments, ledger, outbox |
| **MongoDB** | One timeline document per payment |
| **Redis** | Duplicate-request guard, SLA timers, login rate limit, small cache |
| **Kafka** | Events between the services and refund commands back |

## Key design decisions

| Concern | Solution |
|---|---|
| No double charges | Idempotency key checked in the database, in Redis (`SET NX`), and by a unique constraint |
| Money stays consistent | Debit, credit, ledger rows and events are saved in one transaction; optimistic locking on accounts |
| No lost events | Transactional outbox: events are saved with the payment, then published to Kafka |
| Duplicate events are harmless | Timeline writes skip an event id that is already stored (unique index on the transaction id) |
| Auditable history | Immutable double-entry ledger; a refund adds a CREDIT line instead of editing the DEBIT |
| Detect silence | Redis sorted set of deadlines; each overdue payment is claimed by exactly one worker |
| Safe automation | Only "debited, nothing after" is refunded automatically; everything else is escalated |
| Bad messages | Retried 3 times, then moved to a dead-letter topic |
| Security | Spring Security with JWT, BCrypt passwords, role and ownership checks, login rate limit, token logout |

## Roles

| Role | Can do |
|---|---|
| `MERCHANT` | Send payments from their own account, see their own payments |
| `OPS_ENGINEER` | See all payments, counters and timelines, reverse a payment, run reconciliation |
| `ADMIN` | Everything above, and pay from any account |

## Getting started

### Prerequisites

- Windows 10/11, macOS or Linux with **8 GB RAM or more** and about **20 GB** free disk
- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (free for personal use)
- Internet for the first build (about 3 to 4 GB of downloads). Later runs work offline.

You do **not** need to install Java, Maven, MySQL, MongoDB, Redis or Kafka. Docker runs everything.

### Run it

```bash
git clone https://github.com/DeviBala02/PayPulse.git
cd PayPulse
```

Create your settings file from the template and edit the passwords (letters and numbers only):

```bash
cp .env.example .env        # Windows PowerShell: Copy-Item .env.example .env
```

Check it, then start everything:

```bash
docker compose config
docker compose up -d mysql mongo redis kafka
docker compose ps            # wait until all four say "healthy"
docker compose up --build -d
docker compose ps            # wait until all seven containers are up and the two services are healthy
```

Open **http://localhost:3000** and sign in.

### Demo users

| Username | Role |
|---|---|
| `merchant1`, `merchant2` | MERCHANT |
| `ops` | OPS_ENGINEER |
| `admin` | ADMIN |

The password for all of them is the `SEED_PASSWORD` value in your `.env` file.

### Try the main story

1. Sign in as `merchant1`, choose **Bank never answers (simulate failure)** and click **Send payment**. The payment shows **DEBITED**.
2. Sign out and sign in as `ops`. Click that payment.
3. Within 30 to 40 seconds the timeline shows `STUCK_DETECTED`, `AUTO_REVERSE_REQUESTED` and `REVERSED`, with the root cause, and the payer's money is back.

### Stop and reset

```bash
docker compose stop          # pause, keep data
docker compose down          # remove containers, keep data
docker compose down -v       # remove containers AND all data (fresh start)
```

## API overview

| Method and path | Who | Purpose |
|---|---|---|
| `POST /api/auth/login` | everyone | Returns a JWT |
| `POST /api/auth/logout` | logged in | Invalidates the token |
| `POST /api/payments` | merchant, admin | Create a payment (header `Idempotency-Key` required) |
| `GET /api/payments` | logged in | List payments (merchants see only their own) |
| `GET /api/payments/{txnId}` | logged in | One payment |
| `POST /api/payments/{txnId}/reverse` | ops, admin | Refund a debited payment |
| `GET /api/accounts` | logged in | Accounts and balances |
| `GET /api/stats` | ops, admin | Counts by status (cached 5 s in Redis) |
| `GET /api/reconciliation` | ops, admin | Data consistency report |
| `GET /processor/api/timeline/{txnId}` | ops, admin | Event timeline from MongoDB |

## Configuration

All settings come from environment variables (see `.env.example`).

| Variable | Meaning |
|---|---|
| `MYSQL_*`, `MONGO_*`, `REDIS_PASSWORD` | Database credentials |
| `JWT_SECRET` | Token signing key, at least 32 characters, shared by both services |
| `SEED_DEMO_DATA`, `SEED_PASSWORD` | Create demo users on first start. Set `SEED_DEMO_DATA=false` in production |
| `SLA_SECONDS` | Seconds before a payment counts as stuck (default 30) |

`.env` is git-ignored and must never be committed.

## Project structure

```
api-service/          Spring Boot: auth, payments, ledger, outbox, reconciliation
processor-service/    Spring Boot: Kafka consumer, MongoDB timelines, SLA timers, remediation
dashboard/            Static web page + nginx config
docker-compose.yml    Runs all seven containers
.env.example          Template for your settings
docs/screenshots/     Images used in this README
```

## Tests

```bash
cd api-service && mvn test
cd processor-service && mvn test
```

## Limitations and roadmap

- The bank is simulated. The "Bank never answers" switch exists to demonstrate detection and repair.
- Single Kafka broker, replication factor 1. A production setup needs at least three brokers.
- No refresh tokens and no user-management screens yet.
- Planned: integration tests with Testcontainers, Prometheus and Grafana metrics, a dead-letter topic for api-service, GitHub Actions CI, and an optional AI-generated incident summary.

## Author

Built by **Devi Bala V** ([GitHub](https://github.com/DeviBala02)).
