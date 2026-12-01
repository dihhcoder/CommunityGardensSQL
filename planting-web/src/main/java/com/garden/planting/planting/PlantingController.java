package com.garden.planting.planting;

import com.garden.planting.assignment.AllocationRepository.Allocation;
import com.garden.planting.planting.PlantingRequests.ClosePlanting;
import com.garden.planting.planting.PlantingRequests.CreatePlanting;
import com.garden.planting.planting.PlantingRequests.UpdatePlanting;
import com.garden.planting.planting.PlantingViews.PlantingDetail;
import com.garden.planting.planting.PlantingViews.PlantingRow;
import com.garden.planting.planting.PlantingViews.SearchCriteria;
import com.garden.planting.planting.PlantingViews.Status;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/plantings")
public class PlantingController {

    private final PlantingService service;
    private final CloseAndReleaseService closeAndRelease;

    public PlantingController(PlantingService service, CloseAndReleaseService closeAndRelease) {
        this.service = service;
        this.closeAndRelease = closeAndRelease;
    }

    @GetMapping
    public List<PlantingRow> search(
            @RequestParam(required = false) String plantCode,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String household,
            @RequestParam(required = false) String plot,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false, defaultValue = "ALL") Status status) {
        return service.search(new SearchCriteria(plantCode, crop, household, plot, method, from, to, status));
    }

    @GetMapping("/{plantCode}")
    public PlantingDetail detail(@PathVariable String plantCode) {
        return service.detail(plantCode);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlantingDetail create(@RequestBody CreatePlanting request) {
        return service.create(request);
    }

    @PutMapping("/{plantCode}")
    public PlantingDetail update(@PathVariable String plantCode, @RequestBody UpdatePlanting request) {
        return service.update(plantCode, request);
    }

    @PostMapping("/{plantCode}/close")
    public PlantingDetail close(@PathVariable String plantCode, @RequestBody ClosePlanting request) {
        return service.close(plantCode, request);
    }

    @DeleteMapping("/{plantCode}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String plantCode, @RequestParam(required = false) Integer revNo) {
        service.delete(plantCode, revNo);
    }

    /** Closes the listed batches and releases their assignment together, or saves nothing. */
    @PostMapping("/close-and-release/{assignCode}")
    public Allocation closeAndRelease(@PathVariable String assignCode,
                                      @RequestBody CloseAndReleaseService.CloseAndRelease request) {
        return closeAndRelease.closeAndRelease(assignCode, request);
    }
}
