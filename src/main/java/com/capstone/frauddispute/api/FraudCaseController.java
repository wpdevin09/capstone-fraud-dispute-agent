package com.capstone.frauddispute.api;

import com.capstone.frauddispute.api.ApiDtos.*;
import com.capstone.frauddispute.application.CaseChatService;
import com.capstone.frauddispute.application.CaseViews.*;
import com.capstone.frauddispute.application.FraudCaseService;
import com.capstone.frauddispute.application.ReviewService;
import com.capstone.frauddispute.domain.CaseIntake;
import com.capstone.frauddispute.domain.ProcessorMode;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cases")
public class FraudCaseController {

    private final FraudCaseService cases;
    private final ReviewService reviews;
    private final CaseChatService chat;

    public FraudCaseController(FraudCaseService cases, ReviewService reviews, CaseChatService chat) {
        this.cases = cases;
        this.reviews = reviews;
        this.chat = chat;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CaseView create(@Valid @RequestBody CaseIntake intake) {
        return cases.createCase(intake);
    }

    @GetMapping
    public List<CaseSummary> list() {
        return cases.list();
    }

    @GetMapping("/{caseId}")
    public CaseView get(@PathVariable String caseId) {
        return cases.get(caseId);
    }

    @GetMapping("/{caseId}/audit")
    public List<AuditView> audit(@PathVariable String caseId) {
        return cases.get(caseId).audit();
    }

    @PostMapping("/{caseId}/analyze")
    public CaseView analyze(@PathVariable String caseId, @RequestParam(required = false) ProcessorMode mode, @RequestParam(defaultValue = "false") boolean force) {
        return cases.analyze(caseId, mode, force);
    }

    @PostMapping("/{caseId}/chat")
    public ChatAnswer chat(@PathVariable String caseId, @Valid @RequestBody ChatRequest request) {
        return chat.chat(caseId, request.message(), request.mode() == null || request.mode().isBlank() ? null : ProcessorMode.fromValue(request.mode()));
    }

    @PostMapping("/{caseId}/start-review")
    public CaseView startReview(@PathVariable String caseId, @Valid @RequestBody StartReviewRequest request) {
        return reviews.startReview(caseId, request.reviewer());
    }

    @PostMapping("/{caseId}/review")
    public CaseView review(@PathVariable String caseId, @Valid @RequestBody ReviewRequest request) {
        return reviews.record(caseId, request.reviewer(), request.disposition(), request.finalRoute(), request.reason());
    }

    @PostMapping("/{caseId}/reopen")
    public CaseView reopen(@PathVariable String caseId, @Valid @RequestBody ActorRequest request) {
        return reviews.reopen(caseId, request.reviewer(), request.reason());
    }

    @PostMapping("/{caseId}/close")
    public CaseView close(@PathVariable String caseId, @Valid @RequestBody ActorRequest request) {
        return reviews.close(caseId, request.reviewer(), request.reason());
    }
}
