package com.garden.planting.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.garden.planting.common.ValidationException;
import com.garden.planting.report.HouseholdParticipationRepository.Row;
import com.garden.planting.report.HouseholdParticipationService.Report;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HouseholdParticipationReportTest {

    @Autowired
    HouseholdParticipationService report;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    MockMvc mvc;

    private static LocalDate d(int y, int m, int day) {
        return LocalDate.of(y, m, day);
    }

    @Test
    void countsBatchesAndDistinctPlotsOrderedByBatches() {
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), null, null, null, null);
        assertThat(r.rows()).extracting(Row::householdCode).containsExactly("H001", "H002", "H003");

        Row h001 = r.rows().get(0);
        assertThat(h001.batches()).isEqualTo(2);
        assertThat(h001.distinctPlots()).isEqualTo(1);
        assertThat(h001.contact()).isEqualTo("Juan Santos");

        Row h002 = r.rows().get(1);
        assertThat(h002.batches()).isEqualTo(2);
        assertThat(h002.distinctPlots()).isEqualTo(2);

        // A005 has no planting, so H003 still counts only its one batch and plot.
        Row h003 = r.rows().get(2);
        assertThat(h003.batches()).isEqualTo(1);
        assertThat(h003.distinctPlots()).isEqualTo(1);
    }

    @Test
    void headerShowsTitleMemberFiltersAndNote() {
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), "h002", " Cruz ", "z02", 1);
        assertThat(r.title()).isEqualTo("Household Planting Participation");
        assertThat(r.responsibleMember()).isEqualTo("Member 1");
        assertThat(r.filters())
                .containsEntry("Household number", "H002")
                .containsEntry("Household label", "Cruz")
                .containsEntry("Neighborhood", "Z02");
        assertThat(r.minimumBatches()).isEqualTo(1);
        assertThat(r.rows()).extracting(Row::householdCode).containsExactly("H002");
        assertThat(r.note()).startsWith("0 batches = no planting entries dated in this period");
    }

    @Test
    void zeroMinimumKeepsHouseholdsWithoutPlantingInPeriod() {
        Report r = report.run(d(2025, 8, 1), d(2025, 12, 31), null, null, null, 0);
        assertThat(r.rows()).hasSize(3).allSatisfy(row -> {
            assertThat(row.batches()).isZero();
            assertThat(row.distinctPlots()).isZero();
        });
    }

    @Test
    void positiveMinimumAppliesToBatchCount() {
        assertThat(report.run(d(2025, 1, 1), d(2025, 12, 31), null, null, null, 2).rows())
                .extracting(Row::householdCode).containsExactly("H001", "H002");
        assertThat(report.run(d(2025, 8, 1), d(2025, 12, 31), null, null, null, 1).rows()).isEmpty();
    }

    @Test
    void periodIsInclusiveOnBothEnds() {
        Report r = report.run(d(2025, 7, 15), d(2025, 7, 15), null, null, null, 1);
        assertThat(r.rows()).extracting(Row::householdCode).containsExactly("H003");
    }

    @Test
    void householdsRegisteredAfterThePeriodAreLeftOut() {
        Report r = report.run(d(2024, 11, 1), d(2024, 12, 3), null, null, null, 0);
        assertThat(r.rows()).extracting(Row::householdCode).containsExactly("H001");
    }

    @Test
    void labelFilterIsPartialAndTreatsWildcardsLiterally() {
        assertThat(report.run(d(2025, 1, 1), d(2025, 12, 31), null, "Home", null, 0).rows())
                .extracting(Row::householdCode).containsExactly("H003");
        assertThat(report.run(d(2025, 1, 1), d(2025, 12, 31), null, "%", null, 0).rows()).isEmpty();
        assertThat(HouseholdParticipationRepository.like("a_b%")).isEqualTo("%a\\_b\\%%");
    }

    @Test
    void zoneFilter() {
        assertThat(report.run(d(2025, 1, 1), d(2025, 12, 31), null, null, "Z01", 0).rows())
                .extracting(Row::householdCode).containsExactly("H001", "H003");
    }

    @Test
    void noMatchesGivesMessageWithoutNote() {
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), "H999", null, null, 0);
        assertThat(r.rows()).isEmpty();
        assertThat(r.message()).isEqualTo("No households match the selected criteria.");
        assertThat(r.note()).isNull();
    }

    @Test
    void plantingsOutsideThePeriodAreNotCounted() {
        jdbc.update("INSERT INTO PLANTS (plant_code, assign_code, crop_code, plant_date, met_code, plant_area) "
                + "VALUES ('PL09', 'A005', 'C002', '2026-01-05', 'DIR', 2)");
        Row h003 = report.run(d(2025, 1, 1), d(2025, 12, 31), "H003", null, null, 0).rows().get(0);
        assertThat(h003.batches()).isEqualTo(1);
    }

    @Test
    void invalidInputIsRejected() {
        assertThatThrownBy(() -> report.run(null, null, null, null, null, 0))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.details())
                        .containsExactly("Start date is required.", "End date is required."));
        assertThatThrownBy(() -> report.run(d(2025, 2, 1), d(2025, 1, 1), null, null, null, 0))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.details())
                        .containsExactly("End date must be on or after the start date."));
        assertThatThrownBy(() -> report.run(d(2025, 1, 1), d(2025, 2, 1), null, null, null, -1))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void endpointReturnsReportAndValidationErrors() throws Exception {
        mvc.perform(get("/api/reports/household-participation")
                        .param("from", "2025-01-01").param("to", "2025-12-31").param("zone", "Z02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Household Planting Participation"))
                .andExpect(jsonPath("$.rows[0].householdCode").value("H002"));
        mvc.perform(get("/api/reports/household-participation").param("from", "2025-01-01"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.kind").value("validation"));
        mvc.perform(get("/api/reports/plot-allocation-starts")
                        .param("from", "2025-01-01").param("to", "2025-12-31").param("plot", "P003"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].totalStarts").value(2));
    }
}
