package com.assessment.waitlist.dto;

public record DropResult(
        Status status,
        String offeringId,
        String droppedLearnerId,
        String promotedLearnerId,
        String message
) {
    public enum Status {
        DROPPED,
        DROPPED_AND_PROMOTED,
        REMOVED_FROM_WAITLIST,
        NOT_ENROLLED,
        INVALID_REQUEST
    }
}
