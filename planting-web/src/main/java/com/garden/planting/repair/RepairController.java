package com.garden.planting.repair;

import com.garden.planting.repair.RepairRepository.Repair;
import com.garden.planting.repair.RepairService.NewRepair;
import com.garden.planting.repair.RepairService.RepairChange;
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
@RequestMapping("/api/repairs")
public class RepairController {

    private final RepairService repairs;

    public RepairController(RepairService repairs) {
        this.repairs = repairs;
    }

    @GetMapping
    public List<Repair> search(@RequestParam(required = false) String repair,
                               @RequestParam(required = false) String plot,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return repairs.search(repair, plot, from, to);
    }

    @GetMapping("/{code}")
    public Repair load(@PathVariable String code) {
        return repairs.load(code);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Repair create(@RequestBody NewRepair body) {
        return repairs.create(body);
    }

    @PutMapping("/{code}")
    public Repair update(@PathVariable String code, @RequestBody RepairChange body) {
        return repairs.update(code, body);
    }

    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code) {
        repairs.delete(code);
    }
}
