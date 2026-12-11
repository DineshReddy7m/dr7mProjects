package com.assessment.waitlist.repository;

import com.assessment.waitlist.model.Learner;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LearnerRepository extends JpaRepository<Learner, String> {

    List<Learner> findAllByOrderByLearnerIdAsc();
}
