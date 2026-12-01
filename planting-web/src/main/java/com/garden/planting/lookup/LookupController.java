package com.garden.planting.lookup;

import com.garden.planting.lookup.Lookups.Crop;
import com.garden.planting.lookup.Lookups.Detail;
import com.garden.planting.lookup.Lookups.Method;
import com.garden.planting.lookup.Lookups.PlotType;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/lookups")
public class LookupController {

    private final LookupRepository lookups;

    public LookupController(LookupRepository lookups) {
        this.lookups = lookups;
    }

    @GetMapping("/crops")
    public List<Crop> crops() {
        return lookups.crops();
    }

    @GetMapping("/methods")
    public List<Method> methods() {
        return lookups.methods();
    }

    @GetMapping("/plot-types")
    public List<PlotType> plotTypes() {
        return lookups.plotTypes();
    }

    @GetMapping("/textures")
    public List<Detail> textures() {
        return lookups.textures();
    }

    @GetMapping("/materials")
    public List<Detail> materials() {
        return lookups.materials();
    }
}
