package com.garden.planting.planting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Plot-area occupancy over time. A batch occupies its area from planting
 * through closure, both inclusive; an ongoing batch occupies it indefinitely.
 */
final class Occupancy {

    record Span(LocalDate from, LocalDate to, BigDecimal area) {

        boolean covers(LocalDate day) {
            return !day.isBefore(from) && (to == null || !day.isAfter(to));
        }

        boolean overlaps(LocalDate otherFrom, LocalDate otherTo) {
            boolean startsBeforeOtherEnds = otherTo == null || !from.isAfter(otherTo);
            boolean endsAfterOtherStarts = to == null || !to.isBefore(otherFrom);
            return startsBeforeOtherEnds && endsAfterOtherStarts;
        }
    }

    private Occupancy() {
    }

    /**
     * Highest total area that the other batches occupy on any single day
     * within [from, to]. The total only rises when a batch starts, so it is
     * enough to check the window start and every start date inside it.
     */
    static BigDecimal peakWithin(List<Span> others, LocalDate from, LocalDate to) {
        List<Span> overlapping = others.stream().filter(s -> s.overlaps(from, to)).toList();
        List<LocalDate> checkDays = new ArrayList<>();
        checkDays.add(from);
        for (Span s : overlapping) {
            if (s.from().isAfter(from)) {
                checkDays.add(s.from());
            }
        }
        BigDecimal peak = BigDecimal.ZERO;
        for (LocalDate day : checkDays) {
            BigDecimal total = overlapping.stream()
                    .filter(s -> s.covers(day))
                    .map(Span::area)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (total.compareTo(peak) > 0) {
                peak = total;
            }
        }
        return peak;
    }
}
