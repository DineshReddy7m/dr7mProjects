package com.assessment.waitlist.repository;

import com.assessment.waitlist.model.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    boolean existsByOfferingIdAndLearnerId(String offeringId, String learnerId);

    Optional<Enrollment> findByOfferingIdAndLearnerId(String offeringId, String learnerId);

    long countByOfferingId(String offeringId);

    List<Enrollment> findByOfferingIdOrderByIdAsc(String offeringId);

    void deleteByOfferingId(String offeringId);
}
