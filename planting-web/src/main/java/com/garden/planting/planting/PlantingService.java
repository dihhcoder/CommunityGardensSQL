package com.garden.planting.planting;

import com.garden.planting.common.NotFoundException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.planting.PlantingViews.AssignmentContext;
import com.garden.planting.planting.PlantingViews.PlantingDetail;
import com.garden.planting.planting.PlantingViews.PlantingRow;
import com.garden.planting.planting.PlantingViews.SearchCriteria;
import com.garden.planting.planting.PlantingViews.Status;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlantingService {

    private final PlantingRepository plantings;

    public PlantingService(PlantingRepository plantings) {
        this.plantings = plantings;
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
