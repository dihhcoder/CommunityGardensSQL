package com.garden.planting.household;

import com.garden.planting.household.HouseholdRepository.Row;
import com.garden.planting.household.HouseholdRepository.SearchField;
import com.garden.planting.household.HouseholdRepository.Zone;
import com.garden.planting.household.HouseholdService.ContactChange;
import com.garden.planting.household.HouseholdService.Detail;
import com.garden.planting.household.HouseholdService.NewHousehold;
import com.garden.planting.household.HouseholdService.ZoneRename;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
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
@RequestMapping("/api")
public class HouseholdController {

    private final HouseholdService households;

    public HouseholdController(HouseholdService households) {
        this.households = households;
    }

    /** The search choices, so the page shows the same options as the console menu. */
    @GetMapping("/households/search-fields")
    public List<Map<String, String>> searchFields() {
        return Arrays.stream(SearchField.values()).map(f -> Map.of("code", f.name(), "label", f.label())).toList();
    }

    @GetMapping("/households")
    public List<Row> search(@RequestParam(required = false) SearchField field,
                            @RequestParam(required = false) String q) {
        return households.search(field, q);
    }

    @GetMapping("/households/{code}")
    public Detail detail(@PathVariable String code) {
        return households.detail(code);
    }

    @PostMapping("/households")
    @ResponseStatus(HttpStatus.CREATED)
    public Detail create(@RequestBody NewHousehold body) {
        return households.create(body);
    }

    @PutMapping("/households/{code}")
    public Detail updateContact(@PathVariable String code, @RequestBody ContactChange body) {
        return households.updateContact(code, body);
    }

    @DeleteMapping("/households/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String code, @RequestParam(required = false) Integer revNo) {
        households.delete(code, revNo);
    }

    @GetMapping("/zones")
    public List<Zone> zones() {
        return households.zones();
    }

    @PutMapping("/zones/{code}")
    public List<Zone> renameZone(@PathVariable String code, @RequestBody ZoneRename body) {
        return households.renameZone(code, body);
    }
}
