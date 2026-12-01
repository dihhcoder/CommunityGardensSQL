package com.garden.planting.repair;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.stereotype.Repository;

/** Raised-bed repair SQL (Member 2), same statements as crud.BedRepairCRUD in the console app. */
@Repository
public class RepairRepository {

    public record Repair(String repairCode, String plotCode, LocalDate repairDate, String workDesc, BigDecimal cost,
                         int revNo) {
    }

    private final JdbcTemplate jdbc;

    public RepairRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Locks the raised bed so the plot must still qualify when the entry is committed. */
    public boolean lockRaisedBed(String plot) {
        return !jdbc.queryForList("SELECT 1 FROM RAISED_BEDS WHERE plot_code = UPPER(?) FOR UPDATE", plot).isEmpty();
    }

    public void insert(String code, String plot, LocalDate date, String desc, BigDecimal cost) {
        jdbc.update("""
                INSERT INTO BED_REPAIRS (repair_code, plot_code, repair_date, work_desc, cost, rev_no)
                VALUES (?, ?, ?, ?, ?, 1)
                """, code, plot, Date.valueOf(date), desc, new SqlParameterValue(Types.DECIMAL, cost));
    }

    public List<Repair> search(String repairCode, String plotCode, LocalDate from, LocalDate to) {
        return jdbc.query("""
                SELECT repair_code, plot_code, repair_date, work_desc, cost, rev_no
                FROM BED_REPAIRS
                WHERE (? IS NULL OR repair_code = UPPER(?))
                AND (? IS NULL OR plot_code = UPPER(?))
                AND (? IS NULL OR repair_date >= ?)
                AND (? IS NULL OR repair_date <= ?)
                ORDER BY repair_date DESC, repair_code ASC
                """, (rs, i) -> repair(rs), repairCode, repairCode, plotCode, plotCode,
                date(from), date(from), date(to), date(to));
    }

    public Optional<Repair> load(String code) {
        return jdbc.query("""
                SELECT repair_code, plot_code, repair_date, work_desc, cost, rev_no
                FROM BED_REPAIRS
                WHERE repair_code = UPPER(?)
                """, (rs, i) -> repair(rs), code).stream().findFirst();
    }

    public int update(String code, LocalDate date, String desc, BigDecimal cost, int rev) {
        return jdbc.update("""
                UPDATE BED_REPAIRS
                SET repair_date = ?, work_desc = ?, cost = ?, rev_no = rev_no + 1
                WHERE repair_code = UPPER(?) AND rev_no = ?
                """, Date.valueOf(date), desc, new SqlParameterValue(Types.DECIMAL, cost), code, rev);
    }

    public int delete(String code) {
        return jdbc.update("DELETE FROM BED_REPAIRS WHERE repair_code = UPPER(?)", code);
    }

    private static Repair repair(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Repair(rs.getString(1), rs.getString(2), rs.getDate(3).toLocalDate(), rs.getString(4),
                rs.getBigDecimal(5), rs.getInt(6));
    }

    private static SqlParameterValue date(LocalDate d) {
        return new SqlParameterValue(Types.DATE, d == null ? null : Date.valueOf(d));
    }
}
