package com.garden.planting.planting;

import com.garden.planting.assignment.AssignmentRepository;
import com.garden.planting.assignment.AssignmentRepository.AssignmentOption;
import com.garden.planting.common.BlockedException;
import com.garden.planting.common.NotFoundException;
import com.garden.planting.common.StaleRevisionException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.lookup.LookupRepository;
import com.garden.planting.planting.PlantingRepository.HarvestBounds;
import com.garden.planting.planting.PlantingRequests.ClosePlanting;
import com.garden.planting.planting.PlantingRequests.CreatePlanting;
import com.garden.planting.planting.PlantingRequests.UpdatePlanting;
import com.garden.planting.planting.PlantingViews.AssignmentContext;
import com.garden.planting.planting.PlantingViews.PlantingDetail;
import com.garden.planting.planting.PlantingViews.PlantingRow;
import com.garden.planting.planting.PlantingViews.SearchCriteria;
import com.garden.planting.planting.PlantingViews.Status;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlantingService {

    private static final Pattern CODE = Pattern.compile("^[A-Z0-9]{1,5}$");
    /** PLANTS.plant_area is DECIMAL(5,2). */
    private static final BigDecimal MAX_AREA = new BigDecimal("999.99");

    private final PlantingRepository plantings;
    private final AssignmentRepository assignments;
    private final LookupRepository lookups;
    private final Clock clock;

    public PlantingService(PlantingRepository plantings, AssignmentRepository assignments,
                           LookupRepository lookups, Clock clock) {
        this.plantings = plantings;
        this.assignments = assignments;
        this.lookups = lookups;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PlantingRow> search(SearchCriteria raw) {
        SearchCriteria c = normalize(raw);
        if (c.plantedFrom() != null && c.plantedTo() != null && c.plantedFrom().isAfter(c.plantedTo())) {
            throw new ValidationException("The planting-date range start must not be after its end.");
        }
        return plantings.search(c);
    }

    @Transactional(readOnly = true)
    public PlantingDetail detail(String plantCode) {
        String code = Codes.normalize(plantCode);
        PlantingRow row = plantings.find(code)
                .orElseThrow(() -> new NotFoundException("Planting batch " + code + " does not exist."));
        AssignmentContext ctx = plantings.assignmentContext(row.assignCode())
                .orElseThrow(() -> new NotFoundException("Assignment " + row.assignCode() + " does not exist."));
        return new PlantingDetail(row, ctx, plantings.harvests(code));
    }

    @Transactional
    public PlantingDetail create(CreatePlanting req) {
        String plantCode = Codes.normalize(req.plantCode());
        String assignCode = Codes.normalize(req.assignCode());
        String cropCode = Codes.normalize(req.cropCode());
        String methodCode = Codes.normalize(req.methodCode());

        List<String> problems = new ArrayList<>();
        if (plantCode.isEmpty()) {
            problems.add("Planting reference is required.");
        } else if (!CODE.matcher(plantCode).matches()) {
            problems.add("Planting reference must be 1 to 5 letters or digits.");
        }
        if (assignCode.isEmpty()) {
            problems.add("Choose the assignment the batch is planted under.");
        }
        if (cropCode.isEmpty()) {
            problems.add("Crop code is required.");
        } else if (lookups.crop(cropCode).isEmpty()) {
            problems.add("Crop code " + cropCode + " is not in the crop register.");
        }
        if (methodCode.isEmpty()) {
            problems.add("Establishment method is required.");
        } else if (lookups.method(methodCode).isEmpty()) {
            problems.add("Method " + methodCode + " is not a permitted establishment method.");
        }
        checkPlantDate(req.plantDate(), problems);
        checkArea(req.plantArea(), problems);
        if (!problems.isEmpty()) {
            throw new ValidationException("The batch was not saved.", problems);
        }

        if (plantings.exists(plantCode)) {
            throw new ValidationException("Planting reference " + plantCode + " is already used.");
        }
        AssignmentOption assignment = assignments.lockForPlanting(assignCode)
                .orElseThrow(() -> new ValidationException("Assignment " + assignCode + " does not exist."));
        checkWithinAssignment(req.plantDate(), assignment);
        checkFitsPlot(req.plantArea(), req.plantDate(), assignment.endDate(), assignment, null);

        plantings.insert(plantCode, assignCode, cropCode, req.plantDate(), methodCode, req.plantArea());
        return detail(plantCode);
    }

    /** Corrects crop, planting date, method or area. Reference and assignment stay as saved. */
    @Transactional
    public PlantingDetail update(String plantCodeIn, UpdatePlanting req) {
        String cropCode = Codes.normalize(req.cropCode());
        String methodCode = Codes.normalize(req.methodCode());
        List<String> problems = new ArrayList<>();
        if (cropCode.isEmpty()) {
            problems.add("Crop code is required.");
        } else if (lookups.crop(cropCode).isEmpty()) {
            problems.add("Crop code " + cropCode + " is not in the crop register.");
        }
        if (methodCode.isEmpty()) {
            problems.add("Establishment method is required.");
        } else if (lookups.method(methodCode).isEmpty()) {
            problems.add("Method " + methodCode + " is not a permitted establishment method.");
        }
        checkPlantDate(req.plantDate(), problems);
        checkArea(req.plantArea(), problems);
        requireRevision(req.revNo(), problems);
        if (!problems.isEmpty()) {
            throw new ValidationException("The changes were not saved.", problems);
        }

        Locked locked = lockForWrite(plantCodeIn, req.revNo());
        PlantingRow row = locked.row();
        HarvestBounds harvests = plantings.harvestBounds(row.plantCode());

        if (harvests.count() > 0 && !cropCode.equals(row.cropCode())) {
            throw new BlockedException("Batch " + row.plantCode() + " already has " + harvests.count()
                    + " harvest entr" + (harvests.count() == 1 ? "y" : "ies")
                    + ", so its crop cannot be replaced. Record a new batch instead.");
        }
        checkWithinAssignment(req.plantDate(), locked.assignment());
        if (row.closeDate() != null && req.plantDate().isAfter(row.closeDate())) {
            throw new ValidationException("Planting date cannot be after the batch closure date "
                    + row.closeDate() + ".");
        }
        if (harvests.first() != null && req.plantDate().isAfter(harvests.first())) {
            throw new ValidationException("Planting date cannot be after the first saved harvest on "
                    + harvests.first() + ".");
        }
        LocalDate occupiedTo = row.closeDate() != null ? row.closeDate() : locked.assignment().endDate();
        checkFitsPlot(req.plantArea(), req.plantDate(), occupiedTo, locked.assignment(), row.plantCode());

        if (plantings.update(row.plantCode(), cropCode, req.plantDate(), methodCode,
                req.plantArea(), req.revNo()) != 1) {
            throw stale(row.plantCode());
        }
        return detail(row.plantCode());
    }

    /** Records (or corrects) the actual closure date. Closing is not deletion. */
    @Transactional
    public PlantingDetail close(String plantCodeIn, ClosePlanting req) {
        List<String> problems = new ArrayList<>();
        if (req.closeDate() == null) {
            problems.add("Closure date is required.");
        } else if (req.closeDate().isAfter(LocalDate.now(clock))) {
            problems.add("Closure date cannot be in the future.");
        }
        requireRevision(req.revNo(), problems);
        if (!problems.isEmpty()) {
            throw new ValidationException("The batch was not closed.", problems);
        }

        Locked locked = lockForWrite(plantCodeIn, req.revNo());
        PlantingRow row = locked.row();
        LocalDate closeDate = req.closeDate();
        if (closeDate.isBefore(row.plantDate())) {
            throw new ValidationException("Closure date cannot precede the planting date " + row.plantDate() + ".");
        }
        HarvestBounds harvests = plantings.harvestBounds(row.plantCode());
        if (harvests.last() != null && closeDate.isBefore(harvests.last())) {
            throw new ValidationException("Closure date cannot precede the last saved harvest on "
                    + harvests.last() + ".");
        }
        LocalDate assignmentEnd = locked.assignment().endDate();
        if (assignmentEnd != null && closeDate.isAfter(assignmentEnd)) {
            throw new ValidationException("Closure date cannot be after assignment "
                    + locked.assignment().assignCode() + " ended on " + assignmentEnd + ".");
        }
        // A corrected, later closure date makes the batch occupy space for longer.
        checkFitsPlot(row.plantArea(), row.plantDate(), closeDate, locked.assignment(), row.plantCode());

        if (plantings.close(row.plantCode(), closeDate, req.revNo()) != 1) {
            throw stale(row.plantCode());
        }
        return detail(row.plantCode());
    }

    /** Removes a batch entered in error. Batches with harvest entries are kept. */
    @Transactional
    public void delete(String plantCodeIn, Integer revNo) {
        List<String> problems = new ArrayList<>();
        requireRevision(revNo, problems);
        if (!problems.isEmpty()) {
            throw new ValidationException("The batch was not deleted.", problems);
        }
        Locked locked = lockForWrite(plantCodeIn, revNo);
        String code = locked.row().plantCode();
        HarvestBounds harvests = plantings.harvestBounds(code);
        if (harvests.count() > 0) {
            throw new BlockedException("Batch " + code + " has " + harvests.count()
                    + " harvest entr" + (harvests.count() == 1 ? "y" : "ies")
                    + " and must be kept. Only an erroneous batch without harvests can be deleted.");
        }
        if (plantings.delete(code, revNo) != 1) {
            throw stale(code);
        }
    }

    private record Locked(PlantingRow row, AssignmentOption assignment) {
    }

    /** Locks the plot and assignment of an existing batch and checks the loaded revision. */
    private Locked lockForWrite(String plantCodeIn, int revNo) {
        String code = Codes.normalize(plantCodeIn);
        PlantingRow before = plantings.find(code)
                .orElseThrow(() -> new NotFoundException("Planting batch " + code + " does not exist."));
        AssignmentOption assignment = assignments.lockForPlanting(before.assignCode())
                .orElseThrow(() -> new NotFoundException("Assignment " + before.assignCode() + " does not exist."));
        PlantingRow row = plantings.find(code)
                .orElseThrow(() -> new NotFoundException("Planting batch " + code + " was deleted by someone else."));
        if (row.revNo() != revNo) {
            throw stale(code);
        }
        return new Locked(row, assignment);
    }

    private static void requireRevision(Integer revNo, List<String> problems) {
        if (revNo == null) {
            problems.add("The loaded revision number is missing. Reload the batch.");
        }
    }

    private static StaleRevisionException stale(String code) {
        return new StaleRevisionException("Batch " + code
                + " was changed by someone else after you loaded it. Reload it to see the latest values.");
    }

    private void checkPlantDate(LocalDate plantDate, List<String> problems) {
        if (plantDate == null) {
            problems.add("Planting date is required.");
        } else if (plantDate.isAfter(LocalDate.now(clock))) {
            problems.add("Planting date cannot be in the future.");
        }
    }

    private static void checkArea(BigDecimal area, List<String> problems) {
        if (area == null) {
            problems.add("Batch area is required.");
        } else if (area.signum() <= 0) {
            problems.add("Batch area must be greater than zero.");
        } else if (area.stripTrailingZeros().scale() > 2) {
            problems.add("Batch area can have at most two decimal places.");
        } else if (area.compareTo(MAX_AREA) > 0) {
            problems.add("Batch area cannot exceed " + MAX_AREA + " sq. m.");
        }
    }

    private static void checkWithinAssignment(LocalDate plantDate, AssignmentOption a) {
        if (!a.covers(plantDate)) {
            String period = a.startDate() + (a.endDate() == null ? " onward" : " to " + a.endDate());
            throw new ValidationException("Planting date " + plantDate + " is outside assignment "
                    + a.assignCode() + " (" + period + ").");
        }
    }

    /**
     * The batch alone must fit the plot, and together with every other batch
     * occupying the plot at the same time it must not exceed the usable area.
     */
    private void checkFitsPlot(BigDecimal area, LocalDate from, LocalDate to,
                               AssignmentOption a, String excludePlantCode) {
        if (area.compareTo(a.plotArea()) > 0) {
            throw new ValidationException("Batch area " + area.toPlainString() + " sq. m exceeds plot "
                    + a.plotCode() + "'s usable area of " + a.plotArea().toPlainString() + " sq. m.");
        }
        BigDecimal occupied = Occupancy.peakWithin(plantings.spansOnPlot(a.plotCode(), excludePlantCode), from, to);
        BigDecimal free = a.plotArea().subtract(occupied);
        if (area.compareTo(free) > 0) {
            throw new ValidationException("Plot " + a.plotCode() + " has only " + free.toPlainString()
                    + " sq. m free during this batch's period: other batches occupy up to "
                    + occupied.toPlainString() + " of " + a.plotArea().toPlainString() + " sq. m.");
        }
    }

    private static SearchCriteria normalize(SearchCriteria c) {
        return new SearchCriteria(
                Codes.blankToNull(Codes.upper(c.plantCode())),
                Codes.blankToNull(c.crop()),
                Codes.blankToNull(c.household()),
                Codes.blankToNull(Codes.upper(c.plot())),
                Codes.allToNull(Codes.upper(c.method())),
                c.plantedFrom(),
                c.plantedTo(),
                c.status() == null ? Status.ALL : c.status());
    }
}
