package com.assessment.waitlist.repository;

import com.assessment.waitlist.model.CourseOffering;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CourseOfferingRepository extends JpaRepository<CourseOffering, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CourseOffering c WHERE c.offeringId = :offeringId")
    Optional<CourseOffering> findByIdForUpdate(@Param("offeringId") String offeringId);
}
