package com.assessment.waitlist.repository;

import com.assessment.waitlist.model.WaitlistEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WaitlistEntryRepository extends JpaRepository<WaitlistEntry, Long> {

    boolean existsByOfferingIdAndLearnerId(String offeringId, String learnerId);

    Optional<WaitlistEntry> findByOfferingIdAndLearnerId(String offeringId, String learnerId);

    List<WaitlistEntry> findByOfferingIdOrderByIdAsc(String offeringId);

    long countByOfferingId(String offeringId);

    void deleteByOfferingId(String offeringId);
}
