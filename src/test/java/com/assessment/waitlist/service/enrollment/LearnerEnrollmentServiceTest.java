package com.assessment.waitlist.service.enrollment;

import com.assessment.waitlist.dto.DropResult;
import com.assessment.waitlist.dto.EnrollmentResult;
import com.assessment.waitlist.dto.OfferingStatusResponse;
import com.assessment.waitlist.service.data.LearnerDataService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class LearnerEnrollmentServiceTest {

    @Autowired
    private LearnerDataService learnerDataService;

    @Autowired
    private LearnerEnrollmentService enrollmentService;

    @Value("${waitlist.offering.id}")
    private String offeringId;

    @BeforeEach
    void setUp() {
        learnerDataService.resetOfferingState(offeringId, 2);
        learnerDataService.upsertLearner("L1", "Alice", true);
        learnerDataService.upsertLearner("L2", "Bob", true);
        learnerDataService.upsertLearner("L3", "Charlie", true);
        learnerDataService.upsertLearner("L4", "Diana", true);
        learnerDataService.upsertLearner("L5", "Eve", false);
    }

    @Test
    void enrollsEligibleLearnerWhenCapacityRemains() {
        EnrollmentResult result = enrollmentService.enroll("L1");

        assertThat(result.status()).isEqualTo(EnrollmentResult.Status.ENROLLED);
        OfferingStatusResponse status = enrollmentService.getStatus();
        assertThat(status.enrolledCount()).isEqualTo(1);
        assertThat(status.enrolledLearnerIds()).containsExactly("L1");
        assertThat(status.waitlistCount()).isZero();
    }

    @Test
    void placesEligibleLearnerOnWaitlistWhenCourseIsFull() {
        assertThat(enrollmentService.enroll("L1").status()).isEqualTo(EnrollmentResult.Status.ENROLLED);
        assertThat(enrollmentService.enroll("L2").status()).isEqualTo(EnrollmentResult.Status.ENROLLED);

        EnrollmentResult waitlistResult = enrollmentService.enroll("L3");

        assertThat(waitlistResult.status()).isEqualTo(EnrollmentResult.Status.WAITLISTED);
        OfferingStatusResponse status = enrollmentService.getStatus();
        assertThat(status.enrolledCount()).isEqualTo(2);
        assertThat(status.waitlistedLearnerIds()).containsExactly("L3");
    }

    @Test
    void duplicateEnrollRequestsDoNotCreateDuplicateRecords() {
        assertThat(enrollmentService.enroll("L1").status()).isEqualTo(EnrollmentResult.Status.ENROLLED);
        assertThat(enrollmentService.enroll("L1").status()).isEqualTo(EnrollmentResult.Status.ALREADY_ENROLLED);

        assertThat(enrollmentService.enroll("L2").status()).isEqualTo(EnrollmentResult.Status.ENROLLED);
        assertThat(enrollmentService.enroll("L3").status()).isEqualTo(EnrollmentResult.Status.WAITLISTED);
        assertThat(enrollmentService.enroll("L3").status()).isEqualTo(EnrollmentResult.Status.ALREADY_WAITLISTED);

        OfferingStatusResponse status = enrollmentService.getStatus();
        assertThat(status.enrolledLearnerIds()).containsExactly("L1", "L2");
        assertThat(status.waitlistedLearnerIds()).containsExactly("L3");
    }

    @Test
    void droppingEnrolledLearnerPromotesEarliestEligibleWaitlistedLearnerInFifoOrder() {
        enrollmentService.enroll("L1");
        enrollmentService.enroll("L2");
        enrollmentService.enroll("L3");
        enrollmentService.enroll("L4");

        DropResult dropResult = enrollmentService.drop("L1");

        assertThat(dropResult.status()).isEqualTo(DropResult.Status.DROPPED_AND_PROMOTED);
        assertThat(dropResult.promotedLearnerId()).isEqualTo("L3");

        OfferingStatusResponse status = enrollmentService.getStatus();
        assertThat(status.enrolledLearnerIds()).containsExactly("L2", "L3");
        assertThat(status.waitlistedLearnerIds()).containsExactly("L4");
    }

    @Test
    void prerequisiteFailurePreventsEnrollmentAndWaitlisting() {
        EnrollmentResult whenOpen = enrollmentService.enroll("L5");
        assertThat(whenOpen.status()).isEqualTo(EnrollmentResult.Status.PREREQUISITE_NOT_MET);

        enrollmentService.enroll("L1");
        enrollmentService.enroll("L2");
        EnrollmentResult whenFull = enrollmentService.enroll("L5");
        assertThat(whenFull.status()).isEqualTo(EnrollmentResult.Status.PREREQUISITE_NOT_MET);

        OfferingStatusResponse status = enrollmentService.getStatus();
        assertThat(status.enrolledLearnerIds()).containsExactly("L1", "L2");
        assertThat(status.waitlistedLearnerIds()).isEmpty();
    }

    @Test
    void ineligibleWaitlistedLearnerAtFrontIsSkippedAndRetained() {
        enrollmentService.enroll("L1");
        enrollmentService.enroll("L2");
        enrollmentService.enroll("L3");
        enrollmentService.enroll("L4");

        // L3 loses prerequisite eligibility while waiting at the front of the queue
        learnerDataService.upsertLearner("L3", "Charlie", false);

        DropResult firstDrop = enrollmentService.drop("L1");
        assertThat(firstDrop.status()).isEqualTo(DropResult.Status.DROPPED_AND_PROMOTED);
        assertThat(firstDrop.promotedLearnerId()).isEqualTo("L4");

        // L3 was skipped and retained on the waitlist; L4 was promoted
        OfferingStatusResponse afterFirstDrop = enrollmentService.getStatus();
        assertThat(afterFirstDrop.enrolledLearnerIds()).containsExactly("L2", "L4");
        assertThat(afterFirstDrop.waitlistedLearnerIds()).containsExactly("L3");

        // When L3 regains eligibility and another seat opens, L3 is promoted
        learnerDataService.upsertLearner("L3", "Charlie", true);
        DropResult secondDrop = enrollmentService.drop("L2");
        assertThat(secondDrop.status()).isEqualTo(DropResult.Status.DROPPED_AND_PROMOTED);
        assertThat(secondDrop.promotedLearnerId()).isEqualTo("L3");

        OfferingStatusResponse afterSecondDrop = enrollmentService.getStatus();
        assertThat(afterSecondDrop.enrolledLearnerIds()).containsExactly("L4", "L3");
        assertThat(afterSecondDrop.waitlistedLearnerIds()).isEmpty();
    }

    @Test
    void invalidRequestsAndRepeatedDropsDoNotCorruptState() {
        assertThat(enrollmentService.enroll("").status()).isEqualTo(EnrollmentResult.Status.INVALID_REQUEST);
        assertThat(enrollmentService.enroll("UNKNOWN").status()).isEqualTo(EnrollmentResult.Status.INVALID_REQUEST);
        assertThat(enrollmentService.drop(null).status()).isEqualTo(DropResult.Status.INVALID_REQUEST);
        assertThat(enrollmentService.drop("UNKNOWN").status()).isEqualTo(DropResult.Status.INVALID_REQUEST);

        enrollmentService.enroll("L1");
        enrollmentService.enroll("L2");
        enrollmentService.enroll("L3");

        // Drop L3 from waitlist
        DropResult waitlistDrop = enrollmentService.drop("L3");
        assertThat(waitlistDrop.status()).isEqualTo(DropResult.Status.REMOVED_FROM_WAITLIST);

        // Repeat drop for L3 returns NOT_ENROLLED and does not affect L1/L2
        DropResult repeatWaitlistDrop = enrollmentService.drop("L3");
        assertThat(repeatWaitlistDrop.status()).isEqualTo(DropResult.Status.NOT_ENROLLED);

        // Drop L1, then repeat drop L1
        assertThat(enrollmentService.drop("L1").status()).isEqualTo(DropResult.Status.DROPPED);
        assertThat(enrollmentService.drop("L1").status()).isEqualTo(DropResult.Status.NOT_ENROLLED);

        OfferingStatusResponse status = enrollmentService.getStatus();
        assertThat(status.enrolledLearnerIds()).containsExactly("L2");
        assertThat(status.waitlistedLearnerIds()).isEmpty();
    }

    @Test
    void concurrentEnrollmentsRespectCapacityAndCreateNoDuplicates() throws Exception {
        int totalThreads = 10;
        for (int i = 1; i <= totalThreads; i++) {
            learnerDataService.upsertLearner("C" + i, "Concurrent Learner " + i, true);
        }

        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<EnrollmentResult>> futures = new ArrayList<>();

        for (int i = 1; i <= totalThreads; i++) {
            final String learnerId = "C" + i;
            Callable<EnrollmentResult> task = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return enrollmentService.enroll(learnerId);
            };
            futures.add(executor.submit(task));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int enrolledCount = 0;
        int waitlistedCount = 0;
        for (Future<EnrollmentResult> future : futures) {
            EnrollmentResult res = future.get(10, TimeUnit.SECONDS);
            if (res.status() == EnrollmentResult.Status.ENROLLED) {
                enrolledCount++;
            } else if (res.status() == EnrollmentResult.Status.WAITLISTED) {
                waitlistedCount++;
            }
        }
        executor.shutdown();

        assertThat(enrolledCount).isEqualTo(2);
        assertThat(waitlistedCount).isEqualTo(8);

        OfferingStatusResponse status = enrollmentService.getStatus();
        assertThat(status.enrolledCount()).isEqualTo(2);
        assertThat(status.waitlistCount()).isEqualTo(8);
        assertThat(status.enrolledLearnerIds()).doesNotHaveDuplicates();
        assertThat(status.waitlistedLearnerIds()).doesNotHaveDuplicates();
    }
}
