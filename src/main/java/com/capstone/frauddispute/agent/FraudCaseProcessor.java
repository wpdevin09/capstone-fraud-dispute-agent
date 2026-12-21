package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.FraudCaseContext;
import com.capstone.frauddispute.domain.FraudCaseRecommendation;
import com.capstone.frauddispute.domain.ProcessorMode;

public interface FraudCaseProcessor {

    ProcessorMode mode();

    FraudCaseRecommendation analyze(FraudCaseContext context);
}
