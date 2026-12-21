export type CaseState = 'NEW' | 'ENRICHING' | 'INCOMPLETE' | 'READY_FOR_REVIEW' | 'UNDER_REVIEW' | 'RESOLVED' | 'ERROR' | 'CLOSED';
export type Route = 'FRAUD_INVESTIGATION' | 'MERCHANT_DISPUTE' | 'PAYMENT_OPERATIONS' | 'SERVICE_RESOLUTION' | 'MANUAL_REVIEW';
export type Severity = 'LOW' | 'MEDIUM' | 'HIGH';
export type ProcessorMode = 'rules' | 'llm-springai' | 'llm-langchain4j';
export type Disposition = 'ACCEPT_RECOMMENDATION' | 'CHANGE_ROUTE' | 'REQUEST_MORE_INFO' | 'REJECT_RECOMMENDATION';

export const ROUTES: Route[] = ['FRAUD_INVESTIGATION', 'MERCHANT_DISPUTE', 'PAYMENT_OPERATIONS', 'SERVICE_RESOLUTION', 'MANUAL_REVIEW'];
export const MODES: { value: ProcessorMode; label: string }[] = [
  { value: 'rules', label: 'Rules (no model)' },
  { value: 'llm-springai', label: 'LLM - Spring AI' },
  { value: 'llm-langchain4j', label: 'LLM - LangChain4j' }
];

export interface Transaction {
  transactionId: string;
  timestamp?: string;
  amount: number;
  currency: string;
  merchant: string;
  channel: string;
  status: string;
}

export interface Claim {
  recognisesMerchant: boolean;
  cardPossession: boolean;
  claimedIssue: string;
  contactOutcome?: string | null;
  note?: string | null;
  consentToInvestigate: boolean;
}

export interface CaseIntake {
  channel: string;
  customerRef: string;
  accountAgeBand: string;
  customerPresent?: boolean | null;
  statement: string;
  transactions: Transaction[];
  claim: Claim;
}

export interface Evidence { type: string; value: string; severity: Severity; source: string; observedAt: string; traceId?: string }
export interface ToolTrace { traceId: string; toolName: string; requestHash: string; status: string; durationMs: number; resultSummary?: string; createdAt: string }
export interface PolicyCitation { source: string; section: string; chunkId: string }

export interface Recommendation {
  caseId: string;
  classification: string;
  riskLevel: Severity;
  recommendedRoute: Route;
  confidence: number;
  humanReviewRequired: boolean;
  evidenceSummary: string[];
  policyCitations: PolicyCitation[];
  missingInformation: string[];
  rulesFired: string[];
  toolTraceIds: string[];
  rationale: string;
}

export interface ChunkView { chunkId: string; source: string; section: string; documentVersion?: string; score?: number; cited: boolean; excerpt?: string }
export interface RecommendationView {
  recommendationId: string;
  mode: ProcessorMode;
  modelName?: string;
  promptVersion?: string;
  configVersion?: string;
  fallback: boolean;
  createdAt: string;
  recommendation: Recommendation;
  plan: string[];
  retrievedChunks: ChunkView[];
  sla?: { queue?: string; targetAt?: string };
}
export interface ReviewView { reviewId: string; reviewer: string; disposition: Disposition; finalRoute?: Route; reason: string; reviewedAt: string }
export interface AuditView { eventId: string; eventType: string; actorType: string; timestamp: string; detail?: string; payloadHash: string }

export interface CaseView {
  caseId: string;
  state: CaseState;
  channel: string;
  customerRef: string;
  accountAgeBand: string;
  statement: string;
  reportedAt: string;
  updatedAt: string;
  claim: Claim;
  transactions: Transaction[];
  evidence: Evidence[];
  toolTraces: ToolTrace[];
  contradictions: string[];
  recommendation?: RecommendationView;
  recommendationHistory: RecommendationView[];
  reviews: ReviewView[];
  audit: AuditView[];
}

export interface CaseSummary { caseId: string; state: CaseState; channel: string; customerRef: string; claimedIssue: string; classification?: string; route?: Route; createdAt: string; updatedAt: string }
export interface ChatAnswer { caseId: string; mode: ProcessorMode; answer: string }
export interface ApiError { status: number; code: string; message: string; details: string[] }
