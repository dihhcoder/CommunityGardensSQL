package com.garden.planting.planting;

import com.garden.planting.planting.PlantingViews.AssignmentContext;
import com.garden.planting.planting.PlantingViews.HarvestEntry;
import com.garden.planting.planting.PlantingViews.PlantingRow;
import com.garden.planting.planting.PlantingViews.SearchCriteria;
import com.garden.planting.planting.PlantingViews.Status;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class PlantingRepository {

    private static final String ROW_SELECT = """
            SELECT pl.plant_code, pl.assign_code, a.hh_code, h.hh_label, a.plot_code,
                   pl.crop_code, c.crop_name, c.variety, pl.plant_date,
                   pl.met_code, m.method, pl.plant_area, pl.close_date, pl.rev_no
            FROM PLANTS pl
                JOIN ASSIGNMENTS a ON a.assign_code = pl.assign_code
                JOIN HOUSEHOLDS h  ON h.hh_code = a.hh_code
                JOIN CROPS c       ON c.crop_code = pl.crop_code
                JOIN METHODS m     ON m.met_code = pl.met_code
            """;

    static final RowMapper<PlantingRow> ROW = (rs, i) -> new PlantingRow(
            rs.getString("plant_code"),
            rs.getString("assign_code"),
            rs.getString("hh_code"),
            rs.getString("hh_label"),
            rs.getString("plot_code"),
            rs.getString("crop_code"),
            rs.getString("crop_name"),
            rs.getString("variety"),
            toLocal(rs.getDate("plant_date")),
            rs.getString("met_code"),
            rs.getString("method"),
            rs.getBigDecimal("plant_area"),
            toLocal(rs.getDate("close_date")),
            rs.getInt("rev_no"));

    private static final RowMapper<AssignmentContext> CONTEXT = (rs, i) -> new AssignmentContext(
            rs.getString("assign_code"),
            rs.getString("hh_code"),
            rs.getString("hh_label"),
            rs.getString("contact"),
            rs.getString("plot_code"),
            rs.getString("plot_location"),
            rs.getString("plot_type"),
            rs.getBigDecimal("plot_area"),
            toLocal(rs.getDate("start_date")),
            toLocal(rs.getDate("end_date")));

    private static final RowMapper<HarvestEntry> HARVEST = (rs, i) -> new HarvestEntry(
            rs.getInt("harvest_seq"),
            toLocal(rs.getDate("harvest_date")),
            rs.getBigDecimal("qty_kg"),
            rs.getString("remarks"));

    private final JdbcTemplate jdbc;

    public PlantingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<PlantingRow> search(SearchCriteria c) {
        StringBuilder sql = new StringBuilder(ROW_SELECT).append(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (c.plantCode() != null) {
            sql.append(" AND pl.plant_code = ?");
            args.add(c.plantCode());
        }
        if (c.crop() != null) {
            sql.append(" AND (pl.crop_code = ? OR LOWER(c.crop_name) LIKE ?)");
            args.add(c.crop().toUpperCase());
            args.add(likePattern(c.crop()));
        }
        if (c.household() != null) {
            sql.append(" AND (a.hh_code = ? OR LOWER(h.hh_label) LIKE ?)");
            args.add(c.household().toUpperCase());
            args.add(likePattern(c.household()));
        }
        if (c.plot() != null) {
            sql.append(" AND a.plot_code = ?");
            args.add(c.plot());
        }
        if (c.method() != null) {
            sql.append(" AND pl.met_code = ?");
            args.add(c.method());
        }
        if (c.plantedFrom() != null) {
            sql.append(" AND pl.plant_date >= ?");
            args.add(Date.valueOf(c.plantedFrom()));
        }
        if (c.plantedTo() != null) {
            sql.append(" AND pl.plant_date <= ?");
            args.add(Date.valueOf(c.plantedTo()));
        }
        if (c.status() == Status.ONGOING) {
            sql.append(" AND pl.close_date IS NULL");
        } else if (c.status() == Status.CLOSED) {
            sql.append(" AND pl.close_date IS NOT NULL");
        }
        sql.append(" ORDER BY pl.plant_date DESC, pl.plant_code ASC");
        return jdbc.query(sql.toString(), ROW, args.toArray());
    }

    public Optional<PlantingRow> find(String plantCode) {
        return jdbc.query(ROW_SELECT + " WHERE pl.plant_code = ?", ROW, plantCode)
                .stream().findFirst();
    }

    public Optional<AssignmentContext> assignmentContext(String assignCode) {
        return jdbc.query("""
                SELECT a.assign_code, a.hh_code, h.hh_label, h.contact, a.plot_code,
                       p.plot_location, t.plot_type, p.plot_area, a.start_date, a.end_date
                FROM ASSIGNMENTS a
                    JOIN HOUSEHOLDS h   ON h.hh_code = a.hh_code
                    JOIN PLOTS p        ON p.plot_code = a.plot_code
                    JOIN TYPES_LOOKUP t ON t.type_code = p.type_code
                WHERE a.assign_code = ?
                """, CONTEXT, assignCode).stream().findFirst();
    }

    public List<HarvestEntry> harvests(String plantCode) {
        return jdbc.query("""
                SELECT harvest_seq, harvest_date, qty_kg, remarks
                FROM HARVESTS
                WHERE plant_code = ?
                ORDER BY harvest_date, harvest_seq
                """, HARVEST, plantCode);
    }

    public boolean exists(String plantCode) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM PLANTS WHERE plant_code = ?", Integer.class, plantCode);
        return n != null && n > 0;
    }

    /**
     * Every batch on the plot (under any assignment), optionally leaving one batch out.
     * A batch never occupies the plot past its assignment's last authorized day, so an
     * unclosed batch under an ended assignment does not block the next occupant.
     */
    public List<Occupancy.Span> spansOnPlot(String plotCode, String excludePlantCode) {
        return jdbc.query("""
                SELECT pl.plant_date, COALESCE(pl.close_date, a.end_date) AS occupied_to, pl.plant_area
                FROM PLANTS pl
                    JOIN ASSIGNMENTS a ON a.assign_code = pl.assign_code
                WHERE a.plot_code = ?
                  AND (? IS NULL OR pl.plant_code <> ?)
                """,
                (rs, i) -> new Occupancy.Span(
                        toLocal(rs.getDate("plant_date")),
                        toLocal(rs.getDate("occupied_to")),
                        rs.getBigDecimal("plant_area")),
                plotCode, excludePlantCode, excludePlantCode);
    }

    public void insert(String plantCode, String assignCode, String cropCode, LocalDate plantDate,
                       String methodCode, BigDecimal plantArea) {
        jdbc.update("""
                INSERT INTO PLANTS (plant_code, assign_code, crop_code, plant_date, met_code,
                                    plant_area, close_date, rev_no)
                VALUES (?, ?, ?, ?, ?, ?, NULL, 1)
                """, plantCode, assignCode, cropCode, Date.valueOf(plantDate), methodCode, plantArea);
    }

    /** Earliest and latest saved harvest dates of a batch, and how many entries it has. */
    public record HarvestBounds(int count, LocalDate first, LocalDate last) {
    }

    public HarvestBounds harvestBounds(String plantCode) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) AS n, MIN(harvest_date) AS first_date, MAX(harvest_date) AS last_date
                FROM HARVESTS
                WHERE plant_code = ?
                """,
                (rs, i) -> new HarvestBounds(rs.getInt("n"),
                        toLocal(rs.getDate("first_date")), toLocal(rs.getDate("last_date"))),
                plantCode);
    }

    /** Returns the number of rows changed; 0 means the loaded revision is stale. */
    public int update(String plantCode, String cropCode, LocalDate plantDate, String methodCode,
                      BigDecimal plantArea, int revNo) {
        return jdbc.update("""
                UPDATE PLANTS
                SET crop_code = ?, plant_date = ?, met_code = ?, plant_area = ?, rev_no = rev_no + 1
                WHERE plant_code = ? AND rev_no = ?
                """, cropCode, Date.valueOf(plantDate), methodCode, plantArea, plantCode, revNo);
    }

    public int close(String plantCode, LocalDate closeDate, int revNo) {
        return jdbc.update("""
                UPDATE PLANTS
                SET close_date = ?, rev_no = rev_no + 1
                WHERE plant_code = ? AND rev_no = ?
                """, Date.valueOf(closeDate), plantCode, revNo);
    }

    public int delete(String plantCode, int revNo) {
        return jdbc.update("DELETE FROM PLANTS WHERE plant_code = ? AND rev_no = ?", plantCode, revNo);
    }

    /** Lowercased LIKE pattern with the user's own wildcards escaped. */
    static String likePattern(String text) {
        String escaped = text.toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    static LocalDate toLocal(Date date) {
        return date == null ? null : date.toLocalDate();
    }
}
