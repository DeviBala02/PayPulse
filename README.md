# PayPulse

Payment monitoring and self-healing platform. It watches payments as they move through a system, detects ones that get stuck (money taken but never delivered), explains the root cause and fixes safe cases automatically.

Stack: Java 21, Spring Boot 3.3, Spring Security (JWT), Hibernate/JPA, MySQL, MongoDB, Redis, Kafka, Docker.


## How it works

```
Browser -> nginx (:3000) -> api-service (:8080) -> MySQL (accounts, ledger, outbox)
                                  |  outbox publisher
                                  v
                               Kafka  payment.events
                                  |
                                  v
                          processor-service (:8081) -> MongoDB (timeline per payment)
                                  |                 -> Redis (SLA deadlines)
                                  | stuck? send REVERSE command
                                  v
                               Kafka  payment.commands -> api-service reverses the payment
```