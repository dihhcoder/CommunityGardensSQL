package com.garden.planting.assignment;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EligibleAssignmentTest {

    @Autowired
    MockMvc mvc;

    @Test
    void withoutFiltersListsEveryAssignmentNewestFirst() throws Exception {
        mvc.perform(get("/api/assignments/eligible"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].assignCode", contains("A003", "A004", "A002", "A001", "A005")));
    }

    @Test
    void endedAssignmentIsOnlySelectableInsideItsPeriod() throws Exception {
        mvc.perform(get("/api/assignments/eligible").param("plot", "p003").param("plantDate", "2025-06-30"))
                .andExpect(jsonPath("$[*].assignCode", contains("A002")));
        mvc.perform(get("/api/assignments/eligible").param("plot", "P003").param("plantDate", "2025-07-01"))
                .andExpect(jsonPath("$[*].assignCode", contains("A003")));
    }

    @Test
    void householdMatchesCodeOrLabel() throws Exception {
        mvc.perform(get("/api/assignments/eligible").param("household", "cruz"))
                .andExpect(jsonPath("$[*].assignCode", contains("A004", "A002")));
        mvc.perform(get("/api/assignments/eligible").param("household", "h001"))
                .andExpect(jsonPath("$[*].assignCode", contains("A001")));
    }

    @Test
    void includesDescriptionsStaffNeed() throws Exception {
        mvc.perform(get("/api/assignments/eligible").param("household", "H001"))
                .andExpect(jsonPath("$[0].householdLabel").value("Santos Family"))
                .andExpect(jsonPath("$[0].plotLocation").value("Sector A - Row 1"))
                .andExpect(jsonPath("$[0].plotArea").value(15.25))
                .andExpect(jsonPath("$[0].endDate").doesNotExist());
    }

    @Test
    void noEligibleAssignmentGivesEmptyList() throws Exception {
        mvc.perform(get("/api/assignments/eligible").param("plantDate", "2024-06-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
