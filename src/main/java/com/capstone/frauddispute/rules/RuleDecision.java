package com.capstone.frauddispute.rules;

import com.capstone.frauddispute.domain.Classification;
import com.capstone.frauddispute.domain.RiskLevel;
import com.capstone.frauddispute.domain.Route;
import java.util.List;

public record RuleDecision(String ruleId, Classification classification, Route route, RiskLevel risk, double confidence, List<String> factsUsed, String rationale) {
}
