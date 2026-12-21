package com.capstone.frauddispute.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionClaimRepository extends JpaRepository<TransactionClaimEntity, String> {
    List<TransactionClaimEntity> findByCaseIdOrderByTxnTimestamp(String caseId);
}
