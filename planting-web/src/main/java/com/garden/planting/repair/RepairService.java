package com.garden.planting.repair;

import com.garden.planting.common.NotFoundException;
import com.garden.planting.common.StaleRevisionException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.plot.PlotRepository;
import com.garden.planting.repair.RepairRepository.Repair;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Raised-bed repair entries (Member 2). Rules and messages follow crud.BedRepairCRUD. */
@Service
public class RepairService {

    public record NewRepair(String plotCode, LocalDate repairDate, String workDesc, BigDecimal cost) {
    }

    public record RepairChange(LocalDate repairDate, String workDesc, BigDecimal cost, Integer revNo) {
    }

    private final RepairRepository repo;
    private final PlotRepository plots;
    private final Clock clock;

    public RepairService(RepairRepository repo, PlotRepository plots, Clock clock) {
        this.repo = repo;
        this.plots = plots;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Repair> search(String repairFilter, String plotFilter, LocalDate from, LocalDate to) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new ValidationException("End date cannot precede start date (" + from + ").");
        }
        String repairCode = (repairFilter == null || repairFilter.isBlank()) ? null : repairFilter.trim().toUpperCase();
        String plotCode = (plotFilter == null || plotFilter.isBlank()) ? null : plotFilter.trim().toUpperCase();
        return repo.search(repairCode, plotCode, from, to);
    }

    @Transactional(readOnly = true)
    public Repair load(String repairCode) {
        if (repairCode == null || repairCode.isBlank()) {
            throw new ValidationException("Repair code cannot be blank.");
        }
        String code = repairCode.trim().toUpperCase();
        return repo.load(code).orElseThrow(() -> new NotFoundException("Repair '" + code + "' does not exist."));
    }

    @Transactional
    public Repair create(NewRepair in) {
        if (in.plotCode() == null || in.plotCode().isBlank()) {
            throw new ValidationException("Plot code is required.");
        }
        String desc = checkEntry(in.repairDate(), in.workDesc(), in.cost());
        String code = in.plotCode().trim().toUpperCase();
        if (!repo.lockRaisedBed(code)) {
            throw new ValidationException("Plot '" + code + "' is not a registered raised bed.");
        }
        String repairCode = plots.nextCode("BED_REPAIRS", "repair_code", "R");
        repo.insert(repairCode, code, in.repairDate(), desc, in.cost());
        return load(repairCode);
    }

    @Transactional
    public Repair update(String repairCode, RepairChange in) {
        if (repairCode == null || repairCode.isBlank()) {
            throw new ValidationException("Repair code is required.");
        }
        String desc = checkEntry(in.repairDate(), in.workDesc(), in.cost());
        if (in.revNo() == null) {
            throw new ValidationException("The loaded revision number is required.");
        }
        String code = repairCode.trim().toUpperCase();
        if (repo.update(code, in.repairDate(), desc, in.cost(), in.revNo()) == 0) {
            throw new StaleRevisionException("Update rejected. Repair not found or stale revision number.");
        }
        return load(code);
    }

    /** Only to correct an erroneous entry; the page asks for confirmation first. */
    @Transactional
    public void delete(String repairCode) {
        if (repairCode == null || repairCode.isBlank()) {
            throw new ValidationException("Repair code cannot be blank.");
        }
        String code = repairCode.trim().toUpperCase();
        if (repo.delete(code) == 0) {
            throw new NotFoundException("Repair '" + code + "' does not exist.");
        }
    }

    private String checkEntry(LocalDate date, String workDesc, BigDecimal cost) {
        if (date == null) {
            throw new ValidationException("Repair date is required.");
        }
        if (date.isAfter(LocalDate.now(clock))) {
            throw new ValidationException("Repair date cannot be in the future.");
        }
        if (workDesc == null || workDesc.isBlank()) {
            throw new ValidationException("Completed work description cannot be blank.");
        }
        if (workDesc.trim().length() > 255) {
            throw new ValidationException("Completed work description can be at most 255 characters.");
        }
        if (cost != null && cost.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Repair expense cannot be negative.");
        }
        return workDesc.trim();
    }
}
