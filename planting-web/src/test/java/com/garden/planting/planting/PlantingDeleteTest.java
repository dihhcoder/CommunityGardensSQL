package com.garden.planting.planting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garden.planting.common.BlockedException;
import com.garden.planting.common.NotFoundException;
import com.garden.planting.common.StaleRevisionException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.planting.PlantingRequests.ClosePlanting;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PlantingDeleteTest {

    @Autowired
    PlantingService service;

    @Test
    void erroneousBatchWithoutHarvestsCanBeDeleted() {
        service.delete("pl03", 1);
        assertThatThrownBy(() -> service.detail("PL03")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void batchWithHarvestsIsKept() {
        assertThatThrownBy(() -> service.delete("PL01", 1))
                .isInstanceOf(BlockedException.class)
                .hasMessageContaining("2 harvest entries");
        assertThat(service.detail("PL01").harvests()).hasSize(2);
    }

    @Test
    void closedBatchWithHarvestsIsStillKept() {
        assertThatThrownBy(() -> service.delete("PL02", 1)).isInstanceOf(BlockedException.class);
    }

    @Test
    void staleDeleteIsRejected() {
        service.close("PL03", new ClosePlanting(LocalDate.of(2025, 8, 1), 1));
        assertThatThrownBy(() -> service.delete("PL03", 1)).isInstanceOf(StaleRevisionException.class);
        assertThat(service.detail("PL03").planting().closeDate()).isNotNull();
    }

    @Test
    void revisionIsRequired() {
        assertThatThrownBy(() -> service.delete("PL03", null)).isInstanceOf(ValidationException.class);
    }

    @Test
    void unknownBatchIsNotFound() {
        assertThatThrownBy(() -> service.delete("PL99", 1)).isInstanceOf(NotFoundException.class);
    }
}
