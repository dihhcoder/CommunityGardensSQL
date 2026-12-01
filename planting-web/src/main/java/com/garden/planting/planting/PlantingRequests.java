package com.garden.planting.planting;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Request bodies accepted by the planting API. */
public final class PlantingRequests {

    private PlantingRequests() {
    }

    public record CreatePlanting(
            String plantCode,
            String assignCode,
            String cropCode,
            LocalDate plantDate,
            String methodCode,
            BigDecimal plantArea) {
    }

    /** The planting reference and assignment are not editable; they come from the URL and the saved row. */
    public record UpdatePlanting(
            String cropCode,
            LocalDate plantDate,
            String methodCode,
            BigDecimal plantArea,
            Integer revNo) {
    }

    public record ClosePlanting(LocalDate closeDate, Integer revNo) {
    }
}
