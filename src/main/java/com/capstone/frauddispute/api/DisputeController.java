package com.capstone.frauddispute.api;

import com.capstone.frauddispute.domain.*;
import com.capstone.frauddispute.review.ReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/disputes")
public class DisputeController {

    public record ReviewDecision(boolean approve, @NotBlank String reviewer, String comment) {}

    private final ReviewService service;

    public DisputeController(ReviewService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DisputeCase open(@Valid @RequestBody DisputeRequest request) {
        return service.open(request);
    }

    @GetMapping("/pending")
    public List<DisputeCase> pending() {
        return service.pending();
    }

    @GetMapping("/{id}")
    public ResponseEntity<DisputeCase> get(@PathVariable String id) {
        return service.find(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/review")
    public DisputeCase review(@PathVariable String id, @Valid @RequestBody ReviewDecision d) {
        return service.decide(id, d.approve(), d.reviewer(), d.comment());
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    String notFound(NoSuchElementException e) { return e.getMessage(); }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    String conflict(IllegalStateException e) { return e.getMessage(); }
}
