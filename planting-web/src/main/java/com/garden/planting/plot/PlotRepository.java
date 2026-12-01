package com.garden.planting.plot;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.stereotype.Repository;

/** Plot SQL, same statements as crud.PlotCRUD in the console app. */
@Repository
public class PlotRepository {

    public record Row(String plotCode, String location, String plotType, BigDecimal area) {
    }

    public record Plot(String plotCode, String location, String typeCode, String plotType, BigDecimal area,
                       int revNo, String textureCode, String texture, BigDecimal ph,
                       String materialCode, String material, BigDecimal height) {
    }

    public record Assignment(String assignCode, String householdCode, String householdLabel, LocalDate startDate,
                             LocalDate endDate, String remarks, int revNo) {
    }

    public record Repair(String repairCode, LocalDate repairDate, String workDesc, BigDecimal cost, int revNo) {
    }

    private final JdbcTemplate jdbc;

    public PlotRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Same as util.DatabaseFuncs.generateNextCode: highest code with the prefix, plus one. */
    public String nextCode(String table, String column, String prefix) {
        String max = jdbc.queryForObject("SELECT MAX(" + column + ") FROM " + table + " WHERE " + column + " LIKE ?",
                String.class, prefix + "%");
        if (max != null) {
            int num = Integer.parseInt(max.substring(prefix.length()));
            return String.format("%s%03d", prefix, num + 1);
        }
        return prefix + "001";
    }

    public void insert(String code, String location, BigDecimal area, String typeCode) {
        jdbc.update("INSERT INTO PLOTS (plot_code, plot_location, plot_area, type_code, rev_no) VALUES (?, ?, ?, ?, 1)",
                code, location, area, typeCode);
    }

    public void insertGround(String code, String texCode, BigDecimal ph) {
        jdbc.update("INSERT INTO GROUND_PLOTS (plot_code, tex_code, ph_level, rev_no) VALUES (?, ?, ?, 1)",
                code, texCode, decimal(ph));
    }

    public void insertRaised(String code, String matCode, BigDecimal height) {
        jdbc.update("INSERT INTO RAISED_BEDS (plot_code, mat_code, bed_height, rev_no) VALUES (?, ?, ?, 1)",
                code, matCode, height);
    }

    public List<Row> search(String plot, String location, String type) {
        return jdbc.query("""
                SELECT  p.plot_code, p.plot_location, t.plot_type, plot_area
                FROM    PLOTS p JOIN TYPES_LOOKUP t
                                ON p.type_code = t.type_code
                WHERE (? IS NULL OR p.plot_code = UPPER(?))
                AND (? IS NULL OR LOWER(p.plot_location) = LOWER(?))
                AND (? IS NULL OR LOWER(t.plot_type) = LOWER(?))
                ORDER BY   p.plot_code ASC
                """, (rs, i) -> new Row(rs.getString(1), rs.getString(2), rs.getString(3), rs.getBigDecimal(4)),
                plot, plot, location, location, type, type);
    }

    public Optional<Plot> load(String code) {
        return jdbc.query("""
                SELECT  p.plot_code, p.plot_location, p.type_code, t.plot_type,
                        p.plot_area, p.rev_no, gp.tex_code, tx.soil_tex, gp.ph_level,
                        rb.mat_code, m.bed_mat, rb.bed_height
                FROM PLOTS p    JOIN TYPES_LOOKUP t             ON p.type_code = t.type_code
                                LEFT JOIN GROUND_PLOTS gp       ON p.plot_code = gp.plot_code
                                LEFT JOIN TEXTURES tx           ON gp.tex_code = tx.tex_code
                                LEFT JOIN RAISED_BEDS rb        ON p.plot_code = rb.plot_code
                                LEFT JOIN MATERIALS m           ON rb.mat_code = m.mat_code
                WHERE p.plot_code = UPPER(?)
                """, (rs, i) -> new Plot(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getBigDecimal(5), rs.getInt(6), rs.getString(7), rs.getString(8), rs.getBigDecimal(9),
                rs.getString(10), rs.getString(11), rs.getBigDecimal(12)), code).stream().findFirst();
    }

