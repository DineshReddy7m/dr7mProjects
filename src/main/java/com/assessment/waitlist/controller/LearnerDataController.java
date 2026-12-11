package com.assessment.waitlist.controller;

import com.assessment.waitlist.dto.LearnerRequest;
import com.assessment.waitlist.dto.LearnerResponse;
import com.assessment.waitlist.model.Learner;
import com.assessment.waitlist.service.data.LearnerDataService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/learners")
public class LearnerDataController {

    private final LearnerDataService learnerDataService;

    public LearnerDataController(LearnerDataService learnerDataService) {
        this.learnerDataService = learnerDataService;
    }

    @PutMapping("/{learnerId}")
    public ResponseEntity<LearnerResponse> upsertLearner(
            @PathVariable String learnerId,
            @Valid @RequestBody LearnerRequest request
    ) {
        if (learnerId == null || learnerId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        Learner saved = learnerDataService.upsertLearner(
                learnerId.trim(),
                request.name().trim(),
                request.prerequisiteCompleted()
        );
        return ResponseEntity.ok(new LearnerResponse(
                saved.getLearnerId(),
                saved.getName(),
                saved.isPrerequisiteCompleted()
        ));
    }

    @GetMapping("/{learnerId}")
    public ResponseEntity<LearnerResponse> getLearner(@PathVariable String learnerId) {
        return learnerDataService.findLearner(learnerId)
                .map(learner -> ResponseEntity.ok(new LearnerResponse(
                        learner.getLearnerId(),
                        learner.getName(),
                        learner.isPrerequisiteCompleted()
                )))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping
    public ResponseEntity<List<LearnerResponse>> listLearners() {
        List<LearnerResponse> learners = learnerDataService.findAllLearners()
                .stream()
                .map(learner -> new LearnerResponse(
                        learner.getLearnerId(),
                        learner.getName(),
                        learner.isPrerequisiteCompleted()
                ))
                .toList();
        return ResponseEntity.ok(learners);
    }
}
