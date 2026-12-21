package com.capstone.frauddispute.rules;

import com.capstone.frauddispute.config.CapstoneProperties;
import java.util.Optional;

public interface Rule {

    String id();

    Optional<RuleDecision> evaluate(CaseFacts facts, CapstoneProperties.Rules config);
}
