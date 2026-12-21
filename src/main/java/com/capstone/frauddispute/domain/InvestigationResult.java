package com.capstone.frauddispute.domain;

import java.util.List;

public record InvestigationResult(Recommendation recommendation, int riskScore,
                                  String rationale, List<String> evidence) {}
