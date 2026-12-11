package com.assessment.waitlist.dto;

import jakarta.validation.constraints.NotBlank;

public record LearnerRequest(
        @NotBlank(message = "name is required")
        String name,
        boolean prerequisiteCompleted
) {
}
