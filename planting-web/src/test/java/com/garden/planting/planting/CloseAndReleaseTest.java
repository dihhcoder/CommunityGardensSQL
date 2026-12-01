package com.garden.planting.planting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * A001 has PL01 (closed) and PL04 (ongoing, harvested 2025-07-01).
 * The failure cases run without a test transaction so the service's own rollback is what is checked.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CloseAndReleaseTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private ResultActions send(String assign, String json) throws Exception {
        return mvc.perform(post("/api/plantings/close-and-release/" + assign)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private Map<String, Object> state() {
        return Map.of(
                "pl04", jdbc.queryForMap("SELECT close_date, rev_no FROM PLANTS WHERE plant_code = 'PL04'"),
                "a001", jdbc.queryForMap("SELECT end_date, rev_no FROM ASSIGNMENTS WHERE assign_code = 'A001'"));
    }

    @Test
    @Transactional
    void closesBatchesAndReleasesTogether() throws Exception {
        send("A001", """
                {"endDate":"2025-08-31","remarks":"Moved away","revNo":1,
                 "closures":[{"plantCode":"pl04","closeDate":"2025-08-01","revNo":1}]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endDate").value("2025-08-31"))
                .andExpect(jsonPath("$.revNo").value(2));
        assertThat(jdbc.queryForObject("SELECT close_date FROM PLANTS WHERE plant_code = 'PL04'", String.class))
                .isEqualTo("2025-08-01");
    }

    @Test
    void failedReleaseLeavesTheClosuresUnsaved() throws Exception {
        var before = state();
        // The closure is valid on its own, but the release end precedes it.
        send("A001", """
                {"endDate":"2025-07-31","revNo":1,
                 "closures":[{"plantCode":"PL04","closeDate":"2025-08-01","revNo":1}]}""")
                .andExpect(status().isUnprocessableContent());
        assertThat(state()).isEqualTo(before);
    }

    @Test
    void failedClosureLeavesEverythingUnchanged() throws Exception {
        var before = state();
        // Closing before the last harvest (2025-07-01) is rejected.
        send("A001", """
                {"endDate":"2025-08-31","revNo":1,
                 "closures":[{"plantCode":"PL04","closeDate":"2025-06-15","revNo":1}]}""")
                .andExpect(status().isUnprocessableContent());
        // A stale batch revision is rejected too.
        send("A001", """
                {"endDate":"2025-08-31","revNo":1,
                 "closures":[{"plantCode":"PL04","closeDate":"2025-08-01","revNo":7}]}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.kind").value("stale"));
        assertThat(state()).isEqualTo(before);
    }

    @Test
    void batchesFromAnotherAssignmentAreRejected() throws Exception {
        var before = state();
        send("A001", """
                {"endDate":"2025-08-31","revNo":1,
                 "closures":[{"plantCode":"PL03","closeDate":"2025-08-01","revNo":1}]}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("Batch PL03 belongs to assignment A003, not A001."));
        assertThat(state()).isEqualTo(before);
    }
}
