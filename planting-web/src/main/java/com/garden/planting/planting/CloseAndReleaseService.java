package com.garden.planting.planting;

import com.garden.planting.assignment.AllocationRepository.Allocation;
import com.garden.planting.assignment.AllocationService;
import com.garden.planting.assignment.AllocationService.Release;
import com.garden.planting.common.ValidationException;
import com.garden.planting.planting.PlantingRequests.ClosePlanting;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Closing an assignment's batches and releasing the assignment as one workflow: every closure and the
 * release succeed together, or nothing is saved and the previous records stay as they were.
 */
@Service
public class CloseAndReleaseService {

    public record Closure(String plantCode, LocalDate closeDate, Integer revNo) {
    }

    public record CloseAndRelease(LocalDate endDate, String remarks, Integer revNo, List<Closure> closures) {
    }

    private final PlantingService plantings;
    private final AllocationService allocations;

    public CloseAndReleaseService(PlantingService plantings, AllocationService allocations) {
        this.plantings = plantings;
        this.allocations = allocations;
    }

    @Transactional
    public Allocation closeAndRelease(String assignCode, CloseAndRelease in) {
        Allocation a = allocations.load(assignCode);
        for (Closure c : in.closures() == null ? List.<Closure>of() : in.closures()) {
            if (c.plantCode() == null || c.plantCode().isBlank()) {
                throw new ValidationException("Each closure needs a planting reference.");
            }
            String batchAssignment = plantings.detail(c.plantCode()).planting().assignCode();
            if (!a.assignCode().equalsIgnoreCase(batchAssignment)) {
                throw new ValidationException("Batch " + c.plantCode().trim().toUpperCase()
                        + " belongs to assignment " + batchAssignment + ", not " + a.assignCode() + ".");
            }
            plantings.close(c.plantCode(), new ClosePlanting(c.closeDate(), c.revNo()));
        }
        return allocations.release(a.assignCode(), new Release(in.endDate(), in.remarks(), in.revNo()));
    }
}
