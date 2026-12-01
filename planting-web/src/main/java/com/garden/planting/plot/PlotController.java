package com.garden.planting.plot;

import com.garden.planting.plot.PlotRepository.Row;
import com.garden.planting.plot.PlotService.Detail;
import com.garden.planting.plot.PlotService.NewPlot;
import com.garden.planting.plot.PlotService.PlotChange;
import java.util.List;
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
@RequestMapping("/api/plots")
public class PlotController {

    private final PlotService plots;

    public PlotController(PlotService plots) {
        this.plots = plots;
    }

    @GetMapping
    public List<Row> search(@RequestParam(required = false) String plot,
                            @RequestParam(required = false) String location,
                            @RequestParam(required = false) String type) {
        return plots.search(plot, location, type);
    }

    @GetMapping("/{code}")
    public Detail detail(@PathVariable String code) {
        return plots.detail(code);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Detail create(@RequestBody NewPlot body) {
        return plots.create(body);
    }

    @PutMapping("/{code}")
    public Detail update(@PathVariable String code, @RequestBody PlotChange body) {
        return plots.update(code, body);
    }

    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code) {
        plots.delete(code);
    }
}
