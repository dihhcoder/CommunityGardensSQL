package com.garden.planting.household;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HouseholdApiTest {

    @Autowired
    MockMvc mvc;

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
                               String json) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String newHousehold(String code, String date, String label, String contact, String mobile,
                                       String zone, String zoneLabel, boolean similar, boolean newZone) {
        return """
                {"code":"%s","registered":%s,"label":"%s","contact":"%s","mobile":%s,
                 "address":"9 Bonifacio St","zoneCode":"%s","zoneLabel":"%s",
                 "confirmSimilar":%s,"confirmNewZone":%s}
                """.formatted(code, date == null ? "null" : "\"" + date + "\"", label, contact,
                mobile == null ? "null" : "\"" + mobile + "\"", zone, zoneLabel, similar, newZone);
    }

    @Test
    void searchOrdersByLabelThenNumberAndFiltersByField() throws Exception {
        mvc.perform(get("/api/households"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code").value(org.hamcrest.Matchers.contains("H002", "H003", "H001")));
        mvc.perform(get("/api/households").param("field", "CONTACT").param("q", "Maria"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].code").value("H002"));
        mvc.perform(get("/api/households").param("field", "ANY").param("q", "Luna"))
                .andExpect(jsonPath("$[0].code").value("H003"));
        mvc.perform(get("/api/households").param("field", "MOBILE").param("q", "917"))
                .andExpect(jsonPath("$[0].code").value("H001"));
        mvc.perform(get("/api/households").param("field", "LABEL").param("q", "%"))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/households/search-fields"))
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[5].label").value("Any of the above"));
    }

    @Test
    void detailLoadsSavedValuesAndAssignmentHistory() throws Exception {
        mvc.perform(get("/api/households/h002"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.household.zoneName").value("East Valley"))
                .andExpect(jsonPath("$.household.mobile").doesNotExist())
                .andExpect(jsonPath("$.assignments[*].assignCode")
                        .value(org.hamcrest.Matchers.contains("A002", "A004")));
        mvc.perform(get("/api/households/H999")).andExpect(status().isNotFound());
    }

    @Test
    void createsHouseholdInExistingNeighborhood() throws Exception {
        send(post("/api/households"), newHousehold("h004", "2025-01-15", "Lim Residence", "Ana Lim", null,
                "z01", "North Quadrant", false, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.household.code").value("H004"))
                .andExpect(jsonPath("$.household.revNo").value(1))
                .andExpect(jsonPath("$.assignments", hasSize(0)));
    }

    @Test
    void similarNamesNeedReviewThenSave() throws Exception {
        String body = newHousehold("H004", "2025-01-15", "Santos Familia", "Juan Santo", null,
                "Z01", "North Quadrant", false, false);
        send(post("/api/households"), body)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kind").value("review"))
                .andExpect(jsonPath("$.confirm").value("confirmSimilar"))
                .andExpect(jsonPath("$.details[0]", containsString("H001")));
        send(post("/api/households"), body.replace("\"confirmSimilar\":false", "\"confirmSimilar\":true"))
                .andExpect(status().isCreated());
    }

    @Test
    void newNeighborhoodNeedsConfirmation() throws Exception {
        String body = newHousehold("H004", "2025-01-15", "Lim Residence", "Ana Lim", null,
                "Z03", "South Ridge", false, false);
        send(post("/api/households"), body)
                .andExpect(jsonPath("$.confirm").value("confirmNewZone"));
        send(post("/api/households"), body.replace("\"confirmNewZone\":false", "\"confirmNewZone\":true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.household.zoneName").value("South Ridge"));
    }

    @Test
    void neighborhoodCodeMustKeepItsLabelAndLabelsStayUnique() throws Exception {
        send(post("/api/households"), newHousehold("H004", "2025-01-15", "Lim Residence", "Ana Lim", null,
                "Z01", "North Quad", false, false))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error", containsString("already in use with the label 'North Quadrant'")));
        send(post("/api/households"), newHousehold("H004", "2025-01-15", "Lim Residence", "Ana Lim", null,
                "Z09", "East Valley", false, true))
                .andExpect(jsonPath("$.error").value("The label 'East Valley' already belongs to code Z02."));
    }

    @Test
    void duplicateNumberIsRejected() throws Exception {
        send(post("/api/households"), newHousehold("H001", "2025-01-15", "Lim Residence", "Ana Lim", null,
                "Z01", "North Quadrant", true, false))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("Household number H001 already exists."));
    }

    @Test
    void fieldProblemsAreListedTogether() throws Exception {
        send(post("/api/households"), newHousehold("H-4", "2999-01-01", "", "Ana Lim", "abc",
                "Z01", "North Quadrant", true, false))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.details", hasItem("Household number must be 1-5 letters/digits.")))
                .andExpect(jsonPath("$.details", hasItem("Registration date cannot be in the future.")))
                .andExpect(jsonPath("$.details", hasItem("Household label: this value is required; blank is not accepted.")))
                .andExpect(jsonPath("$.details",
                        hasItem("Mobile may contain digits, spaces, '-' and an optional leading '+'.")));
        send(post("/api/households"), newHousehold("H004", null, "Lim", "Ana Lim", null,
                "Z01", "North Quadrant", true, false))
                .andExpect(jsonPath("$.details",
                        hasItem("Registration date: this value is required; blank is not accepted.")));
    }

    @Test
    void contactEditKeepsNumberAndRejectsStaleRevision() throws Exception {
        send(put("/api/households/H001"), """
                {"contact":"Rosa Santos","mobile":"","address":"124 Rizal Ave","revNo":1}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.household.code").value("H001"))
                .andExpect(jsonPath("$.household.contact").value("Rosa Santos"))
                .andExpect(jsonPath("$.household.mobile").doesNotExist())
                .andExpect(jsonPath("$.household.revNo").value(2));
        send(put("/api/households/H001"), """
                {"contact":"Juan Santos","mobile":null,"address":"124 Rizal Ave","revNo":1}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kind").value("stale"));
        send(put("/api/households/H001"), """
                {"contact":" ","mobile":"12","address":"124 Rizal Ave","revNo":2}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.details", hasItem("Invalid mobile format.")));
    }

    @Test
    void deleteIsBlockedByAssignmentsAndChecksRevision() throws Exception {
        mvc.perform(delete("/api/households/H001").param("revNo", "1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kind").value("blocked"));
        send(post("/api/households"), newHousehold("H004", "2025-01-15", "Lim Residence", "Ana Lim", null,
                "Z01", "North Quadrant", true, false)).andExpect(status().isCreated());
        mvc.perform(delete("/api/households/H004").param("revNo", "2"))
                .andExpect(jsonPath("$.kind").value("stale"));
        mvc.perform(delete("/api/households/H004")).andExpect(status().isUnprocessableContent());
        mvc.perform(delete("/api/households/H004").param("revNo", "1")).andExpect(status().isNoContent());
        mvc.perform(get("/api/households/H004")).andExpect(status().isNotFound());
    }

    @Test
    void neighborhoodLabelCorrectionUpdatesEveryHouseholdAfterConfirmation() throws Exception {
        mvc.perform(get("/api/zones"))
                .andExpect(jsonPath("$[0].code").value("Z01"))
                .andExpect(jsonPath("$[0].households").value(2));
        send(put("/api/zones/Z01"), """
                {"name":"North Purok","revNo":1,"confirmAll":false}""")
                .andExpect(jsonPath("$.kind").value("review"))
                .andExpect(jsonPath("$.error").value("This changes the label for ALL 2 household(s) in Z01. Proceed?"));
        send(put("/api/zones/Z01"), """
                {"name":"East Valley","revNo":1,"confirmAll":true}""")
                .andExpect(jsonPath("$.error").value("Label already used by neighborhood Z02."));
        send(put("/api/zones/Z01"), """
                {"name":"North Purok","revNo":1,"confirmAll":true}""")
                .andExpect(status().isOk());
        mvc.perform(get("/api/households/H003"))
                .andExpect(jsonPath("$.household.zoneName").value("North Purok"));
        send(put("/api/zones/Z01"), """
                {"name":"North Again","revNo":1,"confirmAll":true}""")
                .andExpect(jsonPath("$.kind").value("stale"));
    }
}
