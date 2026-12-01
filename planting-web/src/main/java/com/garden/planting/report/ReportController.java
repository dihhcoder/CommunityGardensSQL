package com.garden.planting.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final HouseholdParticipationService householdParticipation;
    private final PlotAllocationService plotAllocation;
    private final CropEstablishmentService cropEstablishment;

    public ReportController(HouseholdParticipationService householdParticipation,
                            PlotAllocationService plotAllocation,
                            CropEstablishmentService cropEstablishment) {
        this.householdParticipation = householdParticipation;
        this.plotAllocation = plotAllocation;
        this.cropEstablishment = cropEstablishment;
    }

    @GetMapping("/household-participation")
    public HouseholdParticipationService.Report householdParticipation(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String household,
            @RequestParam(required = false) String label,
            @RequestParam(required = false) String zone,
            @RequestParam(required = false) Integer minBatches) {
        return householdParticipation.run(from, to, household, label, zone, minBatches);
    }

    @GetMapping("/plot-allocation-starts")
    public PlotAllocationService.Report plotAllocationStarts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String plot,
            @RequestParam(required = false) String plotType,
            @RequestParam(required = false) Integer minStarts) {
        return plotAllocation.run(from, to, plot, plotType, minStarts);
    }

    @GetMapping("/crop-establishment")
    public CropEstablishmentService.Report cropEstablishment(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) String plotType,
            @RequestParam(required = false) BigDecimal minArea) {
        return cropEstablishment.run(from, to, crop, method, plotType, minArea);
    }
}
