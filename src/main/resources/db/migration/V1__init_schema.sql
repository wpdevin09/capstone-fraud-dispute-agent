CREATE SEQUENCE case_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE fraud_case (
    case_id              VARCHAR(32)  PRIMARY KEY,
    state                VARCHAR(24)  NOT NULL,
    channel              VARCHAR(24)  NOT NULL,
    customer_ref         VARCHAR(64)  NOT NULL,
    account_age_band     VARCHAR(32)  NOT NULL,
    customer_present     BOOLEAN,
    statement            VARCHAR(4000) NOT NULL,
    consent_to_investigate BOOLEAN    NOT NULL,
    recognises_merchant  BOOLEAN      NOT NULL,
    card_possession      BOOLEAN      NOT NULL,
    claimed_issue        VARCHAR(32)  NOT NULL,
    contact_outcome      VARCHAR(32),
    claim_note           VARCHAR(500),
    attachments_metadata CLOB,
    reported_at          TIMESTAMP(6) NOT NULL,
    created_at           TIMESTAMP(6) NOT NULL,
    updated_at           TIMESTAMP(6) NOT NULL
);

CREATE TABLE transaction_claim (
    claim_id        VARCHAR(40)   PRIMARY KEY,
    case_id         VARCHAR(32)   NOT NULL REFERENCES fraud_case (case_id),
    transaction_ref VARCHAR(64)   NOT NULL,
    txn_timestamp   TIMESTAMP(6)  NOT NULL,
    amount          DECIMAL(15,2) NOT NULL,
    currency        VARCHAR(3)    NOT NULL,
    merchant        VARCHAR(128)  NOT NULL,
    txn_channel     VARCHAR(24)   NOT NULL,
    txn_status      VARCHAR(16)   NOT NULL,
    issue_type      VARCHAR(32)   NOT NULL,
    CONSTRAINT uq_txn_per_case UNIQUE (case_id, transaction_ref)
);

CREATE TABLE tool_trace (
    trace_id       VARCHAR(40)   PRIMARY KEY,
    case_id        VARCHAR(32)   NOT NULL REFERENCES fraud_case (case_id),
    tool_name      VARCHAR(64)   NOT NULL,
    request_hash   VARCHAR(64)   NOT NULL,
    status         VARCHAR(16)   NOT NULL,
    duration_ms    BIGINT        NOT NULL,
    result_summary VARCHAR(1000),
    run_id         VARCHAR(40),
    created_at     TIMESTAMP(6)  NOT NULL
);

CREATE TABLE evidence_item (
    evidence_id VARCHAR(40)   PRIMARY KEY,
    case_id     VARCHAR(32)   NOT NULL REFERENCES fraud_case (case_id),
    type        VARCHAR(24)   NOT NULL,
    evidence_value VARCHAR(1000) NOT NULL,
    severity    VARCHAR(8)    NOT NULL,
    source      VARCHAR(64)   NOT NULL,
    observed_at TIMESTAMP(6)  NOT NULL,
    trace_id    VARCHAR(40),
    run_id      VARCHAR(40)
);

CREATE TABLE recommendation (
    recommendation_id VARCHAR(40)  PRIMARY KEY,
    case_id           VARCHAR(32)  NOT NULL REFERENCES fraud_case (case_id),
    mode              VARCHAR(24)  NOT NULL,
    model_name        VARCHAR(128),
    prompt_version    VARCHAR(32),
    config_version    VARCHAR(32),
    classification    VARCHAR(40)  NOT NULL,
    route             VARCHAR(32)  NOT NULL,
    risk_level        VARCHAR(8)   NOT NULL,
    confidence        DOUBLE       NOT NULL,
    human_review_required BOOLEAN  NOT NULL,
    fallback          BOOLEAN      NOT NULL,
    rationale         CLOB         NOT NULL,
    payload           CLOB         NOT NULL,
    plan              CLOB,
    sla_queue         VARCHAR(64),
    sla_target        TIMESTAMP(6),
    created_at        TIMESTAMP(6) NOT NULL
);

CREATE TABLE policy_citation (
    citation_id       VARCHAR(40)   PRIMARY KEY,
    recommendation_id VARCHAR(40)   NOT NULL REFERENCES recommendation (recommendation_id),
    source            VARCHAR(128)  NOT NULL,
    section           VARCHAR(64)   NOT NULL,
    chunk_id          VARCHAR(64)   NOT NULL,
    document_version  VARCHAR(32),
    score             DOUBLE,
    cited             BOOLEAN       NOT NULL,
    excerpt           VARCHAR(1000)
);

CREATE TABLE audit_event (
    event_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    case_id         VARCHAR(32)  NOT NULL,
    event_type      VARCHAR(40)  NOT NULL,
    actor_type      VARCHAR(24)  NOT NULL,
    event_timestamp TIMESTAMP(6) NOT NULL,
    payload_hash    VARCHAR(64)  NOT NULL,
    detail          VARCHAR(500)
);

CREATE TABLE human_review (
    review_id         VARCHAR(40)  PRIMARY KEY,
    case_id           VARCHAR(32)  NOT NULL REFERENCES fraud_case (case_id),
    recommendation_id VARCHAR(40)  REFERENCES recommendation (recommendation_id),
    reviewer          VARCHAR(64)  NOT NULL,
    disposition       VARCHAR(24)  NOT NULL,
    final_route       VARCHAR(32),
    reason            VARCHAR(2000) NOT NULL,
    reviewed_at       TIMESTAMP(6) NOT NULL
);

CREATE INDEX idx_audit_case ON audit_event (case_id, event_id);
CREATE INDEX idx_evidence_case ON evidence_item (case_id);
CREATE INDEX idx_trace_case ON tool_trace (case_id);
CREATE INDEX idx_rec_case ON recommendation (case_id, created_at);
