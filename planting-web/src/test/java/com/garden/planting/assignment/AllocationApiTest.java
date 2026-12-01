package com.garden.planting.assignment;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AllocationApiTest {

    private static final String OVERLAP = "Plot 'P003' already has an overlapping assignment during those dates.";

    @Autowired
    MockMvc mvc;

    private ResultActions send(MockHttpServletRequestBuilder req, String json) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions assign(String hh, String plot, String start, String end) throws Exception {
        return send(post("/api/assignments"), """
                {"householdCode":"%s","plotCode":"%s","startDate":"%s","endDate":%s,"remarks":" "}"""
                .formatted(hh, plot, start, end == null ? "null" : "\"" + end + "\""));
    }

    @Test
    void searchOrdersNewestStartFirstAndFilters() throws Exception {
        mvc.perform(get("/api/assignments"))
                .andExpect(jsonPath("$[*].assignCode", contains("A003", "A004", "A002", "A001", "A005")));
        mvc.perform(get("/api/assignments").param("plot", "p003"))
                .andExpect(jsonPath("$[*].assignCode", contains("A003", "A002")));
        mvc.perform(get("/api/assignments").param("household", "cruz"))
                .andExpect(jsonPath("$[*].assignCode", contains("A004", "A002")));
        mvc.perform(get("/api/assignments").param("from", "2025-02-01").param("to", "2025-03-01"))
                .andExpect(jsonPath("$[*].assignCode", contains("A004", "A002")));
        mvc.perform(get("/api/assignments").param("from", "2025-03-01").param("to", "2025-02-01"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(get("/api/assignments").param("assign", "A999"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void loadsSavedValues() throws Exception {
        mvc.perform(get("/api/assignments/a002"))
                .andExpect(jsonPath("$.householdLabel").value("Cruz Household"))
                .andExpect(jsonPath("$.remarks").value("Released after root trial"))
                .andExpect(jsonPath("$.revNo").value(1));
        mvc.perform(get("/api/assignments/A999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/assignments/household-choices"))
                .andExpect(jsonPath("$[*].code", contains("H002", "H003", "H001")));
    }

    @Test
    void nextHouseholdMayStartTheDayAfterAnAssignmentEnds() throws Exception {
        // A004 on P002 ends 2025-12-31.
        assign("H001", "P002", "2026-01-01", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignCode").value("A006"))
                .andExpect(jsonPath("$.endDate").doesNotExist())
                .andExpect(jsonPath("$.remarks").doesNotExist());
    }

    @Test
    void overlapsAreRejectedIncludingTheEndDayAndOpenEndedAssignments() throws Exception {
        // A002 ends 2025-06-30, A003 is open-ended from 2025-07-01.
        assign("H001", "P003", "2025-06-30", "2025-06-30")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value(OVERLAP));
        assign("H001", "P003", "2030-01-01", null).andExpect(jsonPath("$.error").value(OVERLAP));
        assign("H001", "P003", "2024-01-01", "2025-02-01").andExpect(jsonPath("$.error").value(OVERLAP));
        assign("H001", "P003", "2024-01-01", "2025-01-31").andExpect(status().isCreated());
    }

    @Test
    void futureAllocationsBlockLaterOverlaps() throws Exception {
        assign("H001", "P002", "2027-01-01", "2027-06-30").andExpect(status().isCreated());
        assign("H003", "P002", "2027-06-01", null)
                .andExpect(jsonPath("$.error").value("Plot 'P002' already has an overlapping assignment during those dates."));
    }

    @Test
    void createRejectsMissingOrUnknownReferences() throws Exception {
        assign("H001", "P002", "2026-01-10", "2026-01-09")
                .andExpect(jsonPath("$.error").value("End date cannot precede start date."));
        assign("H999", "P002", "2026-01-10", null)
                .andExpect(jsonPath("$.error").value("Household 'H999' does not exist."));
        assign("H001", "P999", "2026-01-10", null)
                .andExpect(jsonPath("$.error").value("Plot 'P999' does not exist."));
        send(post("/api/assignments"), """
                {"householdCode":"H001","plotCode":"P002"}""")
                .andExpect(jsonPath("$.error").value("Start date is required."));
    }

    @Test
    void releaseNeedsEveryBatchClosedByTheEndDate() throws Exception {
        String blocked = "Stale revision number, end date is less than start date, or active planting batches exist.";
        // A001 still has PL04 growing.
        send(post("/api/assignments/A001/release"), """
                {"endDate":"2025-12-31","remarks":"Moved away","revNo":1}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value(blocked));
        // A005 has no batches; the end must be after the start.
        send(post("/api/assignments/A005/release"), """
                {"endDate":"2025-01-01","revNo":1}""")
                .andExpect(jsonPath("$.error").value(blocked));
        send(post("/api/assignments/A005/release"), """
                {"endDate":"2025-09-30","remarks":"Moved away","revNo":1}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endDate").value("2025-09-30"))
                .andExpect(jsonPath("$.remarks").value("Moved away"))
                .andExpect(jsonPath("$.revNo").value(2));
        send(post("/api/assignments/A005/release"), """
                {"endDate":"2025-10-30","revNo":1}""")
                .andExpect(jsonPath("$.error").value(blocked));
    }

    @Test
    void correctionsKeepOtherAssignmentsAndBatchesValid() throws Exception {
        send(put("/api/assignments/A002"), """
                {"startDate":"2025-02-01","endDate":"2025-07-01","revNo":1}""")
                .andExpect(jsonPath("$.error").value("New dates overlap with another assignment on plot 'P003'."));
        // PL02 was planted 2025-02-20 under A002.
        send(put("/api/assignments/A002"), """
                {"startDate":"2025-02-21","endDate":"2025-06-30","revNo":1}""")
                .andExpect(jsonPath("$.error").value("Recorded planting batches fall outside the new assignment dates."));
        send(put("/api/assignments/A002"), """
                {"startDate":"2025-02-15","endDate":"2025-06-30","remarks":"Corrected start","revNo":1}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startDate").value("2025-02-15"))
                .andExpect(jsonPath("$.revNo").value(2));
        send(put("/api/assignments/A002"), """
                {"startDate":"2025-02-10","endDate":"2025-06-30","revNo":1}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kind").value("stale"));
    }

    @Test
    void onlyUnusedAssignmentsCanBeDeleted() throws Exception {
        mvc.perform(delete("/api/assignments/A001"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Assignment 'A001' does not exist or already has planting records."));
        mvc.perform(delete("/api/assignments/a005")).andExpect(status().isNoContent());
        mvc.perform(get("/api/assignments/A005")).andExpect(status().isNotFound());
    }
}
