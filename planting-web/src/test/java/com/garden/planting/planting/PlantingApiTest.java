package com.garden.planting.planting;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PlantingApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void createReturns201WithTheSavedBatch() throws Exception {
        mvc.perform(post("/api/plantings").contentType(MediaType.APPLICATION_JSON).content("""
                        {"plantCode":"PL10","assignCode":"A004","cropCode":"C002",
                         "plantDate":"2025-08-01","methodCode":"DIR","plantArea":2.5}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.planting.plantCode").value("PL10"))
                .andExpect(jsonPath("$.planting.closeDate").doesNotExist())
                .andExpect(jsonPath("$.assignment.plotCode").value("P002"));
    }

    @Test
    void invalidCreateReturns422WithDetails() throws Exception {
        mvc.perform(post("/api/plantings").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.kind").value("validation"))
                .andExpect(jsonPath("$.details.length()").value(6));
    }

    @Test
    void unreadableDateReturns400() throws Exception {
        mvc.perform(post("/api/plantings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plantDate\":\"01/08/2025\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.kind").value("bad_request"));
    }

    @Test
    void missingBatchReturns404() throws Exception {
        mvc.perform(get("/api/plantings/PL99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Planting batch PL99 does not exist."));
    }

    @Test
    void searchAcceptsStatusAndDates() throws Exception {
        mvc.perform(get("/api/plantings").param("status", "ONGOING").param("from", "2025-07-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].plantCode").value(org.hamcrest.Matchers.contains("PL03")));
    }
}
