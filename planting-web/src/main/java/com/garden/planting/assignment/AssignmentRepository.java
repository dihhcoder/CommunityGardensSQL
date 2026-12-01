package com.garden.planting.assignment;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Read access to assignments (owned by Member 2) needed for planting work. */
@Repository
public class AssignmentRepository {

    /** An assignment with the descriptions staff need to recognise it. */
    public record AssignmentOption(
            String assignCode,
            String householdCode,
            String householdLabel,
            String plotCode,
            String plotLocation,
            String plotType,
            BigDecimal plotArea,
            LocalDate startDate,
            LocalDate endDate) {

        public boolean covers(LocalDate day) {
            return !day.isBefore(startDate) && (endDate == null || !day.isAfter(endDate));
        }
    }

    private static final String OPTION_SELECT = """
            SELECT a.assign_code, a.hh_code, h.hh_label, a.plot_code, p.plot_location,
                   t.plot_type, p.plot_area, a.start_date, a.end_date
            FROM ASSIGNMENTS a
                JOIN HOUSEHOLDS h   ON h.hh_code = a.hh_code
                JOIN PLOTS p        ON p.plot_code = a.plot_code
                JOIN TYPES_LOOKUP t ON t.type_code = p.type_code
            """;

    private static final RowMapper<AssignmentOption> OPTION = (rs, i) -> new AssignmentOption(
            rs.getString("assign_code"),
            rs.getString("hh_code"),
            rs.getString("hh_label"),
            rs.getString("plot_code"),
            rs.getString("plot_location"),
            rs.getString("plot_type"),
            rs.getBigDecimal("plot_area"),
            rs.getDate("start_date").toLocalDate(),
            rs.getDate("end_date") == null ? null : rs.getDate("end_date").toLocalDate());

    private final JdbcTemplate jdbc;

    public AssignmentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Assignments a batch could be planted under. When a planting date is given,
     * only assignments whose authorized period contains it are returned.
     */
    public List<AssignmentOption> eligible(String household, String plot, LocalDate plantDate) {
        StringBuilder sql = new StringBuilder(OPTION_SELECT).append(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (household != null) {
            sql.append(" AND (a.hh_code = ? OR LOWER(h.hh_label) LIKE ?)");
            args.add(household.toUpperCase());
            args.add("%" + household.toLowerCase().replace("\\", "\\\\")
                    .replace("%", "\\%").replace("_", "\\_") + "%");
        }
        if (plot != null) {
            sql.append(" AND a.plot_code = ?");
            args.add(plot.toUpperCase());
        }
        if (plantDate != null) {
            sql.append(" AND a.start_date <= ? AND (a.end_date IS NULL OR a.end_date >= ?)");
            args.add(Date.valueOf(plantDate));
            args.add(Date.valueOf(plantDate));
        }
        sql.append(" ORDER BY a.start_date DESC, a.assign_code");
        return jdbc.query(sql.toString(), OPTION, args.toArray());
    }

    public Optional<AssignmentOption> find(String assignCode) {
        return jdbc.query(OPTION_SELECT + " WHERE a.assign_code = ?", OPTION, assignCode)
                .stream().findFirst();
    }

    /**
     * Locks the plot row, then re-reads the assignment while locking it. Every
     * planting write on a plot goes through here first, so two users saving
     * batches on the same plot are handled one after the other.
     */
    public Optional<AssignmentOption> lockForPlanting(String assignCode) {
        Optional<AssignmentOption> unlocked = find(assignCode);
        if (unlocked.isEmpty()) {
            return Optional.empty();
        }
        jdbc.queryForList("SELECT plot_code FROM PLOTS WHERE plot_code = ? FOR UPDATE",
                unlocked.get().plotCode());
        jdbc.queryForList("SELECT assign_code FROM ASSIGNMENTS WHERE assign_code = ? FOR UPDATE",
                assignCode);
        return find(assignCode);
    }
}
