package com.garden.planting.report;

import com.garden.planting.common.ValidationException;
import com.garden.planting.report.PlotAllocationRepository.Row;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Report 2: Plot Allocation Starts (Member 2). Rules follow util.Report2Generation. */
@Service
public class PlotAllocationService {

    public static final String TITLE = "Plot Allocation Starts";
    public static final String MEMBER = "Member 2";

    public record Report(
            String title,
            String responsibleMember,
            LocalDate from,
            LocalDate to,
            Map<String, String> filters,
            int minimumStarts,
            List<Row> rows,
            String message) {
    }

    private final PlotAllocationRepository repository;

    public PlotAllocationService(PlotAllocationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Report run(LocalDate startDate, LocalDate endDate, String plotCode, String plotType, Integer minStartIn) {
        int minStart = minStartIn == null ? 0 : minStartIn;
        if (startDate == null || endDate == null || startDate.isAfter(endDate) || minStart < 0) {
            throw new ValidationException("Invalid date range or negative minimum starts.");
        }
        String plot = (plotCode == null || plotCode.isBlank()) ? null : plotCode.trim();
        String type = (plotType == null || plotType.isBlank() || plotType.equalsIgnoreCase("All"))
                ? null : plotType.trim();

        List<Row> rows = repository.summarize(startDate, endDate, plot, type, minStart);

        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("Plot", plot == null ? "All" : plot.toUpperCase());
        filters.put("Plot type", type == null ? "All" : type);
        String message = rows.isEmpty() ? "No plots matched the selected filters." : null;
        return new Report(TITLE, MEMBER, startDate, endDate, filters, minStart, rows, message);
    }
}
