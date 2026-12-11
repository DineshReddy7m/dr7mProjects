package com.assessment.waitlist.service.data;

import com.assessment.waitlist.model.CourseOffering;
import com.assessment.waitlist.model.Enrollment;
import com.assessment.waitlist.model.Learner;
import com.assessment.waitlist.model.WaitlistEntry;
import com.assessment.waitlist.repository.CourseOfferingRepository;
import com.assessment.waitlist.repository.EnrollmentRepository;
import com.assessment.waitlist.repository.LearnerRepository;
import com.assessment.waitlist.repository.WaitlistEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Learner Data Service: owns all persistence and retrieval operations for
 * learners, prerequisite eligibility, course offerings, enrollments, and waitlist entries
 * backed by the embedded H2 database.
 */
@Service
public class LearnerDataService {

    private final LearnerRepository learnerRepository;
    private final CourseOfferingRepository offeringRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final WaitlistEntryRepository waitlistEntryRepository;

    public LearnerDataService(
            LearnerRepository learnerRepository,
            CourseOfferingRepository offeringRepository,
            EnrollmentRepository enrollmentRepository,
            WaitlistEntryRepository waitlistEntryRepository
    ) {
        this.learnerRepository = learnerRepository;
        this.offeringRepository = offeringRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.waitlistEntryRepository = waitlistEntryRepository;
    }

    @Transactional
    public Learner upsertLearner(String learnerId, String name, boolean prerequisiteCompleted) {
        Learner learner = learnerRepository.findById(learnerId)
                .map(existing -> {
                    existing.setName(name);
                    existing.setPrerequisiteCompleted(prerequisiteCompleted);
                    return existing;
                })
                .orElseGet(() -> new Learner(learnerId, name, prerequisiteCompleted));
        return learnerRepository.save(learner);
    }

    @Transactional(readOnly = true)
    public Optional<Learner> findLearner(String learnerId) {
        return learnerRepository.findById(learnerId);
    }

    @Transactional(readOnly = true)
    public List<Learner> findAllLearners() {
        return learnerRepository.findAllByOrderByLearnerIdAsc();
    }

    @Transactional(readOnly = true)
    public boolean isLearnerEligible(String learnerId) {
        return learnerRepository.findById(learnerId)
                .map(Learner::isPrerequisiteCompleted)
                .orElse(false);
    }

    @Transactional
    public CourseOffering getOrCreateOffering(String offeringId, String courseCode, String title, int capacity) {
        return offeringRepository.findById(offeringId)
                .orElseGet(() -> offeringRepository.save(new CourseOffering(offeringId, courseCode, title, capacity)));
    }

    @Transactional(readOnly = true)
    public Optional<CourseOffering> findOffering(String offeringId) {
        return offeringRepository.findById(offeringId);
    }

    public CourseOffering lockOfferingForUpdate(String offeringId) {
        return offeringRepository.findByIdForUpdate(offeringId)
                .orElseThrow(() -> new IllegalStateException("Course offering not initialized: " + offeringId));
    }

    @Transactional(readOnly = true)
    public boolean isEnrolled(String offeringId, String learnerId) {
        return enrollmentRepository.existsByOfferingIdAndLearnerId(offeringId, learnerId);
    }

    @Transactional(readOnly = true)
    public Optional<Enrollment> findEnrollment(String offeringId, String learnerId) {
        return enrollmentRepository.findByOfferingIdAndLearnerId(offeringId, learnerId);
    }

    @Transactional(readOnly = true)
    public long countEnrolled(String offeringId) {
        return enrollmentRepository.countByOfferingId(offeringId);
    }

    @Transactional(readOnly = true)
    public List<Enrollment> getEnrollments(String offeringId) {
        return enrollmentRepository.findByOfferingIdOrderByIdAsc(offeringId);
    }

    @Transactional
    public Enrollment recordEnrollment(String offeringId, String learnerId) {
        return enrollmentRepository.save(new Enrollment(offeringId, learnerId, Instant.now()));
    }

    @Transactional
    public void removeEnrollment(Enrollment enrollment) {
        enrollmentRepository.delete(enrollment);
    }

    @Transactional(readOnly = true)
    public boolean isWaitlisted(String offeringId, String learnerId) {
        return waitlistEntryRepository.existsByOfferingIdAndLearnerId(offeringId, learnerId);
    }

    @Transactional(readOnly = true)
    public Optional<WaitlistEntry> findWaitlistEntry(String offeringId, String learnerId) {
        return waitlistEntryRepository.findByOfferingIdAndLearnerId(offeringId, learnerId);
    }

    @Transactional(readOnly = true)
    public List<WaitlistEntry> getWaitlistInFifoOrder(String offeringId) {
        return waitlistEntryRepository.findByOfferingIdOrderByIdAsc(offeringId);
    }

    @Transactional
    public WaitlistEntry addToWaitlist(String offeringId, String learnerId) {
        return waitlistEntryRepository.save(new WaitlistEntry(offeringId, learnerId, Instant.now()));
    }

    @Transactional
    public void removeFromWaitlist(WaitlistEntry entry) {
        waitlistEntryRepository.delete(entry);
    }

    @Transactional
    public void resetOfferingState(String offeringId, int capacity) {
        enrollmentRepository.deleteByOfferingId(offeringId);
        waitlistEntryRepository.deleteByOfferingId(offeringId);
        offeringRepository.findById(offeringId).ifPresent(offering -> {
            offering.setCapacity(capacity);
            offeringRepository.save(offering);
        });
    }
}
