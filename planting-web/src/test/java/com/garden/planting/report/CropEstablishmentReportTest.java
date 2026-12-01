package com.garden.planting.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garden.planting.common.ValidationException;
import com.garden.planting.planting.PlantingRequests.CreatePlanting;
import com.garden.planting.planting.PlantingService;
import com.garden.planting.report.CropEstablishmentRepository.Row;
import com.garden.planting.report.CropEstablishmentService.Report;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CropEstablishmentReportTest {

    @Autowired
    CropEstablishmentService report;

    @Autowired
    PlantingService plantings;

    private static LocalDate d(int y, int m, int day) {
        return LocalDate.of(y, m, day);
    }

    private Report year2025() {
        return report.run(d(2025, 1, 1), d(2025, 12, 31), null, null, null, null);
    }

    @Test
    void groupsByCropCodeAndMethodOrderedByTotalArea() {
        Report r = year2025();
        assertThat(r.rows()).extracting(Row::cropCode).containsExactly("C002", "C001", "C004", "C003");

        Row tomato = r.rows().get(1);
        assertThat(tomato.methodLabel()).isEqualTo("Transplant");
        assertThat(tomato.batchCount()).isEqualTo(2);
        assertThat(tomato.distinctPlots()).isEqualTo(2);
        assertThat(tomato.totalArea()).isEqualByComparingTo("10.00");
        assertThat(tomato.averageArea()).isEqualByComparingTo("5.00");
    }

    @Test
    void headerShowsTitleMemberRangeFiltersAndThreshold() {
        Report r = year2025();
        assertThat(r.title()).isEqualTo("Crop Establishment Summary");
        assertThat(r.responsibleMember()).isEqualTo("Member 3");
        assertThat(r.from()).isEqualTo(d(2025, 1, 1));
        assertThat(r.filters()).containsEntry("Crop code", "All").containsEntry("Method", "All")
                .containsEntry("Plot type", "All");
        assertThat(r.minimumArea()).isEqualByComparingTo("0");
        assertThat(r.message()).isNull();
    }

    @Test
    void periodIsInclusiveOnBothEnds() {
        Report r = report.run(d(2025, 2, 1), d(2025, 2, 20), null, null, null, null);
        assertThat(r.rows()).extracting(Row::cropCode).containsExactly("C002", "C003");
    }

    @Test
    void sameCropWithDifferentMethodsIsSeparateRows() {
        plantings.create(new CreatePlanting("PL10", "A004", "C001", d(2025, 8, 1), "DIR", new BigDecimal("1")));
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), "c001", null, null, null);
        assertThat(r.rows()).extracting(Row::methodCode).containsExactly("TRN", "DIR");
    }

    @Test
    void replantingTheSameSpaceCountsItsAreaAgain() {
        // PL03 already uses 4 of P003's 6; a second Tomato batch on the same plot adds to the total.
        plantings.create(new CreatePlanting("PL10", "A003", "C001", d(2025, 7, 20), "TRN", new BigDecimal("2")));
        Row tomato = report.run(d(2025, 1, 1), d(2025, 12, 31), "C001", "TRN", null, null).rows().get(0);
        assertThat(tomato.batchCount()).isEqualTo(3);
        assertThat(tomato.distinctPlots()).isEqualTo(2);
        assertThat(tomato.totalArea()).isEqualByComparingTo("12.00");
    }

    @Test
    void plotTypeFilterAcceptsLabelOrCode() {
        Report byLabel = report.run(d(2025, 1, 1), d(2025, 12, 31), null, null, "Raised", null);
        assertThat(byLabel.rows()).extracting(Row::cropCode).containsExactly("C003", "C001");
        Report byCode = report.run(d(2025, 1, 1), d(2025, 12, 31), null, null, "rsd", null);
        assertThat(byCode.rows()).hasSize(2);
        assertThat(byLabel.filters()).containsEntry("Plot type", "Raised");
        assertThat(byCode.filters()).containsEntry("Plot type", "Raised");
    }

    @Test
    void allOrBlankFiltersDoNotRestrict() {
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), " ", "All", "all", null);
        assertThat(r.rows()).hasSize(4);
    }

    @Test
    void methodFilter() {
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), null, "dir", null, null);
        assertThat(r.rows()).extracting(Row::cropCode).containsExactly("C002", "C004", "C003");
        assertThat(r.filters()).containsEntry("Method", "Direct");
    }

    @Test
    void minimumAreaAppliesToTheWholeGroupInclusively() {
        // Tomato/Transplant has two batches of 4 and 6; the group total of 10 qualifies.
        Report r = report.run(d(2025, 1, 1), d(2025, 12, 31), null, null, null, new BigDecimal("8"));
        assertThat(r.rows()).extracting(Row::cropCode).containsExactly("C002", "C001", "C004");
        assertThat(r.minimumArea()).isEqualByComparingTo("8");
    }

    @Test
    void emptyResultExplainsItself() {
        Report r = report.run(d(2024, 1, 1), d(2024, 12, 31), null, null, null, null);
        assertThat(r.rows()).isEmpty();
        assertThat(r.message()).contains("No planting batches").contains("not that nothing was growing");
    }

    @Test
    void invalidInputIsRejected() {
        assertThatThrownBy(() -> report.run(null, null, null, null, null, null))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> report.run(d(2025, 2, 1), d(2025, 1, 1), null, null, null, null))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> report.run(d(2025, 1, 1), d(2025, 2, 1), null, null, null, new BigDecimal("-1")))
                .isInstanceOf(ValidationException.class);
    }
}
