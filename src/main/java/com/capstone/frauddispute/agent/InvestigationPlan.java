package com.capstone.frauddispute.agent;

import java.util.List;

public record InvestigationPlan(String intent, String policyQuery, List<String> steps) {
}
