package com.garden.planting.planting;

import static org.assertj.core.api.Assertions.assertThat;

import com.garden.planting.planting.Occupancy.Span;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class OccupancyTest {

    private static LocalDate d(int month, int day) {
        return LocalDate.of(2025, month, day);
    }

    private static Span span(LocalDate from, LocalDate to, String area) {
        return new Span(from, to, new BigDecimal(area));
    }

    @Test
    void nothingElseOnThePlotMeansZero() {
        assertThat(Occupancy.peakWithin(List.of(), d(1, 1), null)).isEqualByComparingTo("0");
    }

    @Test
    void closureDayStillCountsAsOccupied() {
        List<Span> others = List.of(span(d(1, 1), d(3, 31), "4"));
        assertThat(Occupancy.peakWithin(others, d(3, 31), null)).isEqualByComparingTo("4");
        assertThat(Occupancy.peakWithin(others, d(4, 1), null)).isEqualByComparingTo("0");
    }

    @Test
    void batchEndingBeforeTheWindowDoesNotCount() {
        List<Span> others = List.of(span(d(1, 1), d(1, 31), "4"));
        assertThat(Occupancy.peakWithin(others, d(2, 1), d(2, 28))).isEqualByComparingTo("0");
    }

    @Test
    void batchStartingAfterAClosedWindowDoesNotCount() {
        List<Span> others = List.of(span(d(3, 1), null, "4"));
        assertThat(Occupancy.peakWithin(others, d(1, 1), d(2, 28))).isEqualByComparingTo("0");
        assertThat(Occupancy.peakWithin(others, d(1, 1), d(3, 1))).isEqualByComparingTo("4");
    }

    @Test
    void sequentialBatchesDoNotAddUp() {
        // Two batches that never share a day: the peak is the larger one, not the sum.
        List<Span> others = List.of(
                span(d(1, 1), d(1, 31), "5"),
                span(d(2, 1), null, "3"));
        assertThat(Occupancy.peakWithin(others, d(1, 1), null)).isEqualByComparingTo("5");
    }

    @Test
    void overlappingBatchesAddUpOnTheDayTheyMeet() {
        List<Span> others = List.of(
                span(d(1, 1), d(3, 31), "5"),
                span(d(2, 15), null, "3"),
                span(d(4, 1), null, "1"));
        assertThat(Occupancy.peakWithin(others, d(1, 1), null)).isEqualByComparingTo("8");
        assertThat(Occupancy.peakWithin(others, d(4, 1), null)).isEqualByComparingTo("4");
    }

    @Test
    void batchAlreadyRunningAtWindowStartCounts() {
        List<Span> others = List.of(span(d(1, 1), null, "2.5"));
        assertThat(Occupancy.peakWithin(others, d(6, 1), d(6, 30))).isEqualByComparingTo("2.5");
    }
}
