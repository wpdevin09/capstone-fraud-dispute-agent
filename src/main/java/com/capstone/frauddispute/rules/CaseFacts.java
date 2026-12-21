package com.capstone.frauddispute.rules;

import com.capstone.frauddispute.domain.ClaimInfo;
import com.capstone.frauddispute.domain.Evidence;
import com.capstone.frauddispute.domain.RetrievedChunk;
import java.util.List;

public record CaseFacts(ClaimInfo claim, boolean transactionEvidenceAvailable, boolean duplicateFound, List<Evidence> evidence,
                        boolean contradiction, List<RetrievedChunk> chunks, boolean policyUnavailable) {
}
