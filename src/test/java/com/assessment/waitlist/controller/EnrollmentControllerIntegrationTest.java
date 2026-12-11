package com.assessment.waitlist.controller;

import com.assessment.waitlist.service.data.LearnerDataService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EnrollmentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LearnerDataService learnerDataService;

    @Value("${waitlist.offering.id}")
    private String offeringId;

    @BeforeEach
    void setUp() {
        learnerDataService.resetOfferingState(offeringId, 1);
    }

    @Test
    void fullHttpFlowAcrossLearnerDataAndEnrollmentEndpoints() throws Exception {
        // 1. Register learners via LearnerDataController
        mockMvc.perform(put("/api/learners/L100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Alice", "prerequisiteCompleted": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.learnerId").value("L100"))
                .andExpect(jsonPath("$.prerequisiteCompleted").value(true));

        mockMvc.perform(put("/api/learners/L101")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Bob", "prerequisiteCompleted": true}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/learners/L102")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Eve", "prerequisiteCompleted": false}
                                """))
                .andExpect(status().isOk());

        // 2. Enroll L100 -> ENROLLED
        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId": "L100"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENROLLED"));

        // 3. Enroll L101 -> WAITLISTED (capacity is 1)
        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId": "L101"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITLISTED"));

        // 4. Enroll L102 -> 422 PREREQUISITE_NOT_MET
        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId": "L102"}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("PREREQUISITE_NOT_MET"));

        // 5. Drop L100 -> DROPPED_AND_PROMOTED (L101 promoted)
        mockMvc.perform(post("/api/offering/drop")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId": "L100"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DROPPED_AND_PROMOTED"))
                .andExpect(jsonPath("$.promotedLearnerId").value("L101"));

        // 6. Verify status
        mockMvc.perform(get("/api/offering/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolledCount").value(1))
                .andExpect(jsonPath("$.enrolledLearnerIds[0]").value("L101"))
                .andExpect(jsonPath("$.waitlistCount").value(0));

        // 7. Verify learner listing and offering reset endpoints used by the UI
        mockMvc.perform(get("/api/learners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.learnerId == 'L100')]").exists());

        mockMvc.perform(post("/api/offering/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capacity": 2}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity").value(2))
                .andExpect(jsonPath("$.enrolledCount").value(0))
                .andExpect(jsonPath("$.waitlistCount").value(0));

        // 8. Verify interactive UI page is served
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk());
    }
}
