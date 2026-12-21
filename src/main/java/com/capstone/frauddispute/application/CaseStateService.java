package com.capstone.frauddispute.application;

import com.capstone.frauddispute.application.Exceptions.NotFoundException;
import com.capstone.frauddispute.audit.AuditEventType;
import com.capstone.frauddispute.audit.AuditService;
import com.capstone.frauddispute.domain.ActorType;
import com.capstone.frauddispute.domain.CaseState;
import com.capstone.frauddispute.persistence.FraudCaseEntity;
import com.capstone.frauddispute.persistence.FraudCaseRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CaseStateService {

    private final FraudCaseRepository cases;
    private final CaseStateMachine machine;
    private final AuditService audit;
    private final Clock clock;

    public CaseStateService(FraudCaseRepository cases, CaseStateMachine machine, AuditService audit, Clock clock) {
        this.cases = cases;
        this.machine = machine;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public FraudCaseEntity load(String caseId) {
        return cases.findById(caseId).orElseThrow(() -> new NotFoundException("Case not found: " + caseId));
    }

    @Transactional
    public FraudCaseEntity transition(String caseId, CaseState to, ActorType actor, String reason) {
        FraudCaseEntity c = load(caseId);
        machine.assertTransition(c.state, to);
        CaseState from = c.state;
        c.state = to;
        c.updatedAt = Instant.now(clock);
        cases.save(c);
        audit.record(caseId, AuditEventType.STATE_CHANGED, actor, from + " -> " + to + (reason == null ? "" : " (" + reason + ")"));
        return c;
    }
}
