package com.assessment.waitlist.service.enrollment;

import com.assessment.waitlist.dto.DropResult;
import com.assessment.waitlist.dto.EnrollmentResult;
import com.assessment.waitlist.dto.OfferingStatusResponse;
import com.assessment.waitlist.model.CourseOffering;
import com.assessment.waitlist.model.Enrollment;
import com.assessment.waitlist.model.WaitlistEntry;
import com.assessment.waitlist.service.data.LearnerDataService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Learner Enrollment Service: orchestrates enrollment, dropping, capacity enforcement,
 * and FIFO waitlist promotion for the single course offering.
 *
 * <p>Policy assumptions:
 * <ul>
 *   <li>Prerequisite rule: A learner must exist and have prerequisiteCompleted == true
 *       to enroll or be promoted from the waitlist.</li>
 *   <li>Ineligible learner at front of waitlist: Skip and Retain — an ineligible learner
 *       is skipped (not promoted) and remains in their waitlist position while the earliest
 *       subsequent eligible learner in FIFO order is promoted.</li>
 *   <li>Concurrency: Pessimistic write lock on the CourseOffering row serializes concurrent
 *       enroll and drop operations within database transactions.</li>
 * </ul>
 */
@Service
public class LearnerEnrollmentService {

    private final LearnerDataService learnerDataService;
    private final String offeringId;

    public LearnerEnrollmentService(
            LearnerDataService learnerDataService,
            @Value("${waitlist.offering.id}") String offeringId
    ) {
        this.learnerDataService = learnerDataService;
        this.offeringId = offeringId;
    }

    @Transactional
    public EnrollmentResult enroll(String rawLearnerId) {
        if (rawLearnerId == null || rawLearnerId.isBlank()) {
            return new EnrollmentResult(
                    EnrollmentResult.Status.INVALID_REQUEST,
                    offeringId,
                    rawLearnerId,
                    "Learner ID must not be blank."
            );
        }

        String learnerId = rawLearnerId.trim();
        if (learnerDataService.findLearner(learnerId).isEmpty()) {
            return new EnrollmentResult(
                    EnrollmentResult.Status.INVALID_REQUEST,
                    offeringId,
                    learnerId,
                    "Learner not found: " + learnerId
            );
        }

        CourseOffering offering = learnerDataService.lockOfferingForUpdate(offeringId);

        if (learnerDataService.isEnrolled(offeringId, learnerId)) {
            return new EnrollmentResult(
                    EnrollmentResult.Status.ALREADY_ENROLLED,
                    offeringId,
                    learnerId,
                    "Learner is already enrolled in this offering."
            );
        }

        if (learnerDataService.isWaitlisted(offeringId, learnerId)) {
            return new EnrollmentResult(
                    EnrollmentResult.Status.ALREADY_WAITLISTED,
                    offeringId,
                    learnerId,
                    "Learner is already on the waitlist for this offering."
            );
        }

        if (!learnerDataService.isLearnerEligible(learnerId)) {
            return new EnrollmentResult(
                    EnrollmentResult.Status.PREREQUISITE_NOT_MET,
                    offeringId,
                    learnerId,
                    "Learner does not satisfy the course prerequisite."
            );
        }

        long enrolledCount = learnerDataService.countEnrolled(offeringId);
        if (enrolledCount < offering.getCapacity()) {
            learnerDataService.recordEnrollment(offeringId, learnerId);
            return new EnrollmentResult(
                    EnrollmentResult.Status.ENROLLED,
                    offeringId,
                    learnerId,
                    "Learner enrolled successfully."
            );
        }

        learnerDataService.addToWaitlist(offeringId, learnerId);
        return new EnrollmentResult(
                EnrollmentResult.Status.WAITLISTED,
                offeringId,
                learnerId,
                "Course is full; learner added to waitlist."
        );
    }

