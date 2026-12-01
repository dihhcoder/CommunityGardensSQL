package com.garden.planting.planting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garden.planting.common.StaleRevisionException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.planting.PlantingRequests.ClosePlanting;
import com.garden.planting.planting.PlantingViews.PlantingRow;
import com.garden.planting.planting.PlantingViews.SearchCriteria;
import com.garden.planting.planting.PlantingViews.Status;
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
class PlantingCloseTest {

    @Autowired
    PlantingService service;

    @Autowired
    Clock clock;

    private static LocalDate d(int y, int m, int day) {
        return LocalDate.of(y, m, day);
    }

    @Test
    void closingRecordsTheDateAndKeepsTheBatch() {
        PlantingRow r = service.close("PL03", new ClosePlanting(d(2025, 8, 1), 1)).planting();
        assertThat(r.closeDate()).isEqualTo(d(2025, 8, 1));
        assertThat(r.revNo()).isEqualTo(2);

        SearchCriteria closed = new SearchCriteria("PL03", null, null, null, null, null, null, Status.CLOSED);
        assertThat(service.search(closed)).hasSize(1);
    }

    @Test
    void closureOnThePlantingDayIsAllowed() {
        assertThat(service.close("PL03", new ClosePlanting(d(2025, 7, 15), 1)).planting().closeDate())
                .isEqualTo(d(2025, 7, 15));
    }

    @Test
    void closureCannotPrecedePlanting() {
        assertThatThrownBy(() -> service.close("PL03", new ClosePlanting(d(2025, 7, 14), 1)))
                .hasMessageContaining("precede the planting date");
    }

    @Test
    void closureCannotPrecedeTheLastHarvest() {
        // PL04 was harvested on 2025-07-01.
        assertThatThrownBy(() -> service.close("PL04", new ClosePlanting(d(2025, 6, 30), 1)))
                .hasMessageContaining("last saved harvest on 2025-07-01");
        service.close("PL04", new ClosePlanting(d(2025, 7, 1), 1));
    }

    @Test
    void closureCannotBeInTheFuture() {
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        assertThatThrownBy(() -> service.close("PL03", new ClosePlanting(tomorrow, 1)))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void closureIsRequired() {
        assertThatThrownBy(() -> service.close("PL03", new ClosePlanting(null, 1)))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void closureCannotPassTheAssignmentEnd() {
        // A004 ends 2025-12-31.
        assertThatThrownBy(() -> service.close("PL05", new ClosePlanting(d(2026, 1, 1), 1)))
                .hasMessageContaining("A004 ended on 2025-12-31");
        service.close("PL05", new ClosePlanting(d(2025, 12, 31), 1));
    }

    @Test
    void staleCloseIsRejected() {
        service.close("PL03", new ClosePlanting(d(2025, 8, 1), 1));
        assertThatThrownBy(() -> service.close("PL03", new ClosePlanting(d(2025, 8, 2), 1)))
                .isInstanceOf(StaleRevisionException.class);
    }

    @Test
    void laterCorrectedClosureMustStillFitThePlot() {
        // P001 is 15.25: PL01 (10.50) closed 04-10, PL04 (6.00) starts 05-01.
        assertThatThrownBy(() -> service.close("PL01", new ClosePlanting(d(2025, 5, 1), 1)))
                .hasMessageContaining("free");
        service.close("PL01", new ClosePlanting(d(2025, 4, 30), 1));
    }
}
