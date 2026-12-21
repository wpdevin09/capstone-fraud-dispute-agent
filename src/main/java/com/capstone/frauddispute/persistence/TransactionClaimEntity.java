package com.capstone.frauddispute.persistence;

import com.capstone.frauddispute.domain.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transaction_claim")
public class TransactionClaimEntity {
    @Id
    public String claimId;
    public String caseId;
    @Column(name = "transaction_ref")
    public String transactionRef;
    @Column(name = "txn_timestamp")
    public Instant txnTimestamp;
    public BigDecimal amount;
    public String currency;
    public String merchant;
    @Enumerated(EnumType.STRING)
    @Column(name = "txn_channel")
    public TxChannel txnChannel;
    @Enumerated(EnumType.STRING)
    @Column(name = "txn_status")
    public TxStatus txnStatus;
    @Enumerated(EnumType.STRING)
    public ClaimedIssue issueType;
}
