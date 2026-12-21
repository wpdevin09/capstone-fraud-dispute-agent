package com.capstone.frauddispute.application;

import static com.capstone.frauddispute.domain.CaseState.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.capstone.frauddispute.application.Exceptions.InvalidStateException;
import org.junit.jupiter.api.Test;

class CaseStateMachineTest {

    private final CaseStateMachine machine = new CaseStateMachine();

    @Test
    void allowsDocumentedTransitions() {
        assertThat(machine.canTransition(NEW, ENRICHING)).isTrue();
        assertThat(machine.canTransition(ENRICHING, READY_FOR_REVIEW)).isTrue();
        assertThat(machine.canTransition(ENRICHING, INCOMPLETE)).isTrue();
        assertThat(machine.canTransition(INCOMPLETE, ENRICHING)).isTrue();
        assertThat(machine.canTransition(INCOMPLETE, CLOSED)).isTrue();
        assertThat(machine.canTransition(READY_FOR_REVIEW, UNDER_REVIEW)).isTrue();
        assertThat(machine.canTransition(UNDER_REVIEW, RESOLVED)).isTrue();
        assertThat(machine.canTransition(UNDER_REVIEW, ENRICHING)).isTrue();
        assertThat(machine.canTransition(ERROR, ENRICHING)).isTrue();
        assertThat(machine.canTransition(RESOLVED, ENRICHING)).isTrue();
    }

    @Test
    void rejectsOthers() {
        assertThat(machine.canTransition(NEW, RESOLVED)).isFalse();
        assertThat(machine.canTransition(NEW, READY_FOR_REVIEW)).isFalse();
        assertThat(machine.canTransition(RESOLVED, UNDER_REVIEW)).isFalse();
        assertThat(machine.canTransition(CLOSED, ENRICHING)).isFalse();
        assertThatThrownBy(() -> machine.assertTransition(NEW, RESOLVED)).isInstanceOf(InvalidStateException.class);
    }
}
