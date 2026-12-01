package com.garden.planting.report;

import com.garden.planting.common.ValidationException;
import com.garden.planting.lookup.LookupRepository;
import com.garden.planting.lookup.Lookups.Method;
import com.garden.planting.lookup.Lookups.PlotType;
import com.garden.planting.report.CropEstablishmentRepository.Row;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CropEstablishmentService {

    public static final String TITLE = "Crop Establishment Summary";
    public static final String MEMBER = "Member 3";

    /** Everything the report page needs, including the header the spec asks every report to show. */
    public record Report(
            String title,
            String responsibleMember,
            LocalDate from,
            LocalDate to,
            Map<String, String> filters,
            BigDecimal minimumArea,
            List<Row> rows,
            String message) {
    }

    private final CropEstablishmentRepository repository;
    private final LookupRepository lookups;

    public CropEstablishmentService(CropEstablishmentRepository repository, LookupRepository lookups) {
        this.repository = repository;
        this.lookups = lookups;
    }

    @Transactional(readOnly = true)
    public Report run(LocalDate from, LocalDate to, String crop, String method, String plotType,
                      BigDecimal minArea) {
        List<String> problems = new ArrayList<>();
        if (from == null) {
            problems.add("Start date is required.");
        }
        if (to == null) {
            problems.add("End date is required.");
        }
        if (from != null && to != null && from.isAfter(to)) {
            problems.add("Start date must be on or before the end date.");
        }
        if (minArea != null && minArea.signum() < 0) {
            problems.add("Minimum planted area cannot be negative.");
        }
        if (!problems.isEmpty()) {
            throw new ValidationException("The report could not be run.", problems);
        }

        String cropCode = optional(crop);
        String methodCode = optional(method);
        String type = optional(plotType);
        BigDecimal threshold = minArea == null ? BigDecimal.ZERO : minArea;

        List<Row> rows = repository.summarize(from, to, cropCode, methodCode, type, threshold);

        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("Crop code", cropCode == null ? "All" : cropCode);
        filters.put("Method", methodCode == null ? "All" : methodLabel(methodCode));
        filters.put("Plot type", type == null ? "All" : plotTypeLabel(type));

        String message = rows.isEmpty()
                ? "No planting batches were established between " + from + " and " + to
                  + " for the selected filters. This means no qualifying planting entries were recorded,"
                  + " not that nothing was growing."
                : null;
        return new Report(TITLE, MEMBER, from, to, filters, threshold, rows, message);
    }

    /** Header shows the shared label (e.g. "Direct"), not the stored code. */
    private String methodLabel(String code) {
        return lookups.method(code).map(Method::label).orElse(code);
    }

    private String plotTypeLabel(String codeOrLabel) {
        return lookups.plotTypes().stream()
                .filter(t -> t.code().equalsIgnoreCase(codeOrLabel) || t.label().equalsIgnoreCase(codeOrLabel))
                .map(PlotType::label)
                .findFirst()
                .orElse(codeOrLabel);
    }

    /** Blank or "All" removes the restriction. */
    private static String optional(String value) {
        if (value == null || value.isBlank() || value.trim().equalsIgnoreCase("all")) {
            return null;
        }
        return value.trim().toUpperCase();
    }
}
