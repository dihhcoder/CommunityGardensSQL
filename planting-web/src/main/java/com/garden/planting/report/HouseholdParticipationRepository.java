package com.garden.planting.report;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Report 1 (Member 1) query, same SQL as report2() in crud.Member1HouseholdsCRUD. */
@Repository
public class HouseholdParticipationRepository {

    public record Row(
            String householdCode,
            String householdLabel,
            String contact,
            int batches,
            int distinctPlots) {
    }

    private final JdbcTemplate jdbc;

    public HouseholdParticipationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Row> summarize(LocalDate start, LocalDate end, String hh, String label, String zone, int min) {
        // LEFT JOINs keep households with no qualifying planting; distinct plots count only qualifying batches
        StringBuilder sql = new StringBuilder(
                "SELECT h.hh_code, h.hh_label, h.contact, COUNT(p.plant_code) AS batches, "
              + "COUNT(DISTINCT CASE WHEN p.plant_code IS NOT NULL THEN a.plot_code END) AS plots "
              + "FROM HOUSEHOLDS h LEFT JOIN ASSIGNMENTS a ON a.hh_code=h.hh_code "
              + "LEFT JOIN PLANTS p ON p.assign_code=a.assign_code AND p.plant_date BETWEEN ? AND ? "
              + "WHERE h.reg_date <= ?");
        List<Object> p = new ArrayList<>(List.of(Date.valueOf(start), Date.valueOf(end), Date.valueOf(end)));
        if (!hh.isEmpty()) { sql.append(" AND h.hh_code=?"); p.add(hh); }
        if (!label.isEmpty()) { sql.append(" AND h.hh_label LIKE ?"); p.add(like(label)); }
        if (!zone.isEmpty()) { sql.append(" AND h.zone_code=?"); p.add(zone); }
        // HAVING applies the minimum batch count; order by batches (high to low), then household number
        sql.append(" GROUP BY h.hh_code, h.hh_label, h.contact HAVING COUNT(p.plant_code) >= ? "
                 + "ORDER BY batches DESC, h.hh_code");
        p.add(min);

        return jdbc.query(sql.toString(),
                (rs, i) -> new Row(
                        rs.getString("hh_code"),
                        rs.getString("hh_label"),
                        rs.getString("contact"),
                        rs.getInt("batches"),
                        rs.getInt("plots")),
                p.toArray());
    }

    // Same escaping as Member 1's like() helper
    static String like(String t) {
        return "%" + t.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
