package com.garden.planting.assignment;

import com.garden.planting.assignment.AllocationRepository.Allocation;
import com.garden.planting.assignment.AllocationRepository.HouseholdChoice;
import com.garden.planting.assignment.AllocationRepository.Row;
import com.garden.planting.common.BlockedException;
import com.garden.planting.common.NotFoundException;
import com.garden.planting.common.StaleRevisionException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.plot.PlotRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Plot assignment, release and correction (Member 2). Rules and messages follow crud.AssignmentCRUD. */
@Service
public class AllocationService {

    public record NewAllocation(String householdCode, String plotCode, LocalDate startDate, LocalDate endDate,
                                String remarks) {
    }

    public record AllocationChange(LocalDate startDate, LocalDate endDate, String remarks, Integer revNo) {
    }

    public record Release(LocalDate endDate, String remarks, Integer revNo) {
    }

    private final AllocationRepository repo;
    private final PlotRepository plots;

    public AllocationService(AllocationRepository repo, PlotRepository plots) {
        this.repo = repo;
        this.plots = plots;
    }

    @Transactional(readOnly = true)
    public List<Row> search(String assignFilter, String hhFilter, String plotFilter, LocalDate from, LocalDate to) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new ValidationException("End date cannot precede start date (" + from + ").");
        }
        String assignCode = (assignFilter == null || assignFilter.isBlank()) ? null : assignFilter.trim().toUpperCase();
        String householdLabel = (hhFilter == null || hhFilter.isBlank()) ? null : hhFilter.trim();
        String plotCode = (plotFilter == null || plotFilter.isBlank()) ? null : plotFilter.trim().toUpperCase();
        return repo.search(assignCode, householdLabel, plotCode, from, to);
    }

    @Transactional(readOnly = true)
    public Allocation load(String assignCode) {
        if (assignCode == null || assignCode.isBlank()) {
            throw new ValidationException("Assignment code cannot be blank.");
        }
        String code = assignCode.trim().toUpperCase();
        return repo.load(code).orElseThrow(() -> new NotFoundException("Assignment '" + code + "' does not exist."));
    }

    @Transactional(readOnly = true)
    public List<HouseholdChoice> households() {
        return repo.households();
    }

    @Transactional
    public Allocation create(NewAllocation in) {
        if (in.householdCode() == null || in.householdCode().isBlank()) {
            throw new ValidationException("Household code is required.");
        }
        if (in.plotCode() == null || in.plotCode().isBlank()) {
            throw new ValidationException("Plot code is required.");
        }
        if (in.startDate() == null) {
            throw new ValidationException("Start date is required.");
        }
        if (in.endDate() != null && in.endDate().isBefore(in.startDate())) {
            throw new ValidationException("End date cannot precede start date.");
        }
        String household = in.householdCode().trim().toUpperCase();
        String plot = in.plotCode().trim().toUpperCase();
        String remarks = remarks(in.remarks());
        if (!repo.householdExists(household)) {
            throw new ValidationException("Household '" + household + "' does not exist.");
        }
        if (!repo.lockPlot(plot)) {
            throw new ValidationException("Plot '" + plot + "' does not exist.");
        }
        if (repo.overlaps(plot, in.startDate(), in.endDate()) > 0) {
            throw new ValidationException("Plot '" + plot + "' already has an overlapping assignment during those dates.");
        }
        String assignCode = plots.nextCode("ASSIGNMENTS", "assign_code", "A");
        repo.insert(assignCode, household, plot, in.startDate(), in.endDate(), remarks);
        return load(assignCode);
    }

    @Transactional
    public Allocation release(String assignCode, Release in) {
        if (assignCode == null || assignCode.isBlank()) {
            throw new ValidationException("Assignment code is required.");
        }
        if (in.endDate() == null) {
            throw new ValidationException("Release end date is required.");
        }
        if (in.revNo() == null) {
            throw new ValidationException("The loaded revision number is required.");
        }
        Allocation a = load(assignCode);
        repo.lockPlot(a.plotCode());
        if (repo.release(a.assignCode(), in.endDate(), remarks(in.remarks()), in.revNo()) == 0) {
            throw new ValidationException(
                    "Stale revision number, end date is less than start date, or active planting batches exist.");
        }
        return load(a.assignCode());
    }

    @Transactional
    public Allocation update(String assignCode, AllocationChange in) {
        if (assignCode == null || assignCode.isBlank() || in.startDate() == null) {
            throw new ValidationException("Assignment code and start date are required.");
        }
        if (in.endDate() != null && in.endDate().isBefore(in.startDate())) {
            throw new ValidationException("End date cannot precede start date.");
        }
        if (in.revNo() == null) {
            throw new ValidationException("The loaded revision number is required.");
        }
        Allocation a = load(assignCode);
        String code = a.assignCode();
        repo.lockPlot(a.plotCode());
        if (repo.overlapsOther(a.plotCode(), code, in.startDate(), in.endDate())) {
            throw new ValidationException("New dates overlap with another assignment on plot '" + a.plotCode() + "'.");
        }
        if (repo.plantsOutside(code, in.startDate(), in.endDate())) {
            throw new ValidationException("Recorded planting batches fall outside the new assignment dates.");
        }
        if (repo.update(code, in.startDate(), in.endDate(), remarks(in.remarks()), in.revNo()) == 0) {
            throw new StaleRevisionException("Stale revision number. Please reload the assignment and try again.");
        }
        return load(code);
    }

    @Transactional
    public void delete(String assignCode) {
        Allocation a = load(assignCode);
        if (repo.delete(a.assignCode()) == 0) {
            throw new BlockedException("Assignment '" + a.assignCode() + "' does not exist or already has planting records.");
        }
    }

    private static String remarks(String remarks) {
        String r = (remarks == null || remarks.isBlank()) ? null : remarks.trim();
        if (r != null && r.length() > 255) {
            throw new ValidationException("Remarks can be at most 255 characters.");
        }
        return r;
    }
}
