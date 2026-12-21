package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.RiskLevel;
import com.capstone.frauddispute.domain.Route;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class SlaCalculator {

    private final CapstoneProperties props;

    public SlaCalculator(CapstoneProperties props) {
        this.props = props;
    }

    public Sla calculate(Route route, RiskLevel risk, Instant reportedAt) {
        int base = props.slaHours(route);
        int hours = risk == RiskLevel.HIGH ? Math.max(1, base / 2) : base;
        String explanation = "Base target for " + route + " is " + base + "h" + (risk == RiskLevel.HIGH ? ", halved for HIGH risk" : "");
        return new Sla(route.name() + "_QUEUE", reportedAt.plus(Duration.ofHours(hours)), hours, explanation);
    }

    public record Sla(String queue, Instant targetAt, int hours, String explanation) {
    }
}
