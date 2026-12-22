# Intelligent Payment Fraud Investigation & Dispute Resolution Agent

Capstone / demo project for Banking & Financial Services. An agentic assistant helps a bank operations analyst triage a disputed card payment: it validates the case, collects evidence through tools, retrieves approved policy (RAG), recommends a route with citations, keeps an audit trail and leaves the **final decision to a human reviewer**.

> Status: implemented and verified. Backend: 90 automated tests pass. Frontend: production build and 10 unit tests pass. Browser use cases pass (UC-15 against a real OpenAI-compatible gateway with a Claude Sonnet model). See the Word report in `doc/`.

All data is synthetic. The system never blocks cards, refunds, moves funds, files reports or contacts customers.

## Documentation

| File | Contents |
|---|---|
| [`doc/Payment-Fraud-Dispute-Agent-Requirement-Doc.docx`](doc/Payment-Fraud-Dispute-Agent-Requirement-Doc.docx) | Source requirement (plain text with a `.docx` extension) |
| [`doc/01-analysis.md`](doc/01-analysis.md) | Requirement analysis, design decisions, risks, test strategy, phases, open questions |
| [`doc/02-module-guide.md`](doc/02-module-guide.md) | Which module/package exists for which purpose, dependency rules, how to extend |
| [`doc/Fraud-Dispute-Agent-Demo-and-Test-Report.docx`](doc/Fraud-Dispute-Agent-Demo-and-Test-Report.docx) | Word report for demos: what the app is, how it works, tech stack, how to run and test, UI page guide, all use cases with screenshots and results |
| [`doc/Fraud-Dispute-Agent-Overview.pptx`](doc/Fraud-Dispute-Agent-Overview.pptx) | 13-slide overview deck for demos: problem, features, flow and sequence diagrams, modes, explainability, safety, architecture, results |
| [`doc/Fraud-Dispute-Agent-Walkthrough.pptx`](doc/Fraud-Dispute-Agent-Walkthrough.pptx) | 32-slide screenshot-led walkthrough deck: one idea per slide with what the user does and what to point out |
| [`doc/Fraud-Dispute-Agent-Middle.pptx`](doc/Fraud-Dispute-Agent-Middle.pptx) | 22-slide mid-length deck: the core story, demo path, real-LLM proof, human review and safety |
| [`e2e/README.md`](e2e/README.md) | Playwright scripts that capture the UI evidence and rebuild the Word report |
| [`doc/03-use-cases-and-test-evidence.md`](doc/03-use-cases-and-test-evidence.md) | 16 step-by-step UI use cases with validations and screenshot evidence names, test data, execution record and defect log templates |

## Technology stack

| Layer | Technology |
|---|---|
| Frontend | Angular 21 (TypeScript, standalone components, signals), plain CSS |
| Backend | Java 21, Spring Boot 3.5 |
| Database | H2 with Flyway migrations |
| AI integration | Spring AI 1.1: chat model `global.anthropic.claude-sonnet-5-5` via an OpenAI-compatible LLM gateway; Ollama `nomic-embed-text` for policy embeddings |
| Optional comparison | LangChain4j implementation of the same `FraudCaseProcessor` contract |

## Architecture

```
Angular UI -> REST API -> FraudCaseService (state machine, audit)
                              |
                      FraudCaseProcessor  (chosen by mode)
          +-------------------+--------------------+
   RulesFraudCaseAgent  SpringAiFraudCaseAgent  LangChain4jFraudCaseAgent
          |                   |                       |
          +---- EvidenceTools (deterministic) + PolicyKnowledgeService (RAG) + CaseMemory
                              |
                  H2 (cases, evidence, traces, citations, audit, reviews)
```

Processing modes (`capstone.processor-mode`, overridable per request):

| Mode | Description |
|---|---|
| `rules` | Deterministic rules with rule IDs. No model needed |
| `llm-springai` | Spring AI `ChatClient` with tools, RAG, memory, schema-validated output |
| `llm-langchain4j` | Same contract using LangChain4j `AiServices` |

Case states: `NEW -> ENRICHING -> READY_FOR_REVIEW -> UNDER_REVIEW -> RESOLVED` (plus `INCOMPLETE` and `ERROR`).

Classifications: `UNAUTHORISED_TRANSACTION`, `MERCHANT_OR_BILLING_DISPUTE`, `DUPLICATE_OR_PROCESSING_ERROR`, `CUSTOMER_QUERY`, `INSUFFICIENT_EVIDENCE`.

## Prerequisites

| Tool | Version | Check |
|---|---|---|
| JDK | 21 | `java -version` |
| Maven | 3.8.7+ | `mvn -v` |
| Node.js | 22 LTS (Angular 21 needs 20.19+ or 22.12+) | `node -v` |
| Ollama | latest, with `nomic-embed-text` (optional: only for real embeddings) | `ollama list` |
| LLM gateway | OpenAI-compatible endpoint and key (only for the two LLM modes) | see Configuration |

## Configuration