    public List<Assignment> assignments(String code) {
        return jdbc.query("""
                SELECT a.assign_code, a.hh_code, h.hh_label, a.start_date, a.end_date, a.remarks, a.rev_no
                FROM ASSIGNMENTS a JOIN HOUSEHOLDS h ON a.hh_code = h.hh_code
                WHERE a.plot_code = UPPER(?)
                ORDER BY a.start_date DESC, a.assign_code ASC
                """, (rs, i) -> new Assignment(rs.getString(1), rs.getString(2), rs.getString(3),
                toLocal(rs.getDate(4)), toLocal(rs.getDate(5)), rs.getString(6), rs.getInt(7)), code);
    }

    public List<Repair> repairs(String code) {
        return jdbc.query("""
                SELECT repair_code, repair_date, work_desc, cost, rev_no
                FROM BED_REPAIRS
                WHERE plot_code = UPPER(?)
                ORDER BY repair_date DESC, repair_code ASC
                """, (rs, i) -> new Repair(rs.getString(1), toLocal(rs.getDate(2)), rs.getString(3),
                rs.getBigDecimal(4), rs.getInt(5)), code);
    }

    /** Locks the plot row so saves for the same plot run one at a time. */
    public Optional<String> lockType(String code) {
        return jdbc.queryForList("SELECT type_code FROM PLOTS WHERE plot_code = UPPER(?) FOR UPDATE",
                String.class, code).stream().findFirst();
    }

    public BigDecimal activePlantedArea(String code) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(pl.plant_area), 0) AS active_area
                FROM PLANTS pl  JOIN ASSIGNMENTS a  ON pl.assign_code = a.assign_code
                WHERE a.plot_code = UPPER(?)
                AND pl.close_date IS NULL
                """, BigDecimal.class, code);
    }

    public int update(String code, String location, BigDecimal area, int rev) {
        return jdbc.update("""
                UPDATE PLOTS
                SET plot_location = ?, plot_area = ?, rev_no = rev_no + 1
                WHERE plot_code = UPPER(?) AND rev_no = ?
                """, location, area, code, rev);
    }

    public void updateGround(String code, String texCode, BigDecimal ph) {
        jdbc.update("UPDATE GROUND_PLOTS SET tex_code = ?, ph_level = ?, rev_no = rev_no + 1 WHERE plot_code = UPPER(?)",
                texCode, decimal(ph), code);
    }

    public void updateRaised(String code, String matCode, BigDecimal height) {
        jdbc.update("UPDATE RAISED_BEDS SET mat_code = ?, bed_height = ?, rev_no = rev_no + 1 WHERE plot_code = UPPER(?)",
                matCode, height, code);
    }

    public int dependencies(String code) {
        Integer n = jdbc.queryForObject("""
                SELECT (SELECT COUNT(*) FROM ASSIGNMENTS WHERE plot_code = UPPER(?)) +
                       (SELECT COUNT(*) FROM BED_REPAIRS WHERE plot_code = UPPER(?)) AS total_dep
                """, Integer.class, code, code);
        return n == null ? 0 : n;
    }

    public int delete(String code) {
        jdbc.update("DELETE FROM GROUND_PLOTS WHERE plot_code = UPPER(?)", code);
        jdbc.update("DELETE FROM RAISED_BEDS WHERE plot_code = UPPER(?)", code);
        return jdbc.update("DELETE FROM PLOTS WHERE plot_code = UPPER(?)", code);
    }

    public boolean textureExists(String code) {
        return !jdbc.queryForList("SELECT 1 FROM TEXTURES WHERE tex_code = ?", code).isEmpty();
    }

    public boolean materialExists(String code) {
        return !jdbc.queryForList("SELECT 1 FROM MATERIALS WHERE mat_code = ?", code).isEmpty();
    }

    private static SqlParameterValue decimal(BigDecimal value) {
        return new SqlParameterValue(Types.DECIMAL, value);
    }

    private static LocalDate toLocal(Date d) {
        return d == null ? null : d.toLocalDate();
    }
}
