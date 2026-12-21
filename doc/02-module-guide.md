# Module Guide

Which part of the codebase is for what, and how to change it safely.

The backend is a single Maven module. Modularity is enforced by package boundaries and the dependency rules below. Base package: `com.capstone.frauddispute`.

## 1. Target repository layout

```
capstone-fraud-dispute-agent/
├── pom.xml
├── AGENTS.md                       # engineering, security, verification rules
├── README.md
├── .env.example                    # placeholders only
├── doc/
│   ├── Payment-Fraud-Dispute-Agent-Requirement-Doc.docx
│   ├── 01-analysis.md
│   ├── 02-module-guide.md          # this file
├── src/main/java/com/capstone/frauddispute/
│   ├── FraudDisputeAgentApplication.java
│   ├── domain/        ├── persistence/   ├── application/   ├── api/
│   ├── agent/         ├── tools/         ├── knowledge/     ├── memory/
│   ├── audit/         ├── rules/         ├── validation/    └── config/
├── src/main/resources/
│   ├── application.yml, application-dev.yml, application-offline.yml
│   ├── db/migration/               # Flyway V1__..., V2__...
│   ├── prompts/                    # system, analysis-user, chat-system, output-schema (versioned v1)
│   └── knowledge/                  # 6 synthetic policy documents
├── src/test/java/...               # unit, slice, processor, RAG, memory, e2e
└── frontend/                       # Angular 21 app
```

## 2. Backend modules (packages)

| Package | Purpose | Key types | Depends on |
|---|---|---|---|
| `domain` | Pure domain model: no Spring AI, no LangChain4j, no JPA annotations. Enums, records, state rules | `FraudCaseContext`, `FraudCaseRecommendation`, `CaseState`, `Classification`, `Route`, `RiskLevel`, `EvidenceItem`, `PolicyCitation`, `ToolTraceRecord` | nothing |
| `validation` | Framework-neutral validators for intake and AI output | `IntakeValidator`, `RecommendationValidator`, `PiiGuard` | `domain` |
| `persistence` | JPA entities, Spring Data repositories, mappers, Flyway migrations | `FraudCaseEntity`, `RecommendationEntity`, `AuditEventEntity`, repositories | `domain` |
| `audit` | Append-only audit service (no update/delete API) | `AuditService`, `AuditEventType` | `domain`, `persistence` |
| `tools` | Deterministic evidence tools plus stable-hash data generator. Framework-neutral core; thin adapters per framework | `EvidenceTools`, `DeterministicSignalGenerator`, `ToolExecutor` (timeout, trace), `AnalysisSession`, `SlaCalculator`, `SpringAiToolAdapter`, `LangChain4jToolAdapter` | `domain`, `audit` |
| `knowledge` | Policy ingestion, chunking, metadata, retrieval (Spring AI `SimpleVectorStore`, Ollama or local embeddings) | `PolicyKnowledgeService`, `PolicyChunker`, `LocalHashEmbeddingModel`, `KnowledgeConfig` | `domain` |
| `memory` | Case-scoped chat memory and retention | `CaseMemoryService`, Spring AI and LangChain4j memory providers keyed by `caseId` | `domain` |
| `rules` | Deterministic rule engine with rule IDs and configurable priorities | `RuleEngine`, `Rule`, `RuleProperties` | `domain` |
| `agent` | The three processors behind one interface, plus shared prompt/validation loop | `FraudCaseProcessor` (interface), `RulesFraudCaseAgent`, `SpringAiFraudCaseAgent`, `LangChain4jFraudCaseAgent`, `ProcessorRegistry`, `LlmAnalysisRunner`, `PromptRenderer`, `LlmJsonParser`, `InvestigationPlanner` | `domain`, `tools`, `knowledge`, `memory`, `rules`, `validation` |
| `application` | Orchestration: state machine, idempotent analyze, processor selection, review, chat, fallback | `FraudCaseService`, `CaseStateMachine`, `CaseStateService`, `ReviewService`, `CaseChatService`, `CaseViewAssembler` | all of the above except `api` |
| `api` | Thin REST controllers, API DTOs, global error contract | `FraudCaseController`, `KnowledgeController`, `ApiExceptionHandler` | `application` |
| `config` | Beans and properties: gateway chat model, Ollama embeddings, LangChain4j model, mode selection, safety flags, health indicators | `CapstoneProperties`, `SpringAiConfig`, `LangChain4jConfig`, `ProcessorModeConfig` | everything (wiring only) |

### Dependency rules

1. `domain` and `validation` import no framework AI types.
2. `api` only calls `application`. It never calls `agent`, `tools` or repositories directly.
3. Spring AI and LangChain4j types may appear only in `agent`, `tools` (tool adapters), `memory`, `knowledge` and `config`. `domain`, `validation`, `rules`, `application`, `api` and `persistence` import none.
4. `rules` never depends on a model.
5. The model never changes case state. Only `application` does.
6. `ArchitectureTest` (ArchUnit) enforces these rules on every `mvn test`.

## 3. Resource folders

| Path | Purpose |
|---|---|
| `resources/prompts/` | Versioned system and user prompt templates, output schema. Prompt version is stored with every recommendation |
| `resources/knowledge/` | Synthetic policy pack: card-not-present dispute procedure, merchant/billing procedure, duplicate-transaction guide, fraud escalation checklist, customer communication guide, SLA guide. Each has `documentId, version, status, owner, approvedFor, effectiveDate` |
| `resources/db/migration/` | Flyway migrations (never edit an applied migration, add a new one) |

## 4. Frontend modules (Angular 21)

```
frontend/src/app/
├── core/        api.service.ts, models.ts, error.interceptor.ts
├── cases/
│   ├── case-list/        list + state chips
│   ├── case-intake/      Screen 1: validated intake form
│   ├── case-analysis/    Screen 2: mode, plan, tool trace, evidence, citations, recommendation, chat
│   └── case-review/      Screen 3: disposition, notes, audit timeline, blocked actions
├── shared/      state-chip, risk-badge, human-review-badge, trace-table
└── app.routes.ts
```

State uses signals. Styling is plain CSS (global tokens in `styles.css`, component-scoped files).

## 5. How to add or change things

| Change | Where |
|---|---|
| New tool | Add the method to `EvidenceTools`, register in both adapters, add a trace test |
| New rule | Add a `Rule` implementation with an ID in `rules`, set priority in `application.yml`, add a test |
| New policy document | Drop a Markdown file with the header into `resources/knowledge/` and call `/api/knowledge/ingest` |
| New classification or route | Update `domain` enums, `RecommendationValidator`, prompt schema, rules, UI badges, tests |
| Change prompt | New file version in `resources/prompts/`, bump `promptVersion`, update evaluation tests |
| Add a processor (e.g. Chroma-backed or another framework) | Implement `FraudCaseProcessor`, register in `ProcessorRegistry`; nothing else changes |
| New DB column | New Flyway migration |

## 6. Test layout

`src/test/java/com/capstone/frauddispute/` mirrors the main packages. Naming: `*Test` (unit and slice, run by default), `*LiveIT` (needs a live gateway/Ollama, opt-in only).