    @Transactional
    public DropResult drop(String rawLearnerId) {
        if (rawLearnerId == null || rawLearnerId.isBlank()) {
            return new DropResult(
                    DropResult.Status.INVALID_REQUEST,
                    offeringId,
                    rawLearnerId,
                    null,
                    "Learner ID must not be blank."
            );
        }

        String learnerId = rawLearnerId.trim();
        if (learnerDataService.findLearner(learnerId).isEmpty()) {
            return new DropResult(
                    DropResult.Status.INVALID_REQUEST,
                    offeringId,
                    learnerId,
                    null,
                    "Learner not found: " + learnerId
            );
        }

        learnerDataService.lockOfferingForUpdate(offeringId);

        Optional<Enrollment> existingEnrollment = learnerDataService.findEnrollment(offeringId, learnerId);
        if (existingEnrollment.isPresent()) {
            learnerDataService.removeEnrollment(existingEnrollment.get());

            Optional<String> promotedLearnerId = promoteEarliestEligibleWaitlistedLearner();
            if (promotedLearnerId.isPresent()) {
                return new DropResult(
                        DropResult.Status.DROPPED_AND_PROMOTED,
                        offeringId,
                        learnerId,
                        promotedLearnerId.get(),
                        "Learner dropped and earliest eligible waitlisted learner promoted."
                );
            }

            return new DropResult(
                    DropResult.Status.DROPPED,
                    offeringId,
                    learnerId,
                    null,
                    "Learner dropped; no eligible waitlisted learner to promote."
            );
        }

        Optional<WaitlistEntry> existingWaitlist = learnerDataService.findWaitlistEntry(offeringId, learnerId);
        if (existingWaitlist.isPresent()) {
            learnerDataService.removeFromWaitlist(existingWaitlist.get());
            return new DropResult(
                    DropResult.Status.REMOVED_FROM_WAITLIST,
                    offeringId,
                    learnerId,
                    null,
                    "Learner removed from waitlist."
            );
        }

        return new DropResult(
                DropResult.Status.NOT_ENROLLED,
                offeringId,
                learnerId,
                null,
                "Learner is neither enrolled nor waitlisted in this offering."
        );
    }

    @Transactional(readOnly = true)
    public OfferingStatusResponse getStatus() {
        CourseOffering offering = learnerDataService.findOffering(offeringId)
                .orElseThrow(() -> new IllegalStateException("Course offering not initialized: " + offeringId));

        List<String> enrolledIds = learnerDataService.getEnrollments(offeringId)
                .stream()
                .map(Enrollment::getLearnerId)
                .toList();

        List<String> waitlistedIds = learnerDataService.getWaitlistInFifoOrder(offeringId)
                .stream()
                .map(WaitlistEntry::getLearnerId)
                .toList();

        return new OfferingStatusResponse(
                offering.getOfferingId(),
                offering.getCourseCode(),
                offering.getTitle(),
                offering.getCapacity(),
                enrolledIds.size(),
                waitlistedIds.size(),
                enrolledIds,
                waitlistedIds
        );
    }

    @Transactional
    public OfferingStatusResponse resetOffering(Integer requestedCapacity) {
        CourseOffering offering = learnerDataService.lockOfferingForUpdate(offeringId);
        int effectiveCapacity = (requestedCapacity != null && requestedCapacity >= 1)
                ? requestedCapacity
                : offering.getCapacity();
        learnerDataService.resetOfferingState(offeringId, effectiveCapacity);
        return getStatus();
    }

    private Optional<String> promoteEarliestEligibleWaitlistedLearner() {
        List<WaitlistEntry> queue = learnerDataService.getWaitlistInFifoOrder(offeringId);
        for (WaitlistEntry candidate : queue) {
            if (learnerDataService.isLearnerEligible(candidate.getLearnerId())) {
                learnerDataService.removeFromWaitlist(candidate);
                learnerDataService.recordEnrollment(offeringId, candidate.getLearnerId());
                return Optional.of(candidate.getLearnerId());
            }
            // Policy: Skip and Retain — ineligible candidate stays in queue at their position.
        }
        return Optional.empty();
    }
}
