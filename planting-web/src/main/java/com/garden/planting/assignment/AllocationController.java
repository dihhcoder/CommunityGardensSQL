package com.garden.planting.assignment;

import com.garden.planting.assignment.AllocationRepository.Allocation;
import com.garden.planting.assignment.AllocationRepository.HouseholdChoice;
import com.garden.planting.assignment.AllocationRepository.Row;
import com.garden.planting.assignment.AllocationService.AllocationChange;
import com.garden.planting.assignment.AllocationService.NewAllocation;
import com.garden.planting.assignment.AllocationService.Release;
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
@RequestMapping("/api/assignments")
public class AllocationController {

    private final AllocationService allocations;

    public AllocationController(AllocationService allocations) {
        this.allocations = allocations;
    }

    @GetMapping
    public List<Row> search(@RequestParam(required = false) String assign,
                            @RequestParam(required = false) String household,
                            @RequestParam(required = false) String plot,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return allocations.search(assign, household, plot, from, to);
    }

    /** Registered households for the assignment form, ordered by label. */
    @GetMapping("/household-choices")
    public List<HouseholdChoice> households() {
        return allocations.households();
    }

    @GetMapping("/{code}")
    public Allocation load(@PathVariable String code) {
        return allocations.load(code);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Allocation create(@RequestBody NewAllocation body) {
        return allocations.create(body);
    }

    @PutMapping("/{code}")
    public Allocation update(@PathVariable String code, @RequestBody AllocationChange body) {
        return allocations.update(code, body);
    }

    @PostMapping("/{code}/release")
    public Allocation release(@PathVariable String code, @RequestBody Release body) {
        return allocations.release(code, body);
    }

    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code) {
        allocations.delete(code);
    }
}
