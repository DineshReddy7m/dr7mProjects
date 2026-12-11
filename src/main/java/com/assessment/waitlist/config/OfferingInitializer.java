package com.assessment.waitlist.config;

import com.assessment.waitlist.service.data.LearnerDataService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class OfferingInitializer implements ApplicationRunner {

    private final LearnerDataService learnerDataService;
    private final String offeringId;
    private final String courseCode;
    private final String title;
    private final int capacity;

    public OfferingInitializer(
            LearnerDataService learnerDataService,
            @Value("${waitlist.offering.id}") String offeringId,
            @Value("${waitlist.offering.course-code}") String courseCode,
            @Value("${waitlist.offering.title}") String title,
            @Value("${waitlist.offering.capacity}") int capacity
    ) {
        this.learnerDataService = learnerDataService;
        this.offeringId = offeringId;
        this.courseCode = courseCode;
        this.title = title;
        this.capacity = capacity;
    }

    @Override
    public void run(ApplicationArguments args) {
        learnerDataService.getOrCreateOffering(offeringId, courseCode, title, capacity);
    }
}
