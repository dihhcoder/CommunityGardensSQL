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

    private final CropEstablishmentService cropEstablishment;
    private final PlotAllocationService plotAllocation;

    public ReportController(CropEstablishmentService cropEstablishment, PlotAllocationService plotAllocation) {
        this.cropEstablishment = cropEstablishment;
        this.plotAllocation = plotAllocation;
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
