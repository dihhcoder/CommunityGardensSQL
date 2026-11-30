package com.garden.planting.planting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garden.planting.common.ValidationException;
import com.garden.planting.planting.PlantingRequests.CreatePlanting;
import com.garden.planting.planting.PlantingViews.PlantingDetail;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PlantingCreateTest {

    @Autowired
    PlantingService service;

    @Autowired
    Clock clock;

    private static CreatePlanting req(String code, String assign, LocalDate date, String area) {
        return new CreatePlanting(code, assign, "C001", date, "DIR", area == null ? null : new BigDecimal(area));
    }

    private static LocalDate d(int y, int m, int day) {
        return LocalDate.of(y, m, day);
    }

    private ValidationException rejected(CreatePlanting r) {
        return (ValidationException) org.assertj.core.api.Assertions.catchThrowable(() -> service.create(r));
    }

    @Test
    void createsBatchWithBlankClosureAndRevisionOne() {
        PlantingDetail d = service.create(new CreatePlanting(" pl10 ", "a004", "c002",
                d(2025, 8, 1), "trn", new BigDecimal("3.50")));
        assertThat(d.planting().plantCode()).isEqualTo("PL10");
        assertThat(d.planting().closeDate()).isNull();
        assertThat(d.planting().revNo()).isEqualTo(1);
        assertThat(d.planting().householdCode()).isEqualTo("H002");
        assertThat(d.planting().methodLabel()).isEqualTo("Transplant");
        assertThat(d.harvests()).isEmpty();
    }

    @Test
    void sameCropCodeCanBeUsedByManyBatches() {
        service.create(req("PL10", "A004", d(2025, 8, 1), "1"));
        service.create(req("PL11", "A004", d(2025, 8, 2), "1"));
        assertThat(service.detail("PL11").planting().cropCode()).isEqualTo("C001");
    }

    @Test
    void collectsEveryFieldProblemAtOnce() {
        ValidationException e = rejected(new CreatePlanting("", "", "", null, "", null));
        assertThat(e.details()).hasSize(6);
    }

    @Test
    void rejectsMalformedReference() {
        assertThat(rejected(req("PL-10", "A004", d(2025, 8, 1), "1")).details())
                .anyMatch(s -> s.contains("1 to 5 letters or digits"));
        assertThat(rejected(req("PLANT1", "A004", d(2025, 8, 1), "1")).details())
                .anyMatch(s -> s.contains("1 to 5 letters or digits"));
    }

    @Test
    void rejectsDuplicateReference() {
        assertThatThrownBy(() -> service.create(req("pl01", "A004", d(2025, 8, 1), "1")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("already used");
    }

    @Test
    void rejectsUnknownCropAndMethod() {
        ValidationException e = rejected(new CreatePlanting("PL10", "A004", "C999", d(2025, 8, 1),
                "XYZ", BigDecimal.ONE));
        assertThat(e.details()).anyMatch(s -> s.contains("crop register"))
                .anyMatch(s -> s.contains("permitted establishment method"));
    }

    @Test
    void rejectsUnknownAssignment() {
        assertThatThrownBy(() -> service.create(req("PL10", "A999", d(2025, 8, 1), "1")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("A999 does not exist");
    }

    @Test
    void rejectsFutureDateButAcceptsToday() {
        LocalDate today = LocalDate.now(clock);
        assertThat(rejected(req("PL10", "A001", today.plusDays(1), "0.5")).details())
                .anyMatch(s -> s.contains("future"));
        assertThat(service.create(req("PL10", "A001", today, "0.5")).planting().plantDate()).isEqualTo(today);
    }

    @Test
    void rejectsNonPositiveOrOverPreciseArea() {
        assertThat(rejected(req("PL10", "A004", d(2025, 8, 1), "0")).details())
                .anyMatch(s -> s.contains("greater than zero"));
        assertThat(rejected(req("PL10", "A004", d(2025, 8, 1), "-2")).details())
                .anyMatch(s -> s.contains("greater than zero"));
        assertThat(rejected(req("PL10", "A004", d(2025, 8, 1), "1.005")).details())
                .anyMatch(s -> s.contains("two decimal places"));
        assertThat(rejected(req("PL10", "A004", d(2025, 8, 1), "1000")).details())
                .anyMatch(s -> s.contains("999.99"));
    }

    @Test
    void plantDateMustFallInsideAssignmentInclusive() {
        // A004 runs 2025-03-01 to 2025-12-31.
        assertThatThrownBy(() -> service.create(req("PL10", "A004", d(2025, 2, 28), "1")))
                .hasMessageContaining("outside assignment A004");
        assertThatThrownBy(() -> service.create(req("PL10", "A004", d(2026, 1, 1), "1")))
                .hasMessageContaining("outside assignment A004");
        service.create(req("PL10", "A004", d(2025, 3, 1), "1"));
        service.create(req("PL11", "A004", d(2025, 12, 31), "1"));
    }

    @Test
    void earlierOccupantCannotPlantAfterTheirAssignmentEnded() {
        // P003 moved from A002 (Cruz, ended 2025-06-30) to A003 (Reyes).
        assertThatThrownBy(() -> service.create(req("PL10", "A002", d(2025, 7, 1), "1")))
                .hasMessageContaining("outside assignment A002");
    }

    @Test
    void batchCannotBeLargerThanThePlot() {
        // P003 is 6.00 sq. m.
        assertThatThrownBy(() -> service.create(req("PL10", "A003", d(2025, 8, 1), "6.01")))
                .hasMessageContaining("exceeds plot P003");
    }

    @Test
    void concurrentBatchesMustFitTheUsableArea() {
        // P001 is 15.25. PL01 uses 10.50 from 02-01 to 04-10, PL04 uses 6.00 from 05-01 onward.
        assertThatThrownBy(() -> service.create(req("PL10", "A001", d(2025, 3, 1), "4.76")))
                .hasMessageContaining("only 4.75 sq. m free");
        service.create(req("PL10", "A001", d(2025, 3, 1), "4.75"));
    }

    @Test
    void closureDayIsStillOccupied() {
        assertThatThrownBy(() -> service.create(req("PL10", "A001", d(2025, 4, 10), "5")))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void spaceIsReusableAfterClosure() {
        // After PL01 closes, only PL04's 6.00 overlaps, so 9.25 fits exactly.
        assertThatThrownBy(() -> service.create(req("PL10", "A001", d(2025, 4, 11), "9.26")))
                .isInstanceOf(ValidationException.class);
        service.create(req("PL10", "A001", d(2025, 4, 11), "9.25"));
    }

    @Test
    void unclosedBatchUnderEndedAssignmentDoesNotBlockNextOccupant() {
        // Late entry under A002 (ended 2025-06-30) with no closure yet. It occupies P003
        // only up to the assignment end, so A003 can still use the space from 07-01.
        service.create(req("PL10", "A002", d(2025, 6, 10), "1"));
        service.create(req("PL11", "A003", d(2025, 8, 1), "2"));
        assertThat(service.detail("PL11").planting().plotCode()).isEqualTo("P003");
    }
}
