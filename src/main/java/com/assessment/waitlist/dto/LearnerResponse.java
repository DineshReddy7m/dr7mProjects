package com.assessment.waitlist.dto;

public record LearnerResponse(
        String learnerId,
        String name,
        boolean prerequisiteCompleted
) {
}
