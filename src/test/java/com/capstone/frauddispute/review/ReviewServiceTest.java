package com.capstone.frauddispute.review;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.capstone.frauddispute.agent.InvestigationAgent;
import com.capstone.frauddispute.domain.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReviewServiceTest {

    private final InvestigationAgent agent = mock(InvestigationAgent.class);
    private final ReviewService service = new ReviewService(agent);

    private DisputeCase open() {
        when(agent.investigate(any())).thenReturn(
                new InvestigationResult(Recommendation.ESCALATE, 80, "risky merchant", List.of("merchant score 72")));
        return service.open(new DisputeRequest("T-1", "ACC-1", "I did not make this purchase"));
    }

    @Test
    void newCasesRequireHumanReview() {
        var c = open();
        assertEquals(CaseStatus.PENDING_REVIEW, c.status());
        assertEquals(1, service.pending().size());
    }

    @Test
    void reviewerDecisionIsFinalAndOnlyOnce() {
        var c = open();
        var done = service.decide(c.id(), true, "alice", "ok");
        assertEquals(CaseStatus.APPROVED, done.status());
        assertTrue(service.pending().isEmpty());
        assertThrows(IllegalStateException.class, () -> service.decide(c.id(), false, "bob", "late"));
    }
}
