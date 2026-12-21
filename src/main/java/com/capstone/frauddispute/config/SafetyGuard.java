package com.capstone.frauddispute.config;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

@Component
public class SafetyGuard {

    private final CapstoneProperties props;

    public SafetyGuard(CapstoneProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void verify() {
        if (props.safety().allowFinancialActions() || props.safety().allowCustomerContact()) {
            throw new IllegalStateException("Financial actions and customer contact are not supported by this application");
        }
        if (!props.humanReviewRequired()) {
            throw new IllegalStateException("capstone.human-review-required must be true");
        }
    }
}
