package com.capstone.frauddispute.rules;

import java.util.List;

public record RuleOutcome(RuleDecision decision, List<String> rulesFired, List<String> factsUsed) {
}
