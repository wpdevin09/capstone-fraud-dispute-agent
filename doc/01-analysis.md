# Analysis: Payment Fraud Investigation & Dispute Resolution Agent

Source: `doc/Payment-Fraud-Dispute-Agent-Requirement-Doc.docx` (the file has a `.docx` extension but is plain UTF-8 text).
Purpose: demo / capstone. All data is synthetic. Recommendations are advisory; a human owns the final decision.

---

## 1. Summary

An analyst-facing application that, for a disputed card payment:

1. captures and validates a case (masked data only),
2. gathers evidence through approved, deterministic tools,
3. retrieves applicable policy chunks (RAG) with source and score,
4. produces a schema-validated recommendation (classification, risk, route, citations, missing info),
5. persists everything (case, evidence, tool trace, citations, audit events),
6. supports case-scoped follow-up chat,
7. records the human reviewer's final disposition.

Three interchangeable processing modes sit behind one interface, `FraudCaseProcessor`:

| Mode | Implementation | Needs model? |
|---|---|---|
| `rules` | `RulesFraudCaseAgent` | No |
| `llm-springai` | `SpringAiFraudCaseAgent` (baseline, required) | Yes |
| `llm-langchain4j` | `LangChain4jFraudCaseAgent` (optional, requested for this demo) | Yes |

