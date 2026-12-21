package com.capstone.frauddispute.review;

import com.capstone.frauddispute.agent.InvestigationAgent;
import com.capstone.frauddispute.domain.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/** Human-in-the-loop gate: AI results are never final until a reviewer approves or rejects. */
@Service
public class ReviewService {

    private final Map<String, DisputeCase> cases = new ConcurrentHashMap<>();
    private final InvestigationAgent agent;

    public ReviewService(InvestigationAgent agent) {
        this.agent = agent;
    }

    public DisputeCase open(DisputeRequest request) {
        var result = agent.investigate(request);
        var c = new DisputeCase(UUID.randomUUID().toString(), request, result,
                CaseStatus.PENDING_REVIEW, null, null, Instant.now(), null);
        cases.put(c.id(), c);
        return c;
    }

    public Optional<DisputeCase> find(String id) {
        return Optional.ofNullable(cases.get(id));
    }

    public List<DisputeCase> pending() {
        return cases.values().stream().filter(c -> c.status() == CaseStatus.PENDING_REVIEW).toList();
    }

    public DisputeCase decide(String id, boolean approve, String reviewer, String comment) {
        return cases.compute(id, (k, c) -> {
            if (c == null) throw new NoSuchElementException("Case not found: " + id);
            if (c.status() != CaseStatus.PENDING_REVIEW) throw new IllegalStateException("Case already reviewed");
            return c.reviewed(approve ? CaseStatus.APPROVED : CaseStatus.REJECTED, reviewer, comment);
        });
    }
}
