# Fraud Investigation Multi-Agent System
### LangGraph4j · Spring Boot 3.2 · Spring AI · Java 21

A production-style banking microservice demonstrating **LangGraph's stateful multi-agent loop** in Java.  
A customer reports potential fraud → multiple specialist agents investigate in a loop → the loop exits when confidence reaches 0.85 → a verdict is rendered.

---

## Architecture

```
Customer message
       │
       ▼
  SUPERVISOR ◄─────────────────────────────────┐
       │                                        │  loop back
       │  (FraudGraphRouter decides each iter)  │
       ├──► TRANSACTION_ANALYST ───────────────►┤
       ├──► RISK_SCORER ────────────────────────┤
       ├──► GEO_VERIFIER ───────────────────────┘
       │
       └──► VERDICT ──► response to customer
```

### The loop condition (FraudGraphRouter)

The loop **continues** while:
- `confidence < 0.85` AND
- `iteration < 5` (safety valve)

The loop **exits** when:
- `confidence >= 0.85` — enough evidence gathered, or
- `iteration >= 5`  — hard stop, escalate to human, or
- supervisor says `END` — nothing more needed

### Shared state (FraudInvestigationState)

Every agent reads from and writes back to the shared state.  
State fields that drive the loop: `confidence`, `iteration`, `nextAgent`, `verdict`.

| Agent                  | What it adds to state                          |
|------------------------|------------------------------------------------|
| SupervisorAgent        | `nextAgent`, increments `iteration`            |
| TransactionAnalystAgent| `transactions`, `flaggedTransactions`          |
| RiskScorerAgent        | `riskScore`, bumps `confidence`                |
| GeoVerifierAgent       | `locationMismatch`, bumps `confidence` more    |
| VerdictAgent           | `verdict`, `responseMessage`                   |

---

## Prerequisites

| Tool | Version |
|------|---------|
| Java | 21+     |
| Maven | 3.9+  |
| Anthropic API key | [console.anthropic.com](https://console.anthropic.com) |

---

## Quick start

```bash
# 1. Clone / unzip the project
cd fraud-investigation-agent

# 2. Set your Anthropic API key
export ANTHROPIC_API_KEY=sk-ant-...

# 3. Run
./mvnw spring-boot:run

# App starts on http://localhost:8080
```

---

## API

### Investigate a fraud report

```bash
POST http://localhost:8080/api/fraud/investigate
Content-Type: application/json

{
  "customerId": "C001",
  "message": "I see a $4200 casino charge in Las Vegas and ATM withdrawals, but I am in Mumbai right now. These are not my transactions."
}
```

**Expected response (BLOCK verdict):**
```json
{
  "customerId": "C001",
  "verdict": "BLOCK",
  "responseMessage": "We've detected suspicious activity on your account and have frozen your card for your protection...",
  "riskScore": 0.92,
  "confidence": 0.90,
  "iterationsRun": 3,
  "flaggedTransactionCount": 3,
  "locationMismatch": true,
  "agentTrace": [
    "[iter=0] Supervisor → TRANSACTION_ANALYST",
    "[iter=1] TransactionAnalyst: 8 total, 3 flagged, confidence=0.55",
    "[iter=2] RiskScorer: score=0.92 confidence=0.75 [foreign:+0.20] [large:+0.15] [gambling/atm:+0.20] ...",
    "[iter=3] GeoVerifier: ip=198.51.100.42 location=Las Vegas, US mismatch=true confidence=0.90",
    "[iter=3] Verdict: BLOCK"
  ]
}
```

### Low-risk scenario

```bash
POST http://localhost:8080/api/fraud/investigate
Content-Type: application/json

{
  "customerId": "C002",
  "message": "I see a Starbucks charge for $5.50 I don't remember making."
}
```

**Expected verdict:** `CLEAR`

### See demo scenarios

```bash
GET http://localhost:8080/api/fraud/demo-scenarios
```

### H2 Console (inspect seed data)

```
http://localhost:8080/h2-console
JDBC URL: jdbc:h2:mem:frauddb
Username: sa
Password: (blank)
```

---

## Running tests

```bash
# Unit tests only (no API key needed — tests the loop condition logic)
./mvnw test -Dtest=FraudGraphRouterTest

# Full integration tests (requires ANTHROPIC_API_KEY)
./mvnw test -Dtest=FraudInvestigationIntegrationTest
```

---

## Swapping Claude for GPT-4o

In `pom.xml`, replace:
```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-anthropic-spring-boot-starter</artifactId>
</dependency>
```
with:
```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-openai-spring-boot-starter</artifactId>
</dependency>
```

In `application.yml`, replace the `ai.anthropic` block with:
```yaml
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY}
      chat:
        options:
          model: gpt-4o
```

No agent code changes needed — they all use the `ChatClient` abstraction.

---

## Production checklist

- [ ] Replace H2 with PostgreSQL (`spring.datasource.*`)
- [ ] Replace simulated GeoIP in `GeoVerifierAgent` with MaxMind / IP-API call
- [ ] Replace rule-based scorer in `RiskScorerAgent` with a real ML scoring endpoint
- [ ] Add Spring Security to the REST endpoint
- [ ] Persist `FraudInvestigationResult` to an audit table
- [ ] Add Kafka listener to trigger investigations from transaction events
- [ ] Add LangFuse or similar for LLM observability

---

## Key files

```
src/main/java/com/banking/fraud/
├── FraudInvestigationApplication.java   — Spring Boot entry point
├── agent/
│   ├── SupervisorAgent.java             — orchestrator, runs every iteration
│   ├── TransactionAnalystAgent.java     — worker: fetches + flags transactions
│   ├── RiskScorerAgent.java             — worker: ML-style risk scoring
│   ├── GeoVerifierAgent.java            — worker: IP/location mismatch check
│   └── VerdictAgent.java                — terminal node: renders final verdict
├── config/
│   ├── FraudGraphConfig.java            — wires the StateGraph (nodes + edges)
│   ├── FraudGraphRouter.java            — THE LOOP CONDITION — read this first
│   └── AiConfig.java                    — Spring AI ChatClient bean
├── model/
│   ├── FraudInvestigationState.java     — shared state (the heart of LangGraph)
│   └── Transaction.java                 — JPA entity
├── service/
│   └── FraudInvestigationService.java   — invokes the compiled graph
└── controller/
    └── FraudInvestigationController.java — REST API
```
