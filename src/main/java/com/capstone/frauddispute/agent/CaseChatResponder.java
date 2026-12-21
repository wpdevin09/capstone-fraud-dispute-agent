package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.ProcessorMode;

public interface CaseChatResponder {

    ProcessorMode mode();

    String answer(String caseId, String caseContext, String message);
}
