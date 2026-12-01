package com.garden.planting.planting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garden.planting.common.BlockedException;
import com.garden.planting.common.NotFoundException;
import com.garden.planting.common.StaleRevisionException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.planting.PlantingRequests.ClosePlanting;
import com.garden.planting.planting.PlantingRequests.CreatePlanting;
import com.garden.planting.planting.PlantingRequests.UpdatePlanting;
import com.garden.planting.planting.PlantingViews.PlantingRow;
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
class PlantingUpdateTest {

    @Autowired
    PlantingService service;

    @Autowired
    Clock clock;

    private static LocalDate d(int m, int day) {
        return LocalDate.of(2025, m, day);
    }

    private static UpdatePlanting upd(String crop, LocalDate date, String method, String area, Integer rev) {
        return new UpdatePlanting(crop, date, method, new BigDecimal(area), rev);
    }

    @Test
    void correctsFieldsAndBumpsRevision() {
        PlantingRow r = service.update("pl03", upd("C004", d(7, 20), "DIR", "3.5", 1)).planting();
        assertThat(r.cropCode()).isEqualTo("C004");
        assertThat(r.plantDate()).isEqualTo(d(7, 20));
        assertThat(r.methodCode()).isEqualTo("DIR");
        assertThat(r.plantArea()).isEqualByComparingTo("3.5");
        assertThat(r.revNo()).isEqualTo(2);
        assertThat(r.assignCode()).isEqualTo("A003");
    }

    @Test
    void staleRevisionIsRejectedAndNewerValuesKept() {
        service.update("PL03", upd("C001", d(7, 15), "TRN", "3", 1));
        assertThatThrownBy(() -> service.update("PL03", upd("C002", d(7, 15), "TRN", "2", 1)))
                .isInstanceOf(StaleRevisionException.class)
                .hasMessageContaining("Reload");
        PlantingRow r = service.detail("PL03").planting();
        assertThat(r.plantArea()).isEqualByComparingTo("3");
        assertThat(r.cropCode()).isEqualTo("C001");
    }

    @Test
    void missingRevisionIsRejected() {
        assertThatThrownBy(() -> service.update("PL03", upd("C001", d(7, 15), "TRN", "3", null)))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void unknownBatchIsNotFound() {
        assertThatThrownBy(() -> service.update("PL99", upd("C001", d(7, 15), "TRN", "3", 1)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void cropCannotBeReplacedOnceHarvested() {
        assertThatThrownBy(() -> service.update("PL04", upd("C004", d(5, 1), "TRN", "6", 1)))
                .isInstanceOf(BlockedException.class)
                .hasMessageContaining("1 harvest entry");
        // Other corrections on the same harvested batch are still fine.
        assertThat(service.update("PL04", upd("C001", d(5, 1), "DIR", "5", 1)).planting().methodCode())
                .isEqualTo("DIR");
    }

    @Test
    void plantingDateCannotMovePastFirstHarvest() {
        // PL04's only harvest is on 2025-07-01.
        assertThatThrownBy(() -> service.update("PL04", upd("C001", d(7, 2), "TRN", "6", 1)))
                .hasMessageContaining("first saved harvest on 2025-07-01");
        service.update("PL04", upd("C001", d(7, 1), "TRN", "6", 1));
    }

    @Test
    void plantingDateCannotMovePastClosure() {
        service.close("PL03", new ClosePlanting(d(8, 1), 1));
        assertThatThrownBy(() -> service.update("PL03", upd("C001", d(8, 2), "TRN", "4", 2)))
                .hasMessageContaining("closure date 2025-08-01");
    }

    @Test
    void plantingDateMustStayInsideAssignment() {
        // A003 starts 2025-07-01.
        assertThatThrownBy(() -> service.update("PL03", upd("C001", d(6, 30), "TRN", "4", 1)))
                .hasMessageContaining("outside assignment A003");
    }

    @Test
    void plantingDateCannotBeInTheFuture() {
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        assertThatThrownBy(() -> service.update("PL03", upd("C001", tomorrow, "TRN", "4", 1)))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void areaChangeIgnoresItsOwnOldAreaButCountsOthers() {
        // P003 is 6.00 and PL03 is alone from 07-15, so it can use the whole plot.
        service.update("PL03", upd("C001", d(7, 15), "TRN", "6", 1));

        // P002 is 20.00: PL05 uses 8 from 03-10, a new batch takes the other 12.
        service.create(new CreatePlanting("PL10", "A004", "C002", d(4, 1), "DIR", new BigDecimal("12")));
        assertThatThrownBy(() -> service.update("PL05", upd("C004", d(3, 10), "DIR", "8.01", 1)))
                .hasMessageContaining("only 8.00 sq. m free");
    }
}
