package com.garden.planting.report;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Report 2 (Member 2) query, same SQL as util.Report2Generation in the console app. */
@Repository
public class PlotAllocationRepository {

    public record Row(
            String plotCode,
            String plotLocation,
            String plotType,
            int totalStarts,
            int distinctHouseholds,
            LocalDate earliestStart,
            LocalDate latestStart) {
    }

    private final JdbcTemplate jdbc;

    public PlotAllocationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Row> summarize(LocalDate start, LocalDate end, String plot, String type, int minStart) {
        return jdbc.query("""
                SELECT p.plot_code, p.plot_location, t.plot_type,
                    COUNT(a.assign_code)         AS total_assign,
                    COUNT(DISTINCT a.hh_code)    AS distinct_hh,
                    MIN(a.start_date)            AS earliest_start,
                    MAX(a.start_date)            AS latest_start
                FROM PLOTS p    JOIN TYPES_LOOKUP t
                                ON p.type_code = t.type_code
                                LEFT JOIN ASSIGNMENTS a
                                ON p.plot_code = a.plot_code
                                AND a.start_date BETWEEN ? AND ?
                WHERE (? IS NULL OR p.plot_code = UPPER(?))
                AND (? IS NULL OR LOWER(t.plot_type) = LOWER(?))
                GROUP BY p.plot_code, p.plot_location, t.plot_type
                HAVING COUNT(a.assign_code) >= ?
                ORDER BY total_assign DESC, p.plot_code ASC
                """,
                (rs, i) -> new Row(
                        rs.getString("plot_code"),
                        rs.getString("plot_location"),
                        rs.getString("plot_type"),
                        rs.getInt("total_assign"),
                        rs.getInt("distinct_hh"),
                        toLocal(rs.getDate("earliest_start")),
                        toLocal(rs.getDate("latest_start"))),
                Date.valueOf(start), Date.valueOf(end), plot, plot, type, type, minStart);
    }

    private static LocalDate toLocal(Date date) {
        return date == null ? null : date.toLocalDate();
    }
}
