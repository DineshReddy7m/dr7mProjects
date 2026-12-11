package com.assessment.waitlist.dto;

import java.util.List;

public record OfferingStatusResponse(
        String offeringId,
        String courseCode,
        String title,
        int capacity,
        int enrolledCount,
        int waitlistCount,
        List<String> enrolledLearnerIds,
        List<String> waitlistedLearnerIds
) {
}
