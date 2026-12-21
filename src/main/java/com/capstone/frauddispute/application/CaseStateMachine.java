package com.capstone.frauddispute.application;

import static com.capstone.frauddispute.domain.CaseState.*;

import com.capstone.frauddispute.application.Exceptions.InvalidStateException;
import com.capstone.frauddispute.domain.CaseState;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class CaseStateMachine {

    private static final Map<CaseState, Set<CaseState>> ALLOWED = new EnumMap<>(CaseState.class);

    static {
        ALLOWED.put(NEW, Set.of(ENRICHING));
        ALLOWED.put(ENRICHING, Set.of(READY_FOR_REVIEW, INCOMPLETE, ERROR));
        ALLOWED.put(INCOMPLETE, Set.of(ENRICHING, CLOSED));
        ALLOWED.put(READY_FOR_REVIEW, Set.of(UNDER_REVIEW, ENRICHING));
        ALLOWED.put(UNDER_REVIEW, Set.of(RESOLVED, ENRICHING));
        ALLOWED.put(RESOLVED, Set.of(ENRICHING));
        ALLOWED.put(ERROR, Set.of(ENRICHING));
        ALLOWED.put(CLOSED, Set.of());
    }

    public boolean canTransition(CaseState from, CaseState to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public void assertTransition(CaseState from, CaseState to) {
        if (!canTransition(from, to)) {
            throw new InvalidStateException("Transition " + from + " -> " + to + " is not allowed");
        }
    }
}
