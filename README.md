# Capstone: Intelligent Payment Fraud Investigation & Dispute Resolution Agent

Banking & Financial Services capstone. An AI agent investigates disputed card payments using tools
(transaction lookup, history, merchant risk) and recommends an outcome. **Human review is required**
before any case is finalized.

## Stack
- Java 21, Spring Boot 3.4, **Spring AI 1.0 (baseline)**
- LangChain4j (optional alternative implementation)

## Architecture
`POST /api/disputes` -> `InvestigationAgent` (LLM + tools) -> case stored as `PENDING_REVIEW`
-> reviewer calls `POST /api/disputes/{id}/review` -> `APPROVED` / `REJECTED`.

| Package | Purpose |
|---|---|
| `domain` | Records and enums |
| `tools` | Agent tools (stubbed data sources) |
| `agent` | Spring AI `ChatClient` investigator |
| `review` | Human-in-the-loop gate |
| `api` | REST controller |

## Run
```bash
export OPENAI_API_KEY=sk-...
mvn spring-boot:run
```

```bash
curl -X POST localhost:8080/api/disputes -H 'Content-Type: application/json' \
  -d '{"transactionId":"T-1","accountId":"ACC-1","customerClaim":"I did not make this purchase"}'
curl localhost:8080/api/disputes/pending
curl -X POST localhost:8080/api/disputes/{id}/review -H 'Content-Type: application/json' \
  -d '{"approve":true,"reviewer":"alice","comment":"confirmed fraud"}'
```

## Test
```bash
mvn test
```

## Roadmap
- Real data integrations and persistent storage
- Audit trail, authentication for reviewers
- LangChain4j variant for comparison
