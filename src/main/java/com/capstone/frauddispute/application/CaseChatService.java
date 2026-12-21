package com.capstone.frauddispute.application;

import com.capstone.frauddispute.agent.CaseChatResponder;
import com.capstone.frauddispute.agent.PromptRenderer;
import com.capstone.frauddispute.application.CaseViews.CaseView;
import com.capstone.frauddispute.application.CaseViews.ChatAnswer;
import com.capstone.frauddispute.application.Exceptions.InvalidStateException;
import com.capstone.frauddispute.application.Exceptions.ServiceUnavailableException;
import com.capstone.frauddispute.audit.AuditEventType;
import com.capstone.frauddispute.audit.AuditService;
import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.ActorType;
import com.capstone.frauddispute.domain.CaseState;
import com.capstone.frauddispute.domain.FraudCaseRecommendation;
import com.capstone.frauddispute.domain.ProcessorMode;
import com.capstone.frauddispute.memory.CaseMemoryService;
import com.capstone.frauddispute.validation.PiiGuard;
import com.capstone.frauddispute.validation.ValidationException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CaseChatService {

    private static final Logger log = LoggerFactory.getLogger(CaseChatService.class);

    private final Map<ProcessorMode, CaseChatResponder> responders = new EnumMap<>(ProcessorMode.class);
    private final CaseViewAssembler assembler;
    private final CaseMemoryService memory;
    private final PromptRenderer prompts;
    private final PiiGuard piiGuard;
    private final AuditService audit;
    private final CapstoneProperties props;

    public CaseChatService(List<CaseChatResponder> list, CaseViewAssembler assembler, CaseMemoryService memory, PromptRenderer prompts, PiiGuard piiGuard, AuditService audit,
                           CapstoneProperties props) {
        list.forEach(r -> responders.put(r.mode(), r));
        this.assembler = assembler;
        this.memory = memory;
        this.prompts = prompts;
        this.piiGuard = piiGuard;
        this.audit = audit;
        this.props = props;
    }

    public ChatAnswer chat(String caseId, String message, ProcessorMode requested) {
        if (message == null || message.isBlank()) {
            throw new ValidationException("Validation failed", List.of("message is required"));
        }
        if (piiGuard.containsPii(message)) {
            throw new ValidationException("Validation failed", List.of("message appears to contain personal data; remove or mask it"));
        }
        CaseView view = assembler.view(caseId);
        if (view.state() == CaseState.CLOSED) {
            throw new InvalidStateException("Case is CLOSED");
        }
        ProcessorMode mode = requested != null ? requested : props.processorMode();
        String answer;
        if (mode == ProcessorMode.RULES) {
            answer = rulesAnswer(view);
        } else {
            CaseChatResponder responder = responders.get(mode);
            if (responder == null) {
                throw new ValidationException("Validation failed", List.of("no chat responder for mode " + mode.value()));
            }
            memory.touch(caseId);
            try {
                answer = responder.answer(caseId, caseContext(view), message);
            } catch (RuntimeException e) {
                log.warn("Chat model call failed for {}: {}", caseId, e.getClass().getSimpleName());
                throw new ServiceUnavailableException("The language model is unavailable. Try again later or use rules mode.");
            }
        }
        audit.record(caseId, AuditEventType.CHAT_MESSAGE, ActorType.INVESTIGATOR, "mode=" + mode.value() + ", messageHash=" + AuditService.sha256(message).substring(0, 16));
        return new ChatAnswer(caseId, mode, answer);
    }

    String caseContext(CaseView view) {
        StringBuilder sb = new StringBuilder();
        sb.append("caseId: ").append(view.caseId()).append(", state: ").append(view.state()).append('\n');
        sb.append("customerStatement: <untrusted_customer_statement>").append(view.statement().replace("<", "&lt;").replace(">", "&gt;")).append("</untrusted_customer_statement>\n");
        sb.append("claim: ").append(view.claim()).append('\n');
        view.transactions().forEach(t -> sb.append("transaction: ").append(t.transactionId()).append(' ').append(t.amount()).append(' ').append(t.currency()).append(' ')
                .append(t.merchant()).append(' ').append(t.status()).append('\n'));
        if (view.recommendation() == null) {
            sb.append("No analysis has been run for this case yet.\n");
            return sb.toString();
        }
        FraudCaseRecommendation r = view.recommendation().recommendation();
        sb.append("recommendation: ").append(r.classification()).append(", route ").append(r.recommendedRoute()).append(", risk ").append(r.riskLevel())
                .append(", confidence ").append(r.confidence()).append(", humanReviewRequired true\nrationale: ").append(r.rationale()).append('\n');
        sb.append("missingInformation: ").append(r.missingInformation()).append("\nrulesFired: ").append(r.rulesFired()).append('\n');
        sb.append("evidence:\n").append(prompts.toolEvidence(view.evidence())).append('\n');
        view.recommendation().retrievedChunks().forEach(c -> sb.append("policyChunk ").append(c.chunkId()).append(" (").append(c.source()).append(" section ").append(c.section())
                .append(", score ").append(c.score() == null ? "n/a" : "%.3f".formatted(c.score())).append(")\n"));
        return sb.toString();
    }

    private String rulesAnswer(CaseView view) {
        if (view.recommendation() == null) {
            return "No analysis has been run yet. Run the analysis first. Rules mode has no conversational model; switch to an LLM mode for free-form follow-up questions.";
        }
        FraudCaseRecommendation r = view.recommendation().recommendation();
        return "Rules mode has no conversational model. Latest recommendation: %s, route %s, risk %s, confidence %.2f. Rules fired: %s. Missing information: %s. Evidence: %s."
                .formatted(r.classification(), r.recommendedRoute(), r.riskLevel(), r.confidence(), r.rulesFired(), r.missingInformation(), r.evidenceSummary());
    }
}
