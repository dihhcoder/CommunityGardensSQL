package com.garden.planting.plot;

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
class PlotApiTest {

    @Autowired
    MockMvc mvc;

    private ResultActions send(MockHttpServletRequestBuilder req, String json) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void searchFiltersByCodeLocationAndTypeOrderedByCode() throws Exception {
        mvc.perform(get("/api/plots"))
                .andExpect(jsonPath("$[*].plotCode", contains("P001", "P002", "P003", "P004")));
        mvc.perform(get("/api/plots").param("plot", "p003"))
                .andExpect(jsonPath("$[*].plotCode", contains("P003")));
        mvc.perform(get("/api/plots").param("location", "sector a - row 2"))
                .andExpect(jsonPath("$[*].plotCode", contains("P002")));
        mvc.perform(get("/api/plots").param("type", "Raised"))
                .andExpect(jsonPath("$[*].plotCode", contains("P003", "P004")));
        mvc.perform(get("/api/plots").param("type", "All").param("plot", " "))
                .andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/api/plots").param("plot", "P999"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void groundPlotShowsSoilDetailsWithoutRepairs() throws Exception {
        mvc.perform(get("/api/plots/P002"))
                .andExpect(jsonPath("$.plot.texture").value("Clayey"))
                .andExpect(jsonPath("$.plot.ph").doesNotExist())
                .andExpect(jsonPath("$.plot.material").doesNotExist())
                .andExpect(jsonPath("$.repairs").doesNotExist())
                .andExpect(jsonPath("$.assignments[*].assignCode", contains("A004")));
    }

    @Test
    void raisedBedShowsMaterialAssignmentsAndRepairsNewestFirst() throws Exception {
        mvc.perform(get("/api/plots/P003"))
                .andExpect(jsonPath("$.plot.material").value("Wood"))
                .andExpect(jsonPath("$.plot.height").value(30.0))
                .andExpect(jsonPath("$.plot.texture").doesNotExist())
                .andExpect(jsonPath("$.assignments[*].assignCode", contains("A003", "A002")))
                .andExpect(jsonPath("$.repairs[*].repairCode", contains("R002", "R001")))
                .andExpect(jsonPath("$.repairs[0].cost").doesNotExist());
        mvc.perform(get("/api/plots/P999")).andExpect(status().isNotFound());
    }

    @Test
    void createsGroundPlotWithNextCodeAndBlankPh() throws Exception {
        send(post("/api/plots"), """
                {"location":"Sector C","area":12.5,"typeCode":"GND","textureCode":"SDY","ph":null}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.plot.plotCode").value("P005"))
                .andExpect(jsonPath("$.plot.texture").value("Sandy"))
                .andExpect(jsonPath("$.plot.ph").doesNotExist())
                .andExpect(jsonPath("$.plot.revNo").value(1));
    }

    @Test
    void createsRaisedBedAndIgnoresSoilDetails() throws Exception {
        send(post("/api/plots"), """
                {"location":"Terrace C","area":4,"typeCode":"RSD","materialCode":"MET","height":40,
                 "textureCode":"SDY","ph":7}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.plot.material").value("Metal"))
                .andExpect(jsonPath("$.plot.texture").doesNotExist())
                .andExpect(jsonPath("$.repairs", hasSize(0)));
    }

    @Test
    void createRejectsMissingOrInvalidDetails() throws Exception {
        send(post("/api/plots"), """
                {"location":"X","area":0,"typeCode":"GND","textureCode":"SDY"}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("Usable area must be greater than zero."));
        send(post("/api/plots"), """
                {"location":"X","area":3,"typeCode":"XYZ"}""")
                .andExpect(jsonPath("$.error").value("Invalid Type Code!"));
        send(post("/api/plots"), """
                {"location":"X","area":3,"typeCode":"RSD","materialCode":"WOD","height":0}""")
                .andExpect(jsonPath("$.error").value("Raised bed height must be greater than zero."));
        send(post("/api/plots"), """
                {"location":"X","area":3,"typeCode":"RSD","height":20}""")
                .andExpect(jsonPath("$.error").value("Choose a bed material: Wood, Concrete or Metal."));
        send(post("/api/plots"), """
                {"location":"X","area":3,"typeCode":"GND","textureCode":"SDY","ph":14.5}""")
                .andExpect(jsonPath("$.error").value("Soil pH must be between 0 and 14, or blank if unassessed."));
        send(post("/api/plots"), """
                {"location":" ","area":3,"typeCode":"GND","textureCode":"SDY"}""")
                .andExpect(jsonPath("$.error").value("Plot location is required."));
    }

    @Test
    void updateKeepsCodeAndTypeAndRejectsStaleRevision() throws Exception {
        send(put("/api/plots/P002"), """
                {"location":"Sector A - Row 2B","area":21,"textureCode":"LMY","ph":6.8,"revNo":1}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plot.plotCode").value("P002"))
                .andExpect(jsonPath("$.plot.plotType").value("Ground"))
                .andExpect(jsonPath("$.plot.texture").value("Loamy"))
                .andExpect(jsonPath("$.plot.ph").value(6.8))
                .andExpect(jsonPath("$.plot.revNo").value(2));
        send(put("/api/plots/P002"), """
                {"location":"Old","area":21,"textureCode":"LMY","revNo":1}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kind").value("stale"));
    }

    @Test
    void areaCannotDropBelowActivePlantedArea() throws Exception {
        // P001 has PL04 (6.00 m²) still growing.
        send(put("/api/plots/P001"), """
                {"location":"Sector A - Row 1","area":5,"textureCode":"LMY","revNo":1}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value(
                        "New area (5 sq.m) is smaller than currently planted area (6.00 sq.m)."));
        send(put("/api/plots/P001"), """
                {"location":"Sector A - Row 1","area":6,"textureCode":"LMY","revNo":1}""")
                .andExpect(status().isOk());
    }

    @Test
    void deleteIsBlockedByAssignmentsOrRepairs() throws Exception {
        mvc.perform(delete("/api/plots/P004"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Delete blocked. Plot 'P004' has existing assignments or repairs."));
        send(post("/api/plots"), """
                {"location":"Spare","area":2,"typeCode":"RSD","materialCode":"CON","height":30}""")
                .andExpect(status().isCreated());
        mvc.perform(delete("/api/plots/p005")).andExpect(status().isNoContent());
        mvc.perform(get("/api/plots/P005")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/plots/P005")).andExpect(status().isNotFound());
    }
}
