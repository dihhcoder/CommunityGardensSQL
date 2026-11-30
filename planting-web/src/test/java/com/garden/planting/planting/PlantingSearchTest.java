package com.garden.planting.planting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garden.planting.common.NotFoundException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.planting.PlantingViews.PlantingDetail;
import com.garden.planting.planting.PlantingViews.PlantingRow;
import com.garden.planting.planting.PlantingViews.SearchCriteria;
import com.garden.planting.planting.PlantingViews.Status;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PlantingSearchTest {

    @Autowired
    PlantingService service;

    private static SearchCriteria all() {
        return new SearchCriteria(null, null, null, null, null, null, null, Status.ALL);
    }

    private List<String> codes(SearchCriteria c) {
        return service.search(c).stream().map(PlantingRow::plantCode).toList();
    }

    @Test
    void listsNewestPlantingFirstThenByReference() {
        assertThat(codes(all())).containsExactly("PL03", "PL04", "PL05", "PL02", "PL01");
    }

    @Test
    void blankFiltersDoNotRestrict() {
        SearchCriteria blanks = new SearchCriteria(" ", "", "  ", "", "", null, null, null);
        assertThat(codes(blanks)).hasSize(5);
    }

    @Test
    void allMethodMeansNoRestriction() {
        SearchCriteria c = new SearchCriteria(null, null, null, null, "All", null, null, Status.ALL);
        assertThat(codes(c)).hasSize(5);
    }

    @Test
    void searchesByPlantingReferenceIgnoringCase() {
        SearchCriteria c = new SearchCriteria("pl02", null, null, null, null, null, null, Status.ALL);
        assertThat(codes(c)).containsExactly("PL02");
    }

    @Test
    void cropFilterMatchesCodeOrName() {
        SearchCriteria byCode = new SearchCriteria(null, "c004", null, null, null, null, null, Status.ALL);
        assertThat(codes(byCode)).containsExactly("PL05");

        SearchCriteria byName = new SearchCriteria(null, "tomato", null, null, null, null, null, Status.ALL);
        assertThat(codes(byName)).containsExactly("PL03", "PL04", "PL05");
    }

    @Test
    void householdFilterMatchesCodeOrLabel() {
        SearchCriteria byCode = new SearchCriteria(null, null, "h002", null, null, null, null, Status.ALL);
        assertThat(codes(byCode)).containsExactly("PL05", "PL02");

        SearchCriteria byLabel = new SearchCriteria(null, null, "santos", null, null, null, null, Status.ALL);
        assertThat(codes(byLabel)).containsExactly("PL04", "PL01");
    }

    @Test
    void likeWildcardsInFilterTextAreTreatedLiterally() {
        SearchCriteria c = new SearchCriteria(null, "%", null, null, null, null, null, Status.ALL);
        assertThat(codes(c)).isEmpty();
    }

    @Test
    void plotFilterKeepsEarlierOccupantsBatches() {
        // P003 was reassigned from H002 (A002) to H003 (A003); both batches stay attributed correctly.
        List<PlantingRow> rows = service.search(
                new SearchCriteria(null, null, null, "p003", null, null, null, Status.ALL));
        assertThat(rows).extracting(PlantingRow::plantCode).containsExactly("PL03", "PL02");
        assertThat(rows).extracting(PlantingRow::householdCode).containsExactly("H003", "H002");
    }

    @Test
    void methodFilter() {
        SearchCriteria c = new SearchCriteria(null, null, null, null, "trn", null, null, Status.ALL);
        assertThat(codes(c)).containsExactly("PL03", "PL04");
    }

    @Test
    void dateRangeIsInclusiveOnBothEnds() {
        SearchCriteria c = new SearchCriteria(null, null, null, null, null,
                LocalDate.of(2025, 2, 20), LocalDate.of(2025, 5, 1), Status.ALL);
        assertThat(codes(c)).containsExactly("PL04", "PL05", "PL02");
    }

    @Test
    void reversedDateRangeIsRejected() {
        SearchCriteria c = new SearchCriteria(null, null, null, null, null,
                LocalDate.of(2025, 6, 1), LocalDate.of(2025, 1, 1), Status.ALL);
        assertThatThrownBy(() -> service.search(c)).isInstanceOf(ValidationException.class);
    }

    @Test
    void statusFilterSeparatesOngoingAndClosed() {
        SearchCriteria ongoing = new SearchCriteria(null, null, null, null, null, null, null, Status.ONGOING);
        assertThat(codes(ongoing)).containsExactly("PL03", "PL04", "PL05");

        SearchCriteria closed = new SearchCriteria(null, null, null, null, null, null, null, Status.CLOSED);
        assertThat(codes(closed)).containsExactly("PL02", "PL01");
    }

    @Test
    void detailLoadsSavedAssignmentAndAllHarvests() {
        PlantingDetail d = service.detail(" pl01 ");
        assertThat(d.planting().cropName()).isEqualTo("Lettuce");
        assertThat(d.assignment().householdCode()).isEqualTo("H001");
        assertThat(d.assignment().plotType()).isEqualTo("Ground");
        assertThat(d.harvests()).extracting(PlantingViews.HarvestEntry::seq).containsExactly(1, 2);
    }

    @Test
    void detailOfBatchWithoutHarvestsHasEmptyList() {
        assertThat(service.detail("PL03").harvests()).isEmpty();
    }

    @Test
    void missingBatchIsNotFound() {
        assertThatThrownBy(() -> service.detail("PL99")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.detail("  ")).isInstanceOf(NotFoundException.class);
    }
}