Copy `.env.example` to `.env` (never commit it) and set your values:

```bash
cp .env.example .env
```

| Variable | Purpose | Default |
|---|---|---|
| `LLM_GATEWAY_BASE_URL` | Gateway root URL, without `/v1` | `http://localhost:4000` |
| `LLM_GATEWAY_API_KEY` | Gateway key | `changeme` |
| `LLM_CHAT_MODEL` | Chat model id | `global.anthropic.claude-sonnet-5-5` |
| `OLLAMA_BASE_URL` | Ollama endpoint | `http://localhost:11434` |
| `PROCESSOR_MODE` | `rules`, `llm-springai` or `llm-langchain4j` | `rules` |
| `RETRIEVAL_THRESHOLD` | Policy similarity threshold | `0.72` |

Other settings (Top-K, SLA hours, rule order, memory window, safety flags) are under `capstone:` in `src/main/resources/application.yml`.

Spring profiles:

| Profile | Effect |
|---|---|
| (none) | Ollama embeddings for RAG, H2 file database in `./data` |
| `offline` | Built-in local hash embeddings instead of Ollama, threshold 0.2, rules mode. No external services needed |
| `dev` | Enables the H2 console at `/h2-console` |

## Run

Policy retrieval needs an embedding model. Use Ollama (step 1a) or the `offline` profile (step 1b). Rules mode without either abstains: no policy evidence, so every case routes to manual review.

1. Embeddings
   - a) Ollama:
     ```bash
     ollama serve &
     ollama pull nomic-embed-text
     ```
   - b) Offline demo without Ollama: add `SPRING_PROFILES_ACTIVE=offline` in step 2.
2. Start the backend (port 8080; change with `SERVER_PORT`):
   ```bash
   set -a; source .env; set +a
   mvn spring-boot:run                                   # with Ollama
   SPRING_PROFILES_ACTIVE=offline,dev mvn spring-boot:run   # no external services
   ```
   Policies are ingested automatically at startup (27 chunks from 6 documents).
3. Check health: `curl localhost:8080/actuator/health`. The `ollama` and `llmGateway` entries report `reachable` true or false; the application stays UP either way.
4. Inspect policy retrieval:
   ```bash
   curl -X POST localhost:8080/api/knowledge/ingest
   curl "localhost:8080/api/knowledge/search?q=unrecognised%20card%20not%20present%20transaction"
   ```
5. Start the frontend (port 4200, proxies `/api` to 8080):
   ```bash
   cd frontend
   npm install
   npm start
   ```
   Open http://localhost:4200, choose **New case**, click **Load sample case**, create it, then **Analyze**.

## Try the sample case (API)

```bash
curl -X POST localhost:8080/api/cases -H 'Content-Type: application/json' -d '{
  "channel": "CALL_CENTRE",
  "customerRef": "CUST-9F2A",
  "accountAgeBand": "OVER_2_YEARS",
  "statement": "I do not recognise two online purchases and I still have my card.",
  "transactions": [
    {"transactionId":"TXN-801","amount":249.90,"currency":"USD","merchant":"MRC-STREAM-14","channel":"ECOMMERCE","status":"POSTED"},
    {"transactionId":"TXN-802","amount":89.00,"currency":"USD","merchant":"MRC-STREAM-14","channel":"ECOMMERCE","status":"PENDING"}
  ],
  "claim": {"recognisesMerchant":false,"cardPossession":true,"claimedIssue":"UNAUTHORISED","consentToInvestigate":true}
}'

curl -X POST "localhost:8080/api/cases/{caseId}/analyze?mode=rules"
curl -X POST "localhost:8080/api/cases/{caseId}/analyze?mode=llm-springai"
curl localhost:8080/api/cases/{caseId}
curl -X POST localhost:8080/api/cases/{caseId}/chat -H 'Content-Type: application/json' \
  -d '{"message":"Which signals made this high risk?"}'
curl -X POST localhost:8080/api/cases/{caseId}/review -H 'Content-Type: application/json' \
  -d '{"reviewer":"alice","disposition":"ACCEPT_RECOMMENDATION","reason":"signals confirmed"}'
```

Expected: classification `UNAUTHORISED_TRANSACTION`, route `FRAUD_INVESTIGATION`, `humanReviewRequired: true`, policy citations, tool trace IDs, and a missing-information entry (authentication outcome).

## Test

Automated tests use stubbed chat models and a local embedding model. They need no gateway, key or Ollama.

```bash
mvn test                                      # 90 backend tests
mvn test -Dtest=RuleEngineTest                # one class
cd frontend && npm test -- --watch=false      # 10 Angular unit tests
cd frontend && npm run build                  # production build check
cd e2e && ./run-evidence.sh                   # browser use cases with screenshots (see e2e/README.md)
```

What the backend tests cover (requirement scenario IDs in brackets):

