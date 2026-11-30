package com.garden.planting.assignment;

import com.garden.planting.assignment.AssignmentRepository.AssignmentOption;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assignments")
public class AssignmentController {

    private final AssignmentRepository assignments;

    public AssignmentController(AssignmentRepository assignments) {
        this.assignments = assignments;
    }

    @GetMapping("/eligible")
    public List<AssignmentOption> eligible(
            @RequestParam(required = false) String household,
            @RequestParam(required = false) String plot,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate plantDate) {
        return assignments.eligible(blankToNull(household), blankToNull(plot), plantDate);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
