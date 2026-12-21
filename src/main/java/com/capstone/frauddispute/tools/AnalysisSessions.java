package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.domain.FraudCaseContext;

public final class AnalysisSessions {

    private static final ThreadLocal<AnalysisSession> CURRENT = new ThreadLocal<>();

    private AnalysisSessions() {
    }

    public static Scope open(FraudCaseContext context) {
        AnalysisSession session = new AnalysisSession(context);
        CURRENT.set(session);
        return new Scope(session);
    }

    public static AnalysisSession require() {
        AnalysisSession s = CURRENT.get();
        if (s == null) {
            throw new IllegalStateException("No active analysis session");
        }
        return s;
    }

    public record Scope(AnalysisSession session) implements AutoCloseable {
        @Override
        public void close() {
            CURRENT.remove();
        }
    }
}