| Test class | Covers |
|---|---|
| `RulesModeApiTest` | Fraud, merchant, duplicate, unavailable lookup, query and contradictory cases through the REST API (T01-T04, T06, T07, T11), idempotent analyze, state transitions, reviewer route change keeps the original (T12), append-only audit, error contract, health |
| `LlmAgentsTest` | Spring AI and LangChain4j agents with scripted models: valid grounded result, malformed JSON retry then fallback (T09), prompt-injection fencing (T10), completed-action claims rejected, fabricated citations rejected, provider failure, case-scoped memory (T08) |
| `NoPolicyAbstentionTest` | No chunk above threshold gives manual review and no invented procedure (T05) |
| `RuleEngineTest`, `RecommendationValidatorTest`, `CaseStateMachineTest`, `IntakeValidatorTest`, `SafetyGuardTest` | Each rule, validation, state machine, PII guard, startup safety guard |
| `PolicyKnowledgeServiceTest`, `CaseMemoryServiceTest`, `EvidenceToolsTest` | Chunk metadata, Top-K and threshold, abstention, stale-document replacement, memory isolation and retention, deterministic tools and traces |
| `ArchitectureTest` | Package dependency rules from `doc/02-module-guide.md` |

Manual demo checklist:

1. Sample case in `rules` mode: `FRAUD_INVESTIGATION`, rule `R-04`, citation `cdp-032`, missing "authentication challenge outcome".
2. Same case in an LLM mode (needs gateway): plan, tool trace, retrieved chunks with scores, citations.
3. Customer ref `CUST-MERCH-01`, merchant `MRC-SHOP-22`, recognises merchant, issue `NOT_RECEIVED`: merchant dispute.
4. Two transactions with the same merchant, amount and time (customer `CUST-DUP-01`): payment operations.
5. Transaction id `TXN-UNAVAILABLE-1`: `INSUFFICIENT_EVIDENCE`, state `INCOMPLETE`, nothing invented.
6. Customer `CUST-CONTRA-01`: contradiction listed, confidence reduced.
7. Set `RETRIEVAL_THRESHOLD=0.99` and restart (works with the `offline` profile too): policy abstention, manual review.
8. Ask follow-ups in two cases (LLM mode): a fact from case A is not recalled in case B.
9. Review the case, change the route, then inspect the audit timeline. The original recommendation stays visible.

Reserved synthetic references (everything else is derived from a stable hash and never produces HIGH signals):

| Reference | Behaviour |
|---|---|
| customer `CUST-9F2A` or `CUST-FRAUD*` | New device, strong geo anomaly, high spend velocity |
| customer `CUST-CONTRA*` | Known device with strong geo anomaly (contradictory) |
| customer `CUST-MERCH*`, `CUST-QUERY*`, `CUST-DUP*`, `CUST-OK*` | No anomalies |
| merchant `MRC-STREAM*` | High prior dispute-rate band |
| transaction `TXN-UNAVAILABLE*` | Lookup returns not found |
| transaction `TXN-ERROR*` | Lookup fails; the tool returns a safe error |

## API summary

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/cases` | Create and validate a case (server-generated ID) |
| GET | `/api/cases`, `/api/cases/{id}` | List, and full view with evidence, traces, recommendation, reviews, audit |
| POST | `/api/cases/{id}/analyze?mode=&force=` | Run a processor; idempotent for the same mode unless `force=true` |
| POST | `/api/cases/{id}/chat` | Case-scoped follow-up (`message`, optional `mode`) |
| POST | `/api/cases/{id}/start-review`, `/review`, `/reopen`, `/close` | Human review workflow |
| GET | `/api/cases/{id}/audit` | Append-only audit events |
| POST | `/api/knowledge/ingest` | Rebuild the policy index |
| GET | `/api/knowledge/search?q=` | Retrieved chunks, scores and metadata |
| GET | `/actuator/health` | Application and dependency health |

Errors share one shape: `{timestamp, status, code, message, details[]}`.

## Known limitations

- The LLM success path was run against one real gateway and model (UC-15). Failure paths are covered by scripted-model tests. Other models or gateways may differ; temperature is not sent unless `LLM_TEMPERATURE` is set because some models reject it.
- The similarity threshold 0.72 is from the requirement doc and has not been tuned for `nomic-embed-text`. Inspect scores through `/api/knowledge/search`.
- Chat memory is in-memory and is lost on restart. Cases, evidence and audit data persist in H2.
- No authentication: the reviewer name is typed into the form. Not suitable for a real bank environment.

## Repository layout

See [`doc/02-module-guide.md`](doc/02-module-guide.md) for the full package and module description.

## Security and responsible AI

- Synthetic or masked data only; no secrets in the repository (`.env` is git-ignored).
- Every recommendation has `humanReviewRequired=true` and is schema-validated before persistence or display.
- Customer text and policy text are treated as untrusted input (prompt-injection tests).
- Tools are allow-listed, time-limited and deterministic; no financial or customer-contact action exists in the code.
- Hidden chain-of-thought is never displayed; only concise rationale, evidence and trace.

## Roadmap

See the phase plan and open questions in [`doc/01-analysis.md`](doc/01-analysis.md).