Diagrams (architecture, workflow, sequences, state machine) are in [section 11](#11-diagrams-and-workflow-details). UI use cases and test evidence steps are in [03-use-cases-and-test-evidence.md](03-use-cases-and-test-evidence.md).

## 2. Confirmed technology stack and scope decisions

| Layer | Choice |
|---|---|
| Frontend | Angular 21, standalone components, signals, plain CSS. Three screens (intake, analysis, review) |
| Backend | Java 21, Spring Boot 3.5, single Maven module, package-per-concern |
| Database | H2 + Flyway migrations |
| AI (baseline) | Spring AI 1.1, `ChatClient`, chat model `global.anthropic.claude-sonnet-5-5` through an OpenAI-compatible LLM gateway |
| Embeddings | Ollama `nomic-embed-text` (768 dimensions) |
| Vector store | Spring AI `SimpleVectorStore` (in-memory), rebuilt at startup or on `/api/knowledge/ingest` |
| AI (optional) | LangChain4j 1.x `AiServices`, same gateway, same tools, same contract |
| Decisions from interview | Docs only in this step; single module; LangChain4j implemented; full 3-screen UI |

Out of scope (per requirement doc): any financial or customer-impacting action (block card, refund, credit, transfer, regulatory report, customer contact), real PII, real core-banking integrations, unreviewed model decisions. Chroma and MCP are optional extras and not planned for this demo.

## 3. Findings on the current repository

The repo holds a small generic baseline that does not match the new requirement. Remove or replace it when implementation starts.

| Existing item | Issue | Action |
|---|---|---|
| `pom.xml` | Boot 3.4.5, Spring AI 1.0.0, no JPA/H2/Flyway/Actuator/Ollama/LangChain4j | Rewrite for Boot 3.5 + Spring AI 1.1 |
| `api/DisputeController`, `domain/*`, `review/ReviewService`, `tools/FraudTools`, `agent/InvestigationAgent` | Different model (`/api/disputes`, `PENDING_REVIEW`, `APPROVED/REJECTED`), in-memory only, no audit, RAG, memory, rules mode, states | Delete; re-create per section 5 |
| `application.yml` | Direct OpenAI key and `gpt-4o-mini` | Replace with gateway + Ollama config |
| `target/` (committed build output; `.gitignore` already lists it) | Stale artefacts | Remove from the working tree and verify it is not tracked |
| `README.md` | Describes old API | Rewritten (done in this step) |
| Missing | Frontend, migrations, prompts, policy knowledge pack, `AGENTS.md`, `.env.example`, tests for the requirement | Create |

The requirement doc warns about a "renamed copy of the loan-underwriting demo". The delete-and-rebuild approach avoids that.

## 4. Requirement breakdown

### 4.1 User stories and where they land

| Story | Capability | Backend module (package) | UI |
|---|---|---|---|
| US-01 | Create a validated case | `api`, `application`, `domain` | Intake screen |
| US-02 | Run analysis using tools | `application`, `agent`, `tools` | Analysis screen |
| US-03 | See plan, tools called, signals, open questions | `domain` (ToolTrace, Evidence), `api` | Analysis screen trace panel |
| US-04 | Policy-grounded recommendation with sources | `knowledge`, `agent` | Citations list |
| US-05 | Case-scoped follow-up chat | `memory` | Chat panel |
| US-06 | Switch LLM / rules | `config`, `application` | Mode selector |
| US-07 | Immutable audit sequence | `audit`, `persistence` | Review screen audit timeline |
| US-08 | Ingest policies, rebuild index | `knowledge` | Optional admin button |
| US-09 | Tests with deterministic mocks | `src/test` (mock `ChatModel`/stub processors) | n/a |
| US-10 | Record human disposition and reason | `application`, `persistence` | Review screen |

### 4.2 Case state machine

Enforced in `FraudCaseService` (never by the model).

```
NEW -> ENRICHING -> READY_FOR_REVIEW -> UNDER_REVIEW -> RESOLVED
                \-> INCOMPLETE -> ENRICHING | CLOSED
UNDER_REVIEW -> ENRICHING (more info requested)
ERROR -> ENRICHING (retry)
RESOLVED -> reopen only through an audited action
```

Every transition writes an `AuditEvent`. Invalid transitions return a 409 error contract.

### 4.3 Inputs and validation

Server-generated `caseId` (e.g. `CASE-2026-0001`). Required: statement non-empty, `customerRef` masked/tokenised (pattern check, e.g. `CUST-[A-Z0-9]{4,}`), transaction amount > 0, allowed currency and status enums, `transactionId` unique within the case, `consentToInvestigate` true, controlled claim values. Attachments are metadata only. Reject anything resembling an email, card PAN or phone in free text (simple PII guard) for the demo.

### 4.4 Tools (8)

`getTransactionDetails`, `getCustomerRiskSignals`, `checkDeviceAndGeoSignals`, `getMerchantRiskSignals`, `getPriorDisputes`, `calculateCaseSla`, `retrievePolicyEvidence`, `saveAuditEvent`.

- Synthetic data derived from a stable hash of `(deterministic-seed + masked reference)`, so the same input always gives the same output.
- Each returns a typed result with provenance (`source`, `observedAt`), has a timeout, and fails safely (found=false / error status, never a made-up value).
- Every call writes a `ToolTrace` (name, request hash, status, duration, summary).
- For the demo, specific references trigger specific scenarios (see section 9) so all test scenarios T01-T12 are reproducible.
- Design choice: tools are plain framework-neutral beans (`EvidenceTools` logic in `tools`). Thin adapters expose them to Spring AI (`@Tool`) and LangChain4j (`@Tool`) so both frameworks use identical logic.

### 4.5 Decision model

Classifications: `UNAUTHORISED_TRANSACTION`, `MERCHANT_OR_BILLING_DISPUTE`, `DUPLICATE_OR_PROCESSING_ERROR`, `CUSTOMER_QUERY`, `INSUFFICIENT_EVIDENCE`.
Routes: `FRAUD_INVESTIGATION`, `MERCHANT_DISPUTE`, `PAYMENT_OPERATIONS`, `SERVICE_RESOLUTION`, `MANUAL_REVIEW`.
Risk: `LOW | MEDIUM | HIGH`.

Rules (configurable priorities and thresholds in `application.yml`, each with a rule ID):

| Rule ID | Condition | Result |
|---|---|---|
| R-01 | Required evidence missing (e.g. transaction lookup unavailable) | INSUFFICIENT_EVIDENCE, MANUAL_REVIEW |
| R-02 | No policy chunk above threshold | MANUAL_REVIEW, "policy evidence not found" |
| R-03 | Duplicate fingerprint (merchant + amount + time window) | DUPLICATE_OR_PROCESSING_ERROR, PAYMENT_OPERATIONS |
| R-04 | Two or more independently sourced high-severity signals | UNAUTHORISED_TRANSACTION, FRAUD_INVESTIGATION |
| R-05 | Merchant recognised and fulfilment/cancellation/amount disputed | MERCHANT_OR_BILLING_DISPUTE, MERCHANT_DISPUTE |
| R-06 | No loss claim | CUSTOMER_QUERY, SERVICE_RESOLUTION |
| R-07 | Contradictory signals (device vs geo) | Lower confidence or MANUAL_REVIEW, contradiction listed |

Exact evaluation order is configured; the document states it as "configurable" without giving an order (see open question Q6).

### 4.6 Output contract and validation

`FraudCaseRecommendation` matches section 4.3 of the requirement doc: `caseId, classification, riskLevel, recommendedRoute, confidence, humanReviewRequired, evidenceSummary[], policyCitations[{source,section,chunkId}], missingInformation[], rulesFired[], toolTraceIds[], rationale`.

`RecommendationValidator` (framework-neutral, used by every processor and unit-tested):

- enums must be known; confidence in [0,1],
- `humanReviewRequired` forced/required true,
- at least one evidence item, or classification is INSUFFICIENT_EVIDENCE,
- policy source metadata required if rationale claims a policy requirement,
- citations must reference chunk IDs actually retrieved for this case (anti-fabrication),
- on failure: bounded retry/repair (configurable, default 1), then manual-review fallback; raw model error never returned to the client.

### 4.7 RAG

- Synthetic knowledge pack (6 Markdown files) in `src/main/resources/knowledge/` with front matter: `documentId, version, status, owner, approvedFor, effectiveDate`.
- Chunk by `##` section heading; metadata preserved per chunk: `documentId, version, section, chunkId, source, ingestedAt`.
- Embeddings: Ollama `nomic-embed-text` (768-dim). Store: `SimpleVectorStore`. Search: Top-K 4, similarity threshold 0.72 (both configurable; threshold likely needs tuning for this model, see Q9).
- Retrieval returns chunk, source, section, score. Empty result means the agent abstains (R-02).
- Re-ingest replaces chunks for a document whose version changed (stale-document replacement test).
- Policy text is treated as untrusted data (prompt-injection control).

### 4.8 Memory

- Chat memory keyed by `caseId` only. Spring AI: `MessageWindowChatMemory` with a JDBC-backed `ChatMemoryRepository` (H2) or in-memory for the demo; LangChain4j: `MessageWindowChatMemory` with `chatMemoryProvider(caseId)`.
- Both frameworks must follow the same isolation rule, covered by a test: a fact in Case A is not recalled in Case B (T08).
- Retention is configurable (max messages, TTL).
- Memory holds follow-up chat only. Evidence and recommendation live in the DB and are re-injected into the prompt as `caseSummary`/`toolEvidence`.

### 4.9 API

| Method | Endpoint | Notes |
|---|---|---|
| POST | `/api/cases` | Create case, state NEW |
| POST | `/api/cases/{caseId}/analyze?mode=` | Idempotent; NEW -> ENRICHING -> READY_FOR_REVIEW / INCOMPLETE |
| GET | `/api/cases/{caseId}` | Case, evidence, tool trace, recommendation, review, audit |
| GET | `/api/cases` | List (needed by UI; not in the doc, see Q10) |
| POST | `/api/cases/{caseId}/chat` | Case-scoped follow-up |
| POST | `/api/cases/{caseId}/review` | Disposition + reason; state UNDER_REVIEW -> RESOLVED |
| POST | `/api/knowledge/ingest` | Rebuild index |
| GET | `/api/knowledge/search?q=` | Chunks and scores |
| GET | `/actuator/health` | App, DB, plus gateway/Ollama indicators |

Stable error contract: `{timestamp, status, code, message, details[]}` via `@RestControllerAdvice`.

### 4.10 Persistence (H2 + Flyway)

Tables: `fraud_case`, `transaction_claim`, `evidence_item`, `recommendation`, `policy_citation`, `tool_trace`, `audit_event` (append-only, no UPDATE/DELETE path in code, and a DB trigger or no-update repository), `human_review`, plus chat-memory table if JDBC memory is chosen. Migrations `V1__...` upward. Recommendation stores `mode`, `model`, `promptVersion`, `configVersion` for reproducibility. A human review never overwrites the original recommendation (T12).

### 4.11 Configuration

```yaml
capstone:
  processor-mode: llm-springai   # rules | llm-springai | llm-langchain4j
  human-review-required: true
  retrieval: { top-k: 4, similarity-threshold: 0.72 }
  tools: { deterministic-seed: training-v1, timeout-ms: 2000 }
  safety: { allow-financial-actions: false, allow-customer-contact: false }
  llm: { max-retries: 1, timeout-seconds: 30 }
```

Gateway: `spring.ai.openai.base-url`, `api-key` from env. Ollama: `spring.ai.ollama.base-url`, embedding model `nomic-embed-text`. Both Spring AI starters on the classpath need `spring.ai.model.chat=openai` and `spring.ai.model.embedding=ollama` so each handles only its own job.

### 4.12 Frontend (Angular 21)

Standalone components, signals, plain CSS, no UI library. Routes:

1. `/cases/new`: intake form (fields from 3.2, client validation, masked-reference hint, privacy notice).
2. `/cases/:id`: analysis: mode selector, Analyze button, state chip, plan, tool-trace table, evidence, retrieved chunks and scores, recommendation card with the human-review badge, missing info, contradictions, follow-up chat.
3. `/cases/:id/review`: recommendation vs evidence, accept/modify route, request more info, notes, audit timeline; financial actions shown as disabled/blocked.

Plus a case list at `/cases`. `ApiService` using `HttpClient`, dev proxy to `:8080`. For the demo the built Angular app can also be copied into Spring Boot static resources (optional).

## 5. Key design decisions and rationale

| Decision | Rationale |
|---|---|
| `FraudCaseProcessor` is framework-neutral (domain types only) | Requirement 8.1; lets rules, Spring AI and LangChain4j be swapped by config |
| Deterministic evidence gathering separate from LLM interpretation | Requirement section 5; reproducible demos and tests |
| Tool logic once, thin per-framework adapters | Avoids two diverging tool implementations; fair comparison |
| Retrieval through one `PolicyKnowledgeService` (Spring AI `VectorStore`); LangChain4j agent receives the same retrieved context | One knowledge pack, one index, one set of citations; LangChain4j still shows `AiServices`, `@Tool`, memory. A native LangChain4j `EmbeddingStore` is an optional extra (Q5) |
| State machine and audit written by services, not by the model | "Do not let the model own state transitions" |
| Validator checks citations against actually-retrieved chunk IDs | Blocks fabricated citations |
| Single mode per request path (never both frameworks together) | Requirement 8.3 |
| Single Maven module with strict packages and ArchUnit-style dependency test (optional) | User choice; boundaries still enforced |

## 6. Risks and mitigations

| Risk | Mitigation |
|---|---|
| Model ID `global.anthropic.claude-sonnet-5-5` or gateway lacks tool calling / JSON mode | Smoke-test early; keep rules fallback; parse JSON defensively |
| Gateway or Ollama unavailable during demo | Fall back to rules/manual review; health indicators; tests never call live services |
| Similarity threshold 0.72 may reject everything with `nomic-embed-text` | Make configurable; tune using the labelled query set; expose scores in search endpoint |
| Both Spring AI and LangChain4j on classpath: dependency/version clashes (Jackson, HTTP clients) | Pin versions via BOMs, verify in CI build |
| Two starters (OpenAI + Ollama) fight over auto-configuration | Set `spring.ai.model.*` properties explicitly |
| Model output unstable | Temperature 0, schema validation, bounded retry, fallback |
| Prompt injection via statement or policy text | Delimit untrusted content, system rules, injection test T10 |
| PII entered by users | Input pattern guard, masked references, log redaction |
| Node not installed in this environment | Document prerequisites; backend and frontend are independently runnable |

## 7. Test strategy

Deterministic first, no live model by default; live-LLM tests are opt-in (`-Dlive=true` or a Maven profile).

| Level | Examples |
|---|---|
| Unit | Validators, state machine, each rule R-01..R-07, hash-based tool repeatability (T11), recommendation validator, chunker |
| Slice/integration | Flyway + JPA repositories, audit append-only, controllers (`MockMvc`) with stub processors |
| Processor tests | `SpringAiFraudCaseAgent` and `LangChain4jFraudCaseAgent` with a mocked chat model: malformed JSON (T09), injection (T10), provider failure |
| RAG | Relevant retrieval, abstention (T05), stale-document replacement. Uses a fake embedding model with fixed vectors so no Ollama is needed |
| Memory | T08 isolation for both frameworks |
| End-to-end | Five synthetic cases, mapped to T01-T07, T12; at least four distinct tools invoked |
| Frontend | Angular unit tests for services and key components (`ng test`) |

## 8. Delivery phases

| Phase | Deliverable | Exit evidence |
|---|---|---|
| 0 Plan | These docs, backlog, sample cases | Docs approved, open questions answered |
| 1 Foundation | Clean repo, new `pom.xml`, health, `AGENTS.md`, domain + validation | Build passes |
| 2 Deterministic core | Flyway, persistence, audit, tools, rules mode, state machine, REST API | Rules mode works with no model |
| 3 Spring AI agent | Prompt templates, tool adapters, structured output, validation, fallback | Valid recommendation or safe fallback |
| 4 Grounding and memory | Knowledge pack, ingestion, retrieval, citations, case memory | T05, T08 pass |
| 5 Angular UI | 3 screens + case list | Full demo flow in browser |
| 6 LangChain4j | `LangChain4jFraudCaseAgent` on the same contract | Same test suite passes; comparison note |
| 7 Hardening and demo | Failure paths, injection tests, observability, demo script, self-review | Definition of done met |

## 9. Synthetic scenarios (proposed)

| # | Case | Trigger | Expected |
|---|---|---|---|
| 1 | Unrecognised CNP, new device, geo anomaly (sample case from doc 15.1) | `CUST-9F2A`, `MRC-STREAM-14` | UNAUTHORISED_TRANSACTION / FRAUD_INVESTIGATION / HIGH |
| 2 | Recognised merchant, non-delivery | `claimedIssue=NOT_RECEIVED`, `recognisesMerchant=true` | MERCHANT_DISPUTE |
| 3 | Duplicate charge | Same merchant/amount/time | PAYMENT_OPERATIONS |
| 4 | Transaction lookup unavailable | Reserved ref e.g. `TXN-UNAVAILABLE` | INSUFFICIENT_EVIDENCE |
| 5 | Customer query only | `claimedIssue=QUERY` | SERVICE_RESOLUTION |
| 6 (extra) | Contradictory device/geo | Reserved customer ref | Contradiction listed, reduced confidence |

## 10. Open questions to clarify after analysis

Items marked **(default)** have a proposed assumption so work can start if you do not answer.

| # | Question | Default assumption |
|---|---|---|
| Q1 | LLM gateway: base URL, auth style (Bearer key via env var?), and does it support tool/function calling and JSON-mode for `global.anthropic.claude-sonnet-5-5`? Is the model ID exactly that string? | OpenAI-compatible `/v1/chat/completions`, Bearer key in `LLM_GATEWAY_API_KEY`, tool calling supported |
| Q2 | Will Ollama run locally at `http://localhost:11434` with `nomic-embed-text` pulled? Is Docker/Ollama installable on the demo machine? | Yes, local default port |
| Q3 | Node/npm version available for Angular 21 (needs Node 20.19+ or 22.12+)? Node is not installed in this workspace now | Install Node 22 LTS |
| Q4 | H2 storage: in-memory (reset on restart) or file-based (persists across demo restarts)? | File-based `./data/fraud-dispute`, with H2 console enabled on the dev profile only |
| Q5 | LangChain4j RAG: reuse the shared Spring AI retrieval (default), or also build a native LangChain4j `EmbeddingStore` + `ContentRetriever` for a fuller comparison? | Reuse shared retrieval |
| Q6 | Rules evaluation order/priority and whether rules should run as a safety net after LLM output (e.g. override LLM when R-01/R-02 fire)? | Order R-01, R-02, R-03, R-04, R-05, R-06; rules never override the LLM but are logged for comparison, except R-01/R-02 which force manual review |
| Q7 | Mode selection: global config only, or per-request (`?mode=` / UI selector) so the demo can switch live? | Per-request override of the configured default |
| Q8 | Authentication: none for the demo, or a simple reviewer identity (header/login) for audit `actor`? | No auth; reviewer name typed in the form; note the production gap |
| Q9 | Similarity threshold 0.72 is from the doc; accept retuning it for `nomic-embed-text` after measuring? | Yes, tune and document |
| Q10 | Add `GET /api/cases` (list) and `GET /api/cases/{id}/audit` beyond the minimum API surface? | Yes |
| Q11 | Chat: synchronous responses or streaming (SSE)? | Synchronous |
| Q12 | Should the Angular build be served by Spring Boot (single jar demo) or run separately via `ng serve`? | Separate `ng serve` with proxy; optional static-copy step |
| Q13 | Prompt log/issue log: keep a `doc/prompt-log.md` for the prompt history required in the checklist? | Yes |
| Q14 | Is the `.docx` meant to be a real Word file? The supplied file is plain text with a `.docx` extension, so Word will not open it | Keep as is; consider converting to `.md` |
| Q15 | Repo clean-up: confirm deletion of `src/`, `pom.xml`, `target/` and `README` content at the start of implementation (not done in this step) | Delete on your go-ahead |
| Q16 | Retention policy numbers for chat memory (messages and TTL) and for stored traces? | 20 messages, 24 h TTL, traces kept until DB reset |

---

## 11. Diagrams and workflow details

All diagrams use Mermaid (rendered by GitHub and most Markdown previews).

### 11.1 High-level architecture

```mermaid
flowchart LR
    subgraph UI["Angular 21 UI"]
        S1["Screen 1: Intake"]
        S2["Screen 2: Analysis + Chat"]
        S3["Screen 3: Review + Audit"]
    end

    subgraph BE["Spring Boot 3.5 (single module)"]
        API["api: controllers, DTOs, error contract"]
        APP["application: FraudCaseService, state machine, ReviewService"]
        subgraph PROC["agent: FraudCaseProcessor (selected by mode)"]
            R["RulesFraudCaseAgent"]
            SA["SpringAiFraudCaseAgent"]
            LC["LangChain4jFraudCaseAgent"]
        end
        TOOLS["tools: EvidenceTools (deterministic)"]
        KNOW["knowledge: PolicyKnowledgeService (RAG)"]
        MEM["memory: CaseMemoryService (by caseId)"]
        RULES["rules: RuleEngine"]
        VAL["validation: RecommendationValidator"]
        AUD["audit: AuditService (append-only)"]
        PERS["persistence: JPA + Flyway"]
    end

    DB[("H2")]
    GW["LLM gateway (OpenAI-compatible)<br/>global.anthropic.claude-sonnet-5-5"]
    OL["Ollama<br/>nomic-embed-text"]
    VS[("In-memory VectorStore<br/>SimpleVectorStore")]

    S1 & S2 & S3 -->|REST /api| API
    API --> APP
    APP --> PROC
    APP --> AUD
    APP --> PERS
    R --> RULES
    SA & LC --> TOOLS
    SA & LC --> KNOW
    SA & LC --> MEM
    SA & LC --> VAL
    R --> TOOLS
    TOOLS --> AUD
    KNOW --> VS
    KNOW -->|embeddings| OL
    SA & LC -->|chat + tool calls| GW
    PERS --> DB
    AUD --> PERS
```

Reading guide: the UI only talks to `api`; `application` owns state and audit; exactly one processor runs per request; the rules mode never touches the gateway.

### 11.2 Layered view and trust boundaries

```mermaid
flowchart TB
    subgraph Untrusted["Untrusted input"]
        U1["Customer statement"]
        U2["Policy document text"]
        U3["Model output"]
    end
    subgraph Trusted["Trusted, application-controlled"]
        T1["Intake validation + PII guard"]
        T2["Deterministic tools (allow-listed, timeouts)"]
        T3["Schema + citation validator"]
        T4["State machine + audit"]
        T5["Human reviewer decision"]
    end
    U1 --> T1 --> T2 --> T3
    U2 -->|delimited as data| T3
    U3 --> T3 --> T4 --> T5
```

### 11.3 End-to-end workflow (analysis to disposition)

```mermaid
flowchart TD
    A([Service agent submits case]) --> B{Intake valid?<br/>masked refs, amount > 0,<br/>consent, no PII}
    B -- no --> B1[400 error contract] --> A
    B -- yes --> C[Persist case, state NEW<br/>audit CASE_CREATED]
    C --> D[Investigator clicks Analyze<br/>chooses mode]
    D --> E[State ENRICHING<br/>audit ANALYSIS_STARTED]
    E --> F[Classify intent + short plan]
    F --> G[Call tools:<br/>transaction, customer risk, device/geo,<br/>merchant, prior disputes, SLA]
    G --> H{Required evidence<br/>available?}
    H -- no --> I[INSUFFICIENT_EVIDENCE<br/>state INCOMPLETE] --> Z1([Evidence request / manual review])
    H -- yes --> J[Retrieve policy chunks<br/>Top-K 4, threshold 0.72]
    J --> K{Any chunk above<br/>threshold?}
    K -- no --> L[Abstain: MANUAL_REVIEW<br/>policy evidence not found]
    K -- yes --> M[Combine facts + evidence + policy<br/>list contradictions and missing info]
    L --> N
    M --> N[Generate recommendation<br/>rules or LLM]
    N --> O{Valid against schema<br/>and citations?}
    O -- no --> P{Retries left?}
    P -- yes --> N
    P -- no --> Q[Fallback: manual-review<br/>recommendation, no raw error shown]
    O -- yes --> R
    Q --> R[Persist recommendation, citations,<br/>tool traces, humanReviewRequired=true<br/>state READY_FOR_REVIEW]
    R --> S[Reviewer opens case<br/>state UNDER_REVIEW]
    S --> T{Reviewer action}
    T -- follow-up --> U[Case-scoped chat] --> S
    T -- more info --> E
    T -- disposition --> V[Save disposition + reason<br/>original recommendation kept<br/>state RESOLVED, audit REVIEW_RECORDED]
    V --> W([End: no financial or customer action executed])
```

### 11.4 Sequence: create case and run analysis (LLM mode, Spring AI)

```mermaid
sequenceDiagram
    autonumber
    actor Inv as Investigator
    participant UI as Angular UI
    participant API as FraudCaseController
    participant SVC as FraudCaseService
    participant AUD as AuditService
    participant DB as H2
    participant AG as SpringAiFraudCaseAgent
    participant GW as LLM gateway
    participant TL as EvidenceTools
    participant KB as PolicyKnowledgeService
    participant OL as Ollama
    participant VAL as RecommendationValidator

    Inv->>UI: Submit intake form
    UI->>API: POST /api/cases
    API->>SVC: createCase(dto)
    SVC->>SVC: validate, mask check, generate caseId
    SVC->>DB: save case (NEW)
    SVC->>AUD: CASE_CREATED
    API-->>UI: 201 caseId

    Inv->>UI: Analyze (mode=llm-springai)
    UI->>API: POST /api/cases/{id}/analyze
    API->>SVC: analyze(caseId, mode)
    SVC->>DB: state ENRICHING
    SVC->>AUD: ANALYSIS_STARTED
    SVC->>AG: analyze(FraudCaseContext)
    AG->>KB: retrieve(query, topK, threshold)
    KB->>OL: embed query
    OL-->>KB: vector
    KB-->>AG: chunks with source, section, score
    AG->>GW: prompt (case summary, policy context, guardrails) + tool specs
    loop model-selected tool calls
        GW-->>AG: tool call request
        AG->>TL: execute tool (allow-listed)
        TL->>DB: save ToolTrace
        TL->>AUD: TOOL_CALLED
        TL-->>AG: structured result with provenance
        AG->>GW: tool result
    end
    GW-->>AG: JSON recommendation
    AG->>VAL: validate schema, enums, citations, humanReview=true
    alt invalid after bounded retries
        VAL-->>AG: reject
        AG-->>SVC: manual-review fallback
    else valid
        VAL-->>AG: ok
        AG-->>SVC: FraudCaseRecommendation
    end
    SVC->>DB: save recommendation, citations, evidence
    SVC->>DB: state READY_FOR_REVIEW
    SVC->>AUD: RECOMMENDATION_SAVED
    SVC-->>API: case view
    API-->>UI: recommendation + trace
```

### 11.5 Sequence: rules mode (no model)

```mermaid
sequenceDiagram
    autonumber
    participant SVC as FraudCaseService
    participant RA as RulesFraudCaseAgent
    participant TL as EvidenceTools
    participant KB as PolicyKnowledgeService
    participant RE as RuleEngine
    participant VAL as RecommendationValidator

    SVC->>RA: analyze(context)
    RA->>TL: call all eligible tools (fixed order)
    TL-->>RA: signals with provenance
    RA->>KB: retrieve policy chunks (requires Ollama, see Q17)
    KB-->>RA: chunks or empty
    RA->>RE: evaluate(facts, signals, chunks)
    RE-->>RA: result + rule IDs fired + input facts used
    RA->>VAL: validate
    VAL-->>RA: ok
    RA-->>SVC: recommendation (same contract as LLM)
```

Open point: rules mode must work with the model disabled. Whether it should also depend on Ollama for citations is Q17 below.

### 11.6 Sequence: follow-up chat with case-scoped memory

```mermaid
sequenceDiagram
    autonumber
    actor Inv as Investigator
    participant API as FraudCaseController
    participant SVC as FraudCaseService
    participant MEM as CaseMemoryService
    participant AG as Processor (LLM)
    participant GW as LLM gateway

    Inv->>API: POST /api/cases/CASE-A/chat {message}
    API->>SVC: chat(CASE-A, message)
    SVC->>SVC: check case exists and is not CLOSED
    SVC->>MEM: load window(conversationId = CASE-A)
    MEM-->>SVC: only CASE-A messages
    SVC->>AG: answer(message, case facts, recommendation, memory)
    AG->>GW: prompt with guardrails
    GW-->>AG: answer
    AG-->>SVC: answer
    SVC->>MEM: append (CASE-A)
    SVC->>SVC: audit CHAT_MESSAGE (hash only)
    API-->>Inv: answer
    Note over MEM: CASE-B uses a different conversationId,<br/>so facts from CASE-A are never loaded (T08)
```

### 11.7 Sequence: human review and audit

```mermaid
sequenceDiagram
    autonumber
    actor Rev as Reviewer
    participant UI as Angular UI
    participant API as FraudCaseController
    participant SVC as ReviewService
    participant DB as H2
    participant AUD as AuditService

    Rev->>UI: Open review screen
    UI->>API: GET /api/cases/{id}
    API-->>UI: case, evidence, citations, recommendation, audit
    Rev->>UI: Choose disposition (accept / change route / request info) + reason
    UI->>API: POST /api/cases/{id}/review
    API->>SVC: record(caseId, disposition, reason, reviewer)
    SVC->>SVC: check state (UNDER_REVIEW), validate
    alt request more information
        SVC->>DB: state ENRICHING
        SVC->>AUD: MORE_INFO_REQUESTED
    else final disposition
        SVC->>DB: insert HumanReview (recommendation untouched)
        SVC->>DB: state RESOLVED
        SVC->>AUD: REVIEW_RECORDED
    end
    API-->>UI: updated case
    Note over SVC: No card block, refund, credit or customer contact<br/>is executed. Those actions are blocked by design.
```

### 11.8 Sequence: policy ingestion and retrieval

```mermaid
sequenceDiagram
    autonumber
    actor Owner as Policy owner / developer
    participant API as KnowledgeController
    participant KB as PolicyKnowledgeService
    participant CH as PolicyChunker
    participant OL as Ollama (nomic-embed-text)
    participant VS as SimpleVectorStore

    Owner->>API: POST /api/knowledge/ingest
    API->>KB: ingest()
    KB->>KB: read resources/knowledge/*.md, parse header (id, version, owner, status)
    KB->>CH: split by section headings
    CH-->>KB: chunks + metadata (documentId, version, section, chunkId)
    KB->>VS: delete chunks of documents whose version changed
    KB->>OL: embed chunks
    OL-->>KB: 768-dim vectors
    KB->>VS: add(chunks)
    KB-->>API: counts, ingestedAt

    Owner->>API: GET /api/knowledge/search?q=...
    API->>KB: search(q)
    KB->>OL: embed query
    KB->>VS: similaritySearch(topK=4, threshold=0.72)
    VS-->>KB: matches with scores
    KB-->>API: chunks, source, section, score (or empty = abstain)
```

### 11.9 Case state diagram

```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> ENRICHING: analyze
    ENRICHING --> READY_FOR_REVIEW: recommendation saved
    ENRICHING --> INCOMPLETE: evidence missing
    ENRICHING --> ERROR: processing failure
    INCOMPLETE --> ENRICHING: evidence supplied / retry
    INCOMPLETE --> CLOSED: close case
    READY_FOR_REVIEW --> UNDER_REVIEW: reviewer opens
    UNDER_REVIEW --> RESOLVED: disposition recorded
    UNDER_REVIEW --> ENRICHING: more info requested
    ERROR --> ENRICHING: retry after correction
    RESOLVED --> ENRICHING: audited reopen only
    CLOSED --> [*]
```

`CLOSED` appears in the requirement transition table (INCOMPLETE to CLOSED) but is not in the state list; it is treated as a terminal state here (see Q18).

### 11.10 Processor selection and fallback

```mermaid
flowchart TD
    A[analyze request] --> B{mode param or<br/>capstone.processor-mode}
    B -- rules --> R[RulesFraudCaseAgent]
    B -- llm-springai --> S[SpringAiFraudCaseAgent]
    B -- llm-langchain4j --> L[LangChain4jFraudCaseAgent]
    S --> C{Gateway ok and<br/>valid output?}
    L --> C
    C -- yes --> OK[Recommendation]
    C -- "timeout / error / malformed after retries" --> F{Fallback policy}
    F --> M[Manual-review recommendation<br/>safe message, no raw error]
    F -.->|optional| R
    R --> OK
    M --> OK
    OK --> V[Validator: humanReviewRequired=true] --> P[Persist + audit]
```

Whether a failed LLM run falls back to manual review only (default) or also runs the rules agent is Q19.

### 11.11 Evidence and decision flow (rules priority, default order)

```mermaid
flowchart TD
    S([Facts + tool signals + retrieved chunks]) --> R1{R-01<br/>required evidence missing?}
    R1 -- yes --> O1[INSUFFICIENT_EVIDENCE<br/>MANUAL_REVIEW]
    R1 -- no --> R2{R-02<br/>no chunk above threshold?}
    R2 -- yes --> O2[MANUAL_REVIEW<br/>policy evidence not found]
    R2 -- no --> R3{R-03<br/>duplicate fingerprint?}
    R3 -- yes --> O3[DUPLICATE_OR_PROCESSING_ERROR<br/>PAYMENT_OPERATIONS]
    R3 -- no --> R4{R-04<br/>2+ independent high-severity signals?}
    R4 -- yes --> R7{R-07<br/>device vs geo contradiction?}
    R7 -- yes --> O7[Contradiction listed<br/>lower confidence or MANUAL_REVIEW]
    R7 -- no --> O4[UNAUTHORISED_TRANSACTION<br/>FRAUD_INVESTIGATION]
    R4 -- no --> R5{R-05<br/>merchant recognised and<br/>fulfilment/amount disputed?}
    R5 -- yes --> O5[MERCHANT_OR_BILLING_DISPUTE<br/>MERCHANT_DISPUTE]
    R5 -- no --> R6{R-06<br/>no loss claim?}
    R6 -- yes --> O6[CUSTOMER_QUERY<br/>SERVICE_RESOLUTION]
    R6 -- no --> O1
```

The order and the position of R-07 are assumptions pending Q6.

### 11.12 Audit event sequence for the sample case

| # | Event type | Actor | Written by |
|---|---|---|---|
| 1 | `CASE_CREATED` | SERVICE_AGENT | `FraudCaseService` |
| 2 | `STATE_CHANGED` NEW to ENRICHING | SYSTEM | `FraudCaseService` |
| 3 | `ANALYSIS_STARTED` (mode, model, prompt version) | INVESTIGATOR | `FraudCaseService` |
| 4 | `TOOL_CALLED` x N (tool name, request hash, status, duration) | SYSTEM | `EvidenceTools` |
| 5 | `POLICY_RETRIEVED` (chunk IDs, scores) | SYSTEM | `PolicyKnowledgeService` |
| 6 | `RECOMMENDATION_SAVED` | SYSTEM | `FraudCaseService` |
| 7 | `STATE_CHANGED` to READY_FOR_REVIEW, then UNDER_REVIEW | SYSTEM | `FraudCaseService` |
| 8 | `CHAT_MESSAGE` (payload hash only) | INVESTIGATOR | `FraudCaseService` |
| 9 | `REVIEW_RECORDED` (disposition, reason hash) | REVIEWER | `ReviewService` |
| 10 | `STATE_CHANGED` to RESOLVED | SYSTEM | `ReviewService` |

### 11.13 Additional open questions raised by the diagrams

| # | Question | Default assumption |
|---|---|---|
| Q17 | Rules mode needs policy retrieval for citations and R-02. Should it require Ollama, or run fully offline with citations omitted? | Use retrieval when Ollama is up; if not, skip citations, list "policy evidence unavailable" and force MANUAL_REVIEW |
| Q18 | `CLOSED` is used in the transition table but missing from the state list. Add it as a terminal state? | Yes |
| Q19 | When the LLM fails after retries, fall back to manual review only, or run the rules agent and mark the result as a fallback? | Manual review only; rules fallback is a config flag, off by default |

---

## 12. Implementation notes and deviations

Status: implemented. Backend 87 tests and frontend 9 tests pass; the app was also started for real (offline profile) and the sample case produced `FRAUD_INVESTIGATION` / `R-04` / citation `cdp-032`.

### 12.1 Defaults applied to the open questions

| Q | Applied decision |
|---|---|
| Q1/Q2 | Gateway and Ollama are configured by environment variables. Not verified against live services (none available here) |
| Q3 | Node 22 LTS; the build was verified with Node 22.12 and npm 11 |
| Q4 | H2 file database in `./data` (git-ignored); tests use in-memory H2 |
| Q5 | LangChain4j reuses the shared retrieval; it keeps its own `AiServices`, `@Tool` adapter and `ChatMemory` |
| Q6 | Rule order R-01..R-06 from config; R-07 is applied as a modifier (lower confidence by default, or manual review by config) |
| Q7 | Mode is chosen per request (`?mode=`) with `capstone.processor-mode` as default |
| Q8 | No authentication; reviewer name is typed in |
| Q9 | Threshold stays 0.72 for Ollama. Not tuned (no Ollama here). Offline profile uses 0.2 with a local embedding |
| Q10 | Added `GET /api/cases`, `GET /api/cases/{id}/audit`, `start-review`, `reopen`, `close` |
| Q11 | Chat is synchronous |
| Q12 | Frontend runs separately with a dev proxy |
| Q17 | Rules mode needs a working index. If the index is unavailable it abstains (R-02, manual review). The `offline` profile provides embeddings without Ollama |
| Q18 | `CLOSED` added as a terminal state |
| Q19 | LLM failure gives a manual-review recommendation; `capstone.llm.fallback-to-rules=true` switches to the rules agent |

### 12.2 Deviations from the requirement text

- State machine: `READY_FOR_REVIEW -> ENRICHING` is allowed (audited) so a reviewer can re-run analysis in another mode to compare results. The requirement table does not list it.
- Analysis from `UNDER_REVIEW` is refused; use "request more information" in the review instead.
- Evidence and tool traces are stored per analysis run (`run_id`). The case view shows the latest run; older recommendations stay in `recommendationHistory`.
- `saveAuditEvent` is exposed to the model as a tool but can only append an `AGENT_NOTE` event (PII-redacted).
- The model's `toolTraceIds`, `caseId` and citations are not trusted: trace IDs come from the actual session, and citations must reference chunks retrieved for the case.
- `INCOMPLETE` is used when a transaction lookup failed and the outcome is `INSUFFICIENT_EVIDENCE`. Policy abstention alone results in `READY_FOR_REVIEW` with a manual-review route.
- Chat memory is in-memory (window of 20 messages, 24 h TTL), one store per framework, both keyed by `caseId`.
- Not implemented: Chroma, MCP, streaming, authentication, per-case memory persistence.

### 12.3 Residual risks

- Real gateway behaviour was verified once (UC-15, Claude Sonnet through an OpenAI-compatible gateway): tool calling and JSON output work in both frameworks. The model rejected a `temperature` parameter, so it is now not sent unless `LLM_TEMPERATURE` is set. Other models or gateways may behave differently.
- Retrieval quality with `nomic-embed-text` against the 0.72 threshold is unmeasured.
- Rules mode result depends on retrieval: with a strict threshold every case becomes manual review.
