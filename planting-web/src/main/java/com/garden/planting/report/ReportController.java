package com.garden.planting.report;

import com.garden.planting.report.CropEstablishmentService.Report;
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

    public ReportController(CropEstablishmentService cropEstablishment) {
        this.cropEstablishment = cropEstablishment;
    }

    @GetMapping("/crop-establishment")
    public Report cropEstablishment(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) String plotType,
            @RequestParam(required = false) BigDecimal minArea) {
        return cropEstablishment.run(from, to, crop, method, plotType, minArea);
    }
}
