package com.garden.planting.report;

import com.garden.planting.common.ValidationException;
import com.garden.planting.report.HouseholdParticipationRepository.Row;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Report 1: Household Planting Participation (Member 1). Rules follow Member1HouseholdsCRUD.report2(). */
@Service
public class HouseholdParticipationService {

    public static final String TITLE = "Household Planting Participation";
    public static final String MEMBER = "Member 1";
    public static final String NOTE = "0 batches = no planting entries dated in this period; the household "
            + "may still be cultivating a batch planted earlier.";

    public record Report(
            String title,
            String responsibleMember,
            LocalDate from,
            LocalDate to,
            Map<String, String> filters,
            int minimumBatches,
            List<Row> rows,
            String message,
            String note) {
    }

    private final HouseholdParticipationRepository repository;

    public HouseholdParticipationService(HouseholdParticipationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Report run(LocalDate start, LocalDate end, String household, String label, String zone,
                      Integer minBatches) {
        List<String> problems = new ArrayList<>();
        if (start == null) {
            problems.add("Start date is required.");
        }
        if (end == null) {
            problems.add("End date is required.");
        }
        if (start != null && end != null && end.isBefore(start)) {
            problems.add("End date must be on or after the start date.");
        }
        if (minBatches != null && minBatches < 0) {
            problems.add("Enter a whole number of 0 or more.");
        }
        if (!problems.isEmpty()) {
            throw new ValidationException("The report could not be run.", problems);
        }

        // Optional filters (blank = no restriction)
        String hh = household == null ? "" : household.trim().toUpperCase();
        String lbl = label == null ? "" : label.trim();
        String zn = zone == null ? "" : zone.trim().toUpperCase();
        int min = minBatches == null ? 0 : minBatches;

        List<Row> rows = repository.summarize(start, end, hh, lbl, zn, min);

        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("Household number", hh.isEmpty() ? "All" : hh);
        filters.put("Household label", lbl.isEmpty() ? "All" : lbl);
        filters.put("Neighborhood", zn.isEmpty() ? "All" : zn);
        String message = rows.isEmpty() ? "No households match the selected criteria." : null;
        return new Report(TITLE, MEMBER, start, end, filters, min, rows, message, rows.isEmpty() ? null : NOTE);
    }
}
