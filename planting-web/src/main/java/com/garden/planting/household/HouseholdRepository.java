package com.garden.planting.household;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Household SQL, same statements as crud.Member1HouseholdsCRUD in the console app. */
@Repository
public class HouseholdRepository {

    /** Search choices: key, display name, SQL column (null = search all columns). */
    public enum SearchField {
        NUMBER("Household number", "h.hh_code"),
        LABEL("Household label", "h.hh_label"),
        CONTACT("Contact name", "h.contact"),
        ADDRESS("Address", "h.address"),
        MOBILE("Mobile number", "h.mobile_num"),
        ANY("Any of the above", null);

        final String label;
        final String column;

        SearchField(String label, String column) {
            this.label = label;
            this.column = column;
        }

        public String label() {
            return label;
        }
    }

    public record Row(String code, String label, String contact, String mobile, String address,
                      String zone, String zoneName) {
    }

    public record Household(String code, LocalDate registered, String label, String contact, String mobile,
                            String address, String zone, String zoneName, int revNo) {
    }

    public record Assignment(String assignCode, String plotCode, String plotLocation, LocalDate startDate,
                             LocalDate endDate, String remarks) {
    }

    public record Similar(String code, String label, String contact, String address) {
    }

    public record Zone(String code, String name, int households, int revNo) {
    }

    private final JdbcTemplate jdbc;

    public HouseholdRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Searches households by the chosen field; ordered by label, then household number
    public List<Row> search(SearchField field, String term) {
        String sql = "SELECT h.hh_code, h.hh_label, h.contact, h.mobile_num, h.address, z.zone_code, z.zone_name "
                   + "FROM HOUSEHOLDS h JOIN ZONES z ON z.zone_code = h.zone_code";
        List<Object> p = new ArrayList<>();
        if (!term.isEmpty()) {
            if (field.column != null) {
                sql += " WHERE " + field.column + " LIKE ?";
                p.add(like(term));
            } else {
                // "Any of the above": search all five columns
                sql += " WHERE h.hh_code LIKE ? OR h.hh_label LIKE ? OR h.contact LIKE ? OR h.address LIKE ?"
                     + " OR h.mobile_num LIKE ?";
                for (int i = 0; i < 5; i++) {
                    p.add(like(term));
                }
            }
        }
        sql += " ORDER BY h.hh_label, h.hh_code";
        return jdbc.query(sql, (rs, i) -> new Row(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7)), p.toArray());
    }

    public Optional<Household> load(String code) {
        return jdbc.query("SELECT h.hh_code, h.reg_date, h.hh_label, h.contact, h.mobile_num, h.address, "
                + "h.zone_code, z.zone_name, h.rev_no FROM HOUSEHOLDS h JOIN ZONES z ON z.zone_code=h.zone_code "
                + "WHERE h.hh_code=?", HouseholdRepository::household, code).stream().findFirst();
    }

    public List<Assignment> history(String code) {
        return jdbc.query("SELECT a.assign_code, a.plot_code, p.plot_location, a.start_date, a.end_date, a.remarks "
                + "FROM ASSIGNMENTS a JOIN PLOTS p ON p.plot_code=a.plot_code WHERE a.hh_code=? "
                + "ORDER BY a.start_date, a.assign_code",
                (rs, i) -> new Assignment(rs.getString(1), rs.getString(2), rs.getString(3),
                        toLocal(rs.getDate(4)), toLocal(rs.getDate(5)), rs.getString(6)), code);
    }

    // Similar-name review prompt (not an automatic duplicate finding)
    public List<Similar> similar(String label, String contact) {
        return jdbc.query("SELECT hh_code, hh_label, contact, address FROM HOUSEHOLDS "
                + "WHERE contact LIKE ? OR SOUNDEX(contact)=SOUNDEX(?) OR hh_label LIKE ? OR SOUNDEX(hh_label)=SOUNDEX(?)",
                (rs, i) -> new Similar(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)),
                like(contact), contact, like(label), label);
    }

    // Duplicate household number check (locked row read)
    public boolean lockExisting(String code) {
        return !jdbc.queryForList("SELECT 1 FROM HOUSEHOLDS WHERE hh_code=? FOR UPDATE", code).isEmpty();
    }

    public Optional<String> lockZoneName(String zoneCode) {
        return jdbc.queryForList("SELECT zone_name FROM ZONES WHERE zone_code=? FOR UPDATE", String.class, zoneCode)
                .stream().findFirst();
    }

    public Optional<String> zoneWithName(String name) {
        return jdbc.queryForList("SELECT zone_code FROM ZONES WHERE zone_name=?", String.class, name)
                .stream().findFirst();
    }

    public Optional<String> otherZoneWithName(String name, String code) {
        return jdbc.queryForList("SELECT zone_code FROM ZONES WHERE zone_name=? AND zone_code<>?",
                String.class, name, code).stream().findFirst();
    }

    public void insertZone(String code, String name) {
        jdbc.update("INSERT INTO ZONES (zone_code, zone_name) VALUES (?,?)", code, name);
    }

    public void insert(String code, LocalDate reg, String label, String contact, String mobile, String address,
                       String zone) {
        jdbc.update("INSERT INTO HOUSEHOLDS (hh_code, reg_date, hh_label, contact, mobile_num, address, zone_code) "
                + "VALUES (?,?,?,?,?,?,?)", code, Date.valueOf(reg), label, contact, mobile, address, zone);
    }

    public int updateContact(String code, String contact, String mobile, String address, int rev) {
        return jdbc.update("UPDATE HOUSEHOLDS SET contact=?, mobile_num=?, address=?, rev_no=rev_no+1 "
                + "WHERE hh_code=? AND rev_no=?", contact, mobile, address, code, rev);
    }

    public boolean hasAssignments(String code) {
        return !jdbc.queryForList("SELECT 1 FROM ASSIGNMENTS WHERE hh_code=? FOR UPDATE", code).isEmpty();
    }

    public int delete(String code, int rev) {
        return jdbc.update("DELETE FROM HOUSEHOLDS WHERE hh_code=? AND rev_no=?", code, rev);
    }

    // Neighborhoods with how many households share each label
    public List<Zone> zones() {
        return jdbc.query("SELECT z.zone_code, z.zone_name, COUNT(h.hh_code), z.rev_no FROM ZONES z "
                + "LEFT JOIN HOUSEHOLDS h ON h.zone_code=z.zone_code GROUP BY z.zone_code, z.zone_name, z.rev_no "
                + "ORDER BY z.zone_code",
                (rs, i) -> new Zone(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4)));
    }

    public int renameZone(String code, String name, int rev) {
        return jdbc.update("UPDATE ZONES SET zone_name=?, rev_no=rev_no+1 WHERE zone_code=? AND rev_no=?",
                name, code, rev);
    }

    // Builds a LIKE pattern with wildcard characters in the user text escaped
    static String like(String t) {
        return "%" + t.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    private static Household household(ResultSet rs, int i) throws SQLException {
        return new Household(rs.getString(1), toLocal(rs.getDate(2)), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8), rs.getInt(9));
    }

    private static LocalDate toLocal(Date d) {
        return d == null ? null : d.toLocalDate();
    }
}
