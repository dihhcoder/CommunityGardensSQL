package com.garden.planting.repair;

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
class RepairApiTest {

    @Autowired
    MockMvc mvc;

    private ResultActions send(MockHttpServletRequestBuilder req, String json) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void searchListsNewestFirstWithUnknownCostBlank() throws Exception {
        mvc.perform(get("/api/repairs"))
                .andExpect(jsonPath("$[*].repairCode", contains("R002", "R001")))
                .andExpect(jsonPath("$[0].cost").doesNotExist())
                .andExpect(jsonPath("$[1].cost").value(850.0));
        mvc.perform(get("/api/repairs").param("from", "2025-01-01").param("to", "2025-03-02"))
                .andExpect(jsonPath("$[*].repairCode", contains("R001")));
        mvc.perform(get("/api/repairs").param("plot", "p004"))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/repairs").param("from", "2025-05-01").param("to", "2025-01-01"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void createsRepairOnRaisedBedWithZeroOrUnknownExpense() throws Exception {
        send(post("/api/repairs"), """
                {"plotCode":"p004","repairDate":"2025-09-01","workDesc":"Resealed joints","cost":0}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.repairCode").value("R003"))
                .andExpect(jsonPath("$.plotCode").value("P004"))
                .andExpect(jsonPath("$.cost").value(0.0));
        send(post("/api/repairs"), """
                {"plotCode":"P004","repairDate":"2025-09-02","workDesc":"Checked frame","cost":null}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cost").doesNotExist());
    }

    @Test
    void groundPlotsAndInvalidEntriesAreRejected() throws Exception {
        send(post("/api/repairs"), """
                {"plotCode":"P001","repairDate":"2025-09-01","workDesc":"Fence"}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("Plot 'P001' is not a registered raised bed."));
        send(post("/api/repairs"), """
                {"plotCode":"P003","repairDate":"2999-01-01","workDesc":"Fix"}""")
                .andExpect(jsonPath("$.error").value("Repair date cannot be in the future."));
        send(post("/api/repairs"), """
                {"plotCode":"P003","repairDate":"2025-01-01","workDesc":"  "}""")
                .andExpect(jsonPath("$.error").value("Completed work description cannot be blank."));
        send(post("/api/repairs"), """
                {"plotCode":"P003","repairDate":"2025-01-01","workDesc":"Fix","cost":-1}""")
                .andExpect(jsonPath("$.error").value("Repair expense cannot be negative."));
        send(post("/api/repairs"), """
                {"plotCode":"P003","workDesc":"Fix"}""")
                .andExpect(jsonPath("$.error").value("Repair date is required."));
    }

    @Test
    void correctionChecksRevision() throws Exception {
        send(put("/api/repairs/R002"), """
                {"repairDate":"2025-08-11","workDesc":"Tightened corner brackets","cost":120.5,"revNo":1}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cost").value(120.5))
                .andExpect(jsonPath("$.revNo").value(2));
        send(put("/api/repairs/R002"), """
                {"repairDate":"2025-08-11","workDesc":"Again","revNo":1}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Update rejected. Repair not found or stale revision number."));
    }

    @Test
    void removesAnErroneousEntry() throws Exception {
        mvc.perform(delete("/api/repairs/r001")).andExpect(status().isNoContent());
        mvc.perform(get("/api/repairs/R001")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/repairs/R001")).andExpect(status().isNotFound());
    }
}
