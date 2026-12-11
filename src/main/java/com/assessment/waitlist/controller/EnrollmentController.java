package com.assessment.waitlist.controller;

import com.assessment.waitlist.dto.DropRequest;
import com.assessment.waitlist.dto.DropResult;
import com.assessment.waitlist.dto.EnrollmentRequest;
import com.assessment.waitlist.dto.EnrollmentResult;
import com.assessment.waitlist.dto.OfferingStatusResponse;
import com.assessment.waitlist.service.enrollment.LearnerEnrollmentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/offering")
public class EnrollmentController {

    private final LearnerEnrollmentService enrollmentService;

    public EnrollmentController(LearnerEnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @PostMapping("/enroll")
    public ResponseEntity<EnrollmentResult> enroll(@RequestBody(required = false) EnrollmentRequest request) {
        String learnerId = request != null ? request.learnerId() : null;
        EnrollmentResult result = enrollmentService.enroll(learnerId);
        if (result.status() == EnrollmentResult.Status.INVALID_REQUEST) {
            return ResponseEntity.badRequest().body(result);
        }
        if (result.status() == EnrollmentResult.Status.PREREQUISITE_NOT_MET) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(result);
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/drop")
    public ResponseEntity<DropResult> drop(@RequestBody(required = false) DropRequest request) {
        String learnerId = request != null ? request.learnerId() : null;
        DropResult result = enrollmentService.drop(learnerId);
        if (result.status() == DropResult.Status.INVALID_REQUEST) {
            return ResponseEntity.badRequest().body(result);
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/status")
    public ResponseEntity<OfferingStatusResponse> getStatus() {
        return ResponseEntity.ok(enrollmentService.getStatus());
    }

    @PostMapping("/reset")
    public ResponseEntity<OfferingStatusResponse> reset(
            @RequestBody(required = false) com.assessment.waitlist.dto.ResetOfferingRequest request
    ) {
        Integer capacity = request != null ? request.capacity() : null;
        return ResponseEntity.ok(enrollmentService.resetOffering(capacity));
    }
}
