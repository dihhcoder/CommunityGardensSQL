package com.garden.planting.assignment;

import java.sql.Date;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.stereotype.Repository;

/** Assignment CRUD SQL (Member 2), same statements as crud.AssignmentCRUD in the console app. */
@Repository
public class AllocationRepository {

    public record Row(String assignCode, String householdCode, String householdLabel, String plotCode,
                      LocalDate startDate, LocalDate endDate) {
    }

    public record Allocation(String assignCode, String householdCode, String householdLabel, String plotCode,
                             LocalDate startDate, LocalDate endDate, String remarks, int revNo) {
    }

    public record HouseholdChoice(String code, String label) {
    }

    private final JdbcTemplate jdbc;

    public AllocationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int overlaps(String plot, LocalDate start, LocalDate end) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) AS date_overlap
                FROM ASSIGNMENTS
                WHERE plot_code = UPPER(?)
                AND start_date <= COALESCE(?, '9999-12-31')
                AND COALESCE(end_date, '9999-12-31') >= ?
                """, Integer.class, plot, date(end), Date.valueOf(start));
        return n == null ? 0 : n;
    }

    public void insert(String code, String household, String plot, LocalDate start, LocalDate end, String remarks) {
        jdbc.update("""
                INSERT INTO ASSIGNMENTS (assign_code, hh_code, plot_code, start_date, end_date, remarks, rev_no)
                VALUES (?, ?, ?, ?, ?, ?, 1)
                """, code, household, plot, Date.valueOf(start), date(end), remarks);
    }

    public List<Row> search(String assignCode, String householdLabel, String plotCode, LocalDate from, LocalDate to) {
        return jdbc.query("""
                SELECT a.assign_code, a.hh_code, h.hh_label, a.plot_code, a.start_date, a.end_date
                FROM ASSIGNMENTS a  JOIN HOUSEHOLDS h ON a.hh_code = h.hh_code
                WHERE (? IS NULL OR a.assign_code = UPPER(?))
                AND (? IS NULL OR LOWER(h.hh_label) LIKE LOWER(CONCAT('%', ?, '%')))
                AND (? IS NULL OR a.plot_code = UPPER(?))
                AND (? IS NULL OR a.start_date >= ?)
                AND (? IS NULL OR a.start_date <= ?)
                ORDER BY a.start_date DESC, a.assign_code ASC
                """, (rs, i) -> new Row(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                toLocal(rs.getDate(5)), toLocal(rs.getDate(6))),
                assignCode, assignCode, householdLabel, householdLabel, plotCode, plotCode,
                date(from), date(from), date(to), date(to));
    }

    public Optional<Allocation> load(String code) {
        return jdbc.query("""
                SELECT  a.assign_code, a.hh_code, h.hh_label, a.plot_code,
                        a.start_date, a.end_date, a.remarks, a.rev_no
                FROM ASSIGNMENTS a   JOIN HOUSEHOLDS h ON a.hh_code = h.hh_code
                WHERE a.assign_code = UPPER(?)
                """, (rs, i) -> new Allocation(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                toLocal(rs.getDate(5)), toLocal(rs.getDate(6)), rs.getString(7), rs.getInt(8)), code)
                .stream().findFirst();
    }

    public List<HouseholdChoice> households() {
        return jdbc.query("SELECT hh_code, hh_label FROM HOUSEHOLDS ORDER BY hh_label ASC, hh_code ASC",
                (rs, i) -> new HouseholdChoice(rs.getString(1), rs.getString(2)));
    }

    public boolean householdExists(String code) {
        return !jdbc.queryForList("SELECT 1 FROM HOUSEHOLDS WHERE hh_code = ?", code).isEmpty();
    }

    /** Locks the plot row so assignment saves for the same plot run one at a time. */
    public boolean lockPlot(String code) {
        return !jdbc.queryForList("SELECT 1 FROM PLOTS WHERE plot_code = UPPER(?) FOR UPDATE", code).isEmpty();
    }

    public int release(String code, LocalDate end, String remarks, int rev) {
        return jdbc.update("""
                UPDATE ASSIGNMENTS
                SET end_date = ?, remarks = ?, rev_no = rev_no + 1
                WHERE assign_code = UPPER(?)
                AND rev_no = ?
                AND ? > start_date
                AND NOT EXISTS (SELECT 1
                                FROM PLANTS
                                WHERE assign_code = UPPER(?)
                                AND (close_date IS NULL OR close_date > ?))
                """, Date.valueOf(end), remarks, code, rev, Date.valueOf(end), code, Date.valueOf(end));
    }

    public boolean overlapsOther(String plot, String code, LocalDate start, LocalDate end) {
        return !jdbc.queryForList("""
                SELECT 1
                FROM ASSIGNMENTS
                WHERE plot_code = UPPER(?)
                AND assign_code <> UPPER(?)
                AND start_date <= COALESCE(?, '9999-12-31')
                AND COALESCE(end_date, '9999-12-31') >= ?
                """, plot, code, date(end), Date.valueOf(start)).isEmpty();
    }

    public boolean plantsOutside(String code, LocalDate start, LocalDate end) {
        return !jdbc.queryForList("""
                SELECT 1
                FROM PLANTS
                WHERE UPPER(assign_code) = ?
                AND (plant_date < ? OR (? IS NOT NULL AND (close_date IS NULL OR close_date > ?)))
                """, code, Date.valueOf(start), date(end), date(end)).isEmpty();
    }

    public int update(String code, LocalDate start, LocalDate end, String remarks, int rev) {
        return jdbc.update("""
                UPDATE ASSIGNMENTS
                SET start_date = ?, end_date = ?, remarks = ?, rev_no = rev_no + 1
                WHERE UPPER(assign_code) = ? AND rev_no = ?
                """, Date.valueOf(start), date(end), remarks, code, rev);
    }

    public int delete(String code) {
        return jdbc.update("""
                DELETE FROM ASSIGNMENTS
                WHERE UPPER(assign_code) = ?
                AND NOT EXISTS (SELECT 1
                                FROM PLANTS
                                WHERE assign_code = UPPER(?))
                """, code, code);
    }

    private static SqlParameterValue date(LocalDate d) {
        return new SqlParameterValue(Types.DATE, d == null ? null : Date.valueOf(d));
    }

    private static LocalDate toLocal(Date d) {
        return d == null ? null : d.toLocalDate();
    }
}
