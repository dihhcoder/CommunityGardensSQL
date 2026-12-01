package com.garden.planting.plot;

import com.garden.planting.common.BlockedException;
import com.garden.planting.common.NotFoundException;
import com.garden.planting.common.StaleRevisionException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.plot.PlotRepository.Assignment;
import com.garden.planting.plot.PlotRepository.Plot;
import com.garden.planting.plot.PlotRepository.Repair;
import com.garden.planting.plot.PlotRepository.Row;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Plot management (Member 2). Rules and messages follow crud.PlotCRUD. */
@Service
public class PlotService {

    /** Repairs is null for ground plots, which cannot have raised-bed repairs. */
    public record Detail(Plot plot, List<Assignment> assignments, List<Repair> repairs) {
    }

    public record NewPlot(String location, BigDecimal area, String typeCode, String textureCode, BigDecimal ph,
                          String materialCode, BigDecimal height) {
    }

    public record PlotChange(String location, BigDecimal area, String textureCode, BigDecimal ph,
                             String materialCode, BigDecimal height, Integer revNo) {
    }

    private final PlotRepository repo;

    public PlotService(PlotRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<Row> search(String plotCode, String plotLocation, String plotType) {
        String plot = (plotCode == null || plotCode.isBlank()) ? null : plotCode.trim();
        String location = (plotLocation == null || plotLocation.isBlank()) ? null : plotLocation.trim();
        String type = (plotType == null || plotType.isBlank() || plotType.equalsIgnoreCase("All"))
                ? null : plotType.trim();
        return repo.search(plot, location, type);
    }

    @Transactional(readOnly = true)
    public Detail detail(String plotCode) {
        String code = plotCode.trim().toUpperCase();
        Plot p = repo.load(code).orElseThrow(() -> new NotFoundException("Plot '" + code + "' does not exist."));
        return new Detail(p, repo.assignments(code), "RSD".equalsIgnoreCase(p.typeCode()) ? repo.repairs(code) : null);
    }

    @Transactional
    public Detail create(NewPlot in) {
        if (in.area() == null || in.area().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Usable area must be greater than zero.");
        }
        String location = required(in.location(), "Plot location");
        String typeCode = in.typeCode() == null ? "" : in.typeCode().trim().toUpperCase();
        if (!"GND".equals(typeCode) && !"RSD".equals(typeCode)) {
            throw new ValidationException("Invalid Type Code!");
        }
        String tex = null;
        String mat = null;
        if ("GND".equals(typeCode)) {
            tex = texture(in.textureCode());
            checkPh(in.ph());
        } else {
            if (in.height() == null || in.height().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ValidationException("Raised bed height must be greater than zero.");
            }
            mat = material(in.materialCode());
        }
        String plotCode = repo.nextCode("PLOTS", "plot_code", "P");
        repo.insert(plotCode, location, in.area(), typeCode);
        if (tex != null) {
            repo.insertGround(plotCode, tex, in.ph());
        } else {
            repo.insertRaised(plotCode, mat, in.height());
        }
        return detail(plotCode);
    }

    /** Ordinary edits protect the marker number and the physical type. */
    @Transactional
    public Detail update(String plotCode, PlotChange in) {
        if (in.area() == null || in.area().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Usable area must be greater than zero.");
        }
        String code = plotCode.trim().toUpperCase();
        String location = required(in.location(), "Plot location");
        if (in.revNo() == null) {
            throw new ValidationException("The loaded revision number is required.");
        }
        String typeCode = repo.lockType(code).orElse(null);
        BigDecimal activeArea = repo.activePlantedArea(code);
        if (in.area().compareTo(activeArea) < 0) {
            throw new ValidationException("New area (" + in.area().toPlainString()
                    + " sq.m) is smaller than currently planted area (" + activeArea.toPlainString() + " sq.m).");
        }
        if (typeCode == null || (!typeCode.equalsIgnoreCase("GND") && !typeCode.equalsIgnoreCase("RSD"))) {
            throw new NotFoundException("Plot type '" + typeCode + "' does not exist.");
        }
        String tex = null;
        String mat = null;
        if ("GND".equalsIgnoreCase(typeCode)) {
            tex = texture(in.textureCode());
            checkPh(in.ph());
        } else {
            if (in.height() == null || in.height().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ValidationException("Raised bed height must be greater than zero.");
            }
            mat = material(in.materialCode());
        }
        if (repo.update(code, location, in.area(), in.revNo()) == 0) {
            throw new StaleRevisionException("Stale revision number. Please reload the plot and try again.");
        }
        if (tex != null) {
            repo.updateGround(code, tex, in.ph());
        } else {
            repo.updateRaised(code, mat, in.height());
        }
        return detail(code);
    }

    @Transactional
    public void delete(String plotCode) {
        if (plotCode == null || plotCode.isBlank()) {
            throw new ValidationException("Plot code cannot be blank.");
        }
        String code = plotCode.trim().toUpperCase();
        repo.lockType(code);
        if (repo.dependencies(code) > 0) {
            throw new BlockedException("Delete blocked. Plot '" + code + "' has existing assignments or repairs.");
        }
        if (repo.delete(code) == 0) {
            throw new NotFoundException("Plot '" + code + "' does not exist.");
        }
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(name + " is required.");
        }
        return value.trim();
    }

    // Choices shown before input; checked again at save time
    private String texture(String code) {
        String c = code == null ? "" : code.trim().toUpperCase();
        if (c.isEmpty() || !repo.textureExists(c)) {
            throw new ValidationException("Choose a soil texture: Sandy, Loamy or Clayey.");
        }
        return c;
    }

    private String material(String code) {
        String c = code == null ? "" : code.trim().toUpperCase();
        if (c.isEmpty() || !repo.materialExists(c)) {
            throw new ValidationException("Choose a bed material: Wood, Concrete or Metal.");
        }
        return c;
    }

    // Same range as the GROUND_PLOTS check constraint; blank means unassessed
    private static void checkPh(BigDecimal ph) {
        if (ph != null && (ph.compareTo(BigDecimal.ZERO) < 0 || ph.compareTo(BigDecimal.valueOf(14)) > 0)) {
            throw new ValidationException("Soil pH must be between 0 and 14, or blank if unassessed.");
        }
    }
}
