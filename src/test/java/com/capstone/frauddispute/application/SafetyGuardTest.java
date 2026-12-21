package com.capstone.frauddispute.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.config.CapstoneProperties.Safety;
import com.capstone.frauddispute.config.SafetyGuard;
import com.capstone.frauddispute.support.TestProps;
import org.junit.jupiter.api.Test;

class SafetyGuardTest {

    private CapstoneProperties with(Safety safety, boolean review) {
        var d = TestProps.defaults();
        return new CapstoneProperties(d.processorMode(), review, d.configVersion(), d.retrieval(), d.tools(), safety, d.llm(), d.knowledge(), d.memory(), d.rules(), d.sla());
    }

    @Test
    void startupFailsWhenFinancialActionsOrContactAreEnabled() {
        assertThatThrownBy(() -> new SafetyGuard(with(new Safety(true, false), true)).verify()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SafetyGuard(with(new Safety(false, true), true)).verify()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SafetyGuard(with(new Safety(false, false), false)).verify()).isInstanceOf(IllegalStateException.class);
        new SafetyGuard(with(new Safety(false, false), true)).verify();
        assertThat(TestProps.defaults().safety().allowFinancialActions()).isFalse();
    }
}
