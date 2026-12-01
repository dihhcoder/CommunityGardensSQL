package com.garden.planting.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garden.planting.common.ValidationException;
import com.garden.planting.report.PlotAllocationRepository.Row;
import com.garden.planting.report.PlotAllocationService.Report;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PlotAllocationReportTest {

    @Autowired
    PlotAllocationService report;

    @Autowired
    JdbcTemplate jdbc;

    private static LocalDate d(int y, int m, int day) {
        return LocalDate.of(y, m, day);
    }

    @Test
    void ordersByStartsThenPlotNumber() {
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), null, null, 0);
        assertThat(r.rows()).extracting(Row::plotCode).containsExactly("P003", "P001", "P002", "P004");

        // P003 was reassigned from H002 to H003 during the period.
        Row p003 = r.rows().get(0);
        assertThat(p003.totalStarts()).isEqualTo(2);
        assertThat(p003.distinctHouseholds()).isEqualTo(2);
        assertThat(p003.earliestStart()).isEqualTo(d(2025, 2, 1));
        assertThat(p003.latestStart()).isEqualTo(d(2025, 7, 1));
    }

    @Test
    void headerShowsTitleMemberAndFilters() {
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), null, null, null);
        assertThat(r.title()).isEqualTo("Plot Allocation Starts");
        assertThat(r.responsibleMember()).isEqualTo("Member 2");
        assertThat(r.filters()).containsEntry("Plot", "All").containsEntry("Plot type", "All");
        assertThat(r.minimumStarts()).isZero();
        assertThat(r.message()).isNull();
    }

    @Test
    void zeroMinimumKeepsPlotsWithoutStartsWithBlankDates() {
        Report r = report.run(d(2025, 3, 1), d(2025, 6, 30), null, null, 0);
        assertThat(r.rows()).hasSize(4);
        Row first = r.rows().get(0);
        assertThat(first.plotCode()).isEqualTo("P002");
        assertThat(first.totalStarts()).isEqualTo(1);
        Row empty = r.rows().get(1);
        assertThat(empty.totalStarts()).isZero();
        assertThat(empty.earliestStart()).isNull();
        assertThat(empty.latestStart()).isNull();
    }

    @Test
    void positiveMinimumRemovesPlotsWithoutStarts() {
        Report r = report.run(d(2025, 3, 1), d(2025, 6, 30), null, null, 1);
        assertThat(r.rows()).extracting(Row::plotCode).containsExactly("P002");
    }

    @Test
    void periodIsInclusive() {
        Report r = report.run(d(2025, 7, 1), d(2025, 7, 1), null, null, 1);
        assertThat(r.rows()).extracting(Row::plotCode).containsExactly("P003");
    }

    @Test
    void repeatedAllocationsForOneHouseholdCountAsSeveralStarts() {
        jdbc.update("INSERT INTO ASSIGNMENTS (assign_code, hh_code, plot_code, start_date) "
                + "VALUES ('A006', 'H002', 'P002', '2026-01-01')");
        Row p002 = report.run(d(2025, 1, 1), d(2026, 6, 30), "P002", null, 0).rows().get(0);
        assertThat(p002.totalStarts()).isEqualTo(2);
        assertThat(p002.distinctHouseholds()).isEqualTo(1);
    }

    @Test
    void plotAndTypeFilters() {
        assertThat(report.run(d(2025, 1, 1), d(2025, 12, 31), "p003", null, 0).rows())
                .extracting(Row::plotCode).containsExactly("P003");
        assertThat(report.run(d(2025, 1, 1), d(2025, 12, 31), null, "raised", 0).rows())
                .extracting(Row::plotCode).containsExactly("P003", "P004");
        assertThat(report.run(d(2025, 1, 1), d(2025, 12, 31), " ", "All", 0).rows()).hasSize(4);
    }

    @Test
    void noMatchesGivesMessage() {
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), "P999", null, 0);
        assertThat(r.rows()).isEmpty();
        assertThat(r.message()).isEqualTo("No plots matched the selected filters.");
    }

    @Test
    void invalidInputIsRejected() {
        assertThatThrownBy(() -> report.run(null, d(2025, 1, 1), null, null, 0))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> report.run(d(2025, 2, 1), d(2025, 1, 1), null, null, 0))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> report.run(d(2025, 1, 1), d(2025, 2, 1), null, null, -1))
                .isInstanceOf(ValidationException.class);
    }
}
