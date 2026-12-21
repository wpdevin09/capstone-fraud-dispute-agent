package com.capstone.frauddispute.rules;

import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class RuleEngine {

    private final Map<String, Rule> rules;
    private final CapstoneProperties props;

    public RuleEngine(List<Rule> rules, CapstoneProperties props) {
        this.rules = rules.stream().collect(Collectors.toMap(Rule::id, Function.identity()));
        this.props = props;
    }

    public RuleOutcome evaluate(CaseFacts facts) {
        CapstoneProperties.Rules cfg = props.rules();
        RuleDecision decision = null;
        for (String id : cfg.order()) {
            Rule rule = rules.get(id);
            if (rule == null) {
                continue;
            }
            var hit = rule.evaluate(facts, cfg);
            if (hit.isPresent()) {
                decision = hit.get();
                break;
            }
        }
        if (decision == null) {
            decision = new RuleDecision("R-99", Classification.INSUFFICIENT_EVIDENCE, Route.MANUAL_REVIEW, RiskLevel.MEDIUM, 0.3,
                    List.of("No configured rule matched the available evidence"),
                    "The available evidence does not satisfy any routing rule. Manual review is required.");
        }
        List<String> fired = new ArrayList<>(List.of(decision.ruleId()));
        List<String> factsUsed = new ArrayList<>(decision.factsUsed());
        double confidence = decision.confidence();
        Classification classification = decision.classification();
        Route route = decision.route();
        String rationale = decision.rationale();
        if (facts.contradiction() && facts.transactionEvidenceAvailable()) {
            fired.add("R-07");
            factsUsed.add("Contradictory device and location signals");
            if ("MANUAL_REVIEW".equalsIgnoreCase(cfg.contradictionAction())) {
                route = Route.MANUAL_REVIEW;
                classification = Classification.INSUFFICIENT_EVIDENCE;
                rationale += " Contradictory signals were found, so manual review is selected.";
            } else {
                confidence = Math.max(0.1, confidence - cfg.contradictionConfidencePenalty());
                rationale += " Contradictory signals were found, so confidence is reduced.";
            }
        }
        RuleDecision finalDecision = new RuleDecision(decision.ruleId(), classification, route, decision.risk(), confidence, factsUsed, rationale);
        return new RuleOutcome(finalDecision, fired, factsUsed);
    }
}
