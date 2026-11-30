package com.garden.planting.planting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Read models returned by the planting API. */
public final class PlantingViews {

    private PlantingViews() {
    }

    /** One planting batch with the household and plot taken from its saved assignment. */
    public record PlantingRow(
            String plantCode,
            String assignCode,
            String householdCode,
            String householdLabel,
            String plotCode,
            String cropCode,
            String cropName,
            String variety,
            LocalDate plantDate,
            String methodCode,
            String methodLabel,
            BigDecimal plantArea,
            LocalDate closeDate,
            int revNo) {

        public boolean ongoing() {
            return closeDate == null;
        }
    }

    /** The assignment a batch belongs to, as saved (not the plot's current occupant). */
    public record AssignmentContext(
            String assignCode,
            String householdCode,
            String householdLabel,
            String contact,
            String plotCode,
            String plotLocation,
            String plotType,
            BigDecimal plotArea,
            LocalDate startDate,
            LocalDate endDate) {
    }

    public record HarvestEntry(int seq, LocalDate harvestDate, BigDecimal qtyKg, String remarks) {
    }

    public record PlantingDetail(
            PlantingRow planting,
            AssignmentContext assignment,
            List<HarvestEntry> harvests) {
    }

    /** Search filters. Null or blank means "no restriction". */
    public record SearchCriteria(
            String plantCode,
            String crop,
            String household,
            String plot,
            String method,
            LocalDate plantedFrom,
            LocalDate plantedTo,
            Status status) {
    }

    public enum Status {
        ALL, ONGOING, CLOSED
    }
}
