// =====================================================================
// GRP04 - Member 1: Lorenzo Mari: L. Maniego Household Registration, Report 1 (Household Planting
// Participation) and Report 1 (Household Planting Activity by Period).
//
// Config via environment variables: DB_HOST, DB_PORT, DB_USER, DB_PASSWORD, DB_NAME
//
// "Neighborhood" = ZONES table. Every UPDATE/DELETE carries the loaded rev_no
// (optimistic locking). Writes run in one transaction, validated at save time.
// =====================================================================
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;

public class Member1HouseholdsCRUD {

    // ------------------------------------------------------------
    // SECTION: Types and constants
    // ------------------------------------------------------------

    // Custom exception for validation / business-rule failures (shown to the user, then rollback)
    static class Invalid extends Exception {
        Invalid(String m) { super(m); }
    }

    // Immutable snapshot of one household (joined with its neighborhood label) as loaded from the DB
    record Hh(String code, LocalDate reg, String label, String contact, String mobile,
              String address, String zone, String zoneName, int rev) {}

    static final Scanner IN = new Scanner(System.in);                                   // console input
    static final Pattern CODE_RE = Pattern.compile("^[A-Za-z0-9]{1,5}$");               // household / zone code format
    static final Pattern MOBILE_RE = Pattern.compile("^\\+?[0-9][0-9 \\-]{5,22}$");     // optional mobile format

    // Search choices: {menu number, display name, SQL column (null = search all columns)}
    static final String[][] SEARCH = {
        {"1", "Household number", "h.hh_code"}, {"2", "Household label", "h.hh_label"},
        {"3", "Contact name", "h.contact"}, {"4", "Address", "h.address"},
        {"5", "Mobile number", "h.mobile_num"}, {"6", "Any of the above", null}};

    static Connection conn;   // shared database connection

    // ------------------------------------------------------------
    // SECTION: Input helpers
    // ------------------------------------------------------------

    // Prompts until valid; blank is never accepted for required values; enforces max length
    static String ask(String prompt, boolean required, int maxLen) {
        while (true) {
            System.out.print(prompt);
            String v = IN.hasNextLine() ? IN.nextLine().trim() : "0";
            if (v.isEmpty() && required) { System.out.println("  ! This value is required; blank is not accepted."); continue; }
            if (maxLen > 0 && v.length() > maxLen) { System.out.println("  ! Maximum " + maxLen + " characters (you entered " + v.length() + ")."); continue; }
            return v;
        }
    }

    // Prompts for a YYYY-MM-DD date; optionally rejects future dates; allows re-entry on error
    static LocalDate askDate(String prompt, boolean allowFuture) {
        while (true) {
            String v = ask(prompt, true, 0);
            try {
                LocalDate d = LocalDate.parse(v);
                if (!allowFuture && d.isAfter(LocalDate.now())) { System.out.println("  ! The date cannot be in the future."); continue; }
                return d;
            } catch (DateTimeParseException e) {
                System.out.println("  ! Use the format YYYY-MM-DD (e.g. 2026-03-01).");
            }
        }
    }

    // Yes/No confirmation (default is No)
    static boolean confirm(String msg) { return ask(msg + " [y/N]: ", false, 0).equalsIgnoreCase("y"); }

    // Builds a LIKE pattern with wildcard characters in the user text escaped
    static String like(String t) { return "%" + t.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"; }

    // Null-safe string for display
    static String nz(String s) { return s == null ? "" : s; }

    // ------------------------------------------------------------
    // SECTION: Database helpers
    // ------------------------------------------------------------

    // Binds parameters to a prepared statement (LocalDate -> java.sql.Date)
    static void bind(PreparedStatement ps, List<Object> p) throws SQLException {
        for (int i = 0; i < p.size(); i++) {
            Object o = p.get(i);
            if (o instanceof LocalDate d) ps.setDate(i + 1, java.sql.Date.valueOf(d));
            else ps.setObject(i + 1, o);
        }
    }

    // Runs a SELECT and returns every row as an array of strings
    static List<String[]> query(String sql, Object... params) throws SQLException {
        List<String[]> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, Arrays.asList(params));
            try (ResultSet rs = ps.executeQuery()) {
                int n = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    String[] r = new String[n];
                    for (int i = 0; i < n; i++) r[i] = rs.getString(i + 1);
                    out.add(r);
                }
            }
        }
        return out;
    }

    // Runs an INSERT / UPDATE / DELETE and returns the affected row count
    static int update(String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, Arrays.asList(params));
            return ps.executeUpdate();
        }
    }

    // Prints rows as an aligned text table
    static void table(List<String[]> rows, String... headers) {
        if (rows.isEmpty()) return;
        int[] w = new int[headers.length];
        for (int i = 0; i < w.length; i++) {
            w[i] = headers[i].length();
            for (String[] r : rows) w[i] = Math.max(w[i], nz(r[i]).length());
        }
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < w.length; i++) line.append(i > 0 ? " | " : "").append(String.format("%-" + w[i] + "s", headers[i]));
        System.out.println(line);
        System.out.println("-".repeat(line.length()));
        for (String[] r : rows) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < w.length; i++) sb.append(i > 0 ? " | " : "").append(String.format("%-" + w[i] + "s", nz(r[i])));
            System.out.println(sb);
        }
    }

    // Unit of work that may throw (used with tx)
    interface Work { void run() throws Exception; }

    // Runs a unit of work as one transaction; commits on success, rolls back on any failure
    static void tx(Work w) {
        try {
            conn.setAutoCommit(false);
            w.run();
            conn.commit();
        } catch (Invalid e) {
            rollback();
            System.out.println("  ! Not saved: " + e.getMessage());
        } catch (Exception e) {
            rollback();
            System.out.println("  ! Database error: " + e.getMessage());
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    // Safe rollback (ignores secondary errors)
    static void rollback() { try { conn.rollback(); } catch (SQLException ignored) {} }

    // ------------------------------------------------------------
    // SECTION: Search and load
    // ------------------------------------------------------------

    // Shows the search choices (number -> field) and returns {choice, search text}
    static String[] chooseSearch() {
        System.out.println("Search by:");
        for (String[] s : SEARCH) System.out.println("  " + s[0] + " = " + s[1]);
        while (true) {
            String k = ask("Choice (1-6, blank = no filter): ", false, 0);
            if (k.isEmpty()) return new String[]{"6", ""};
            for (String[] s : SEARCH)
                if (s[0].equals(k)) return new String[]{k, ask("Search text: ", false, 0)};
            System.out.println("  ! Invalid choice. Enter a number from 1 to 6 (shown above).");
        }
    }

    // Searches households by the chosen field; ordered by label, then household number
    static List<String[]> searchHouseholds(String key, String term) throws SQLException {
        String sql = "SELECT h.hh_code, h.hh_label, h.contact, h.mobile_num, h.address, "
                   + "CONCAT(z.zone_code,' - ',z.zone_name) FROM HOUSEHOLDS h "
                   + "JOIN ZONES z ON z.zone_code = h.zone_code";
        List<Object> p = new ArrayList<>();
        if (!term.isEmpty()) {
            String col = null;
            for (String[] s : SEARCH) if (s[0].equals(key)) col = s[2];
            if (col != null) { sql += " WHERE " + col + " LIKE ?"; p.add(like(term)); }
            else {
                // "Any of the above": search all five columns
                sql += " WHERE h.hh_code LIKE ? OR h.hh_label LIKE ? OR h.contact LIKE ? OR h.address LIKE ? OR h.mobile_num LIKE ?";
                for (int i = 0; i < 5; i++) p.add(like(term));
            }
        }
        sql += " ORDER BY h.hh_label, h.hh_code";
        return query(sql, p.toArray());
    }

    // Lists matches and lets the user select one by household number
    static String pickHousehold(List<String[]> rows) {
        if (rows.isEmpty()) { System.out.println("No matching households were found."); return null; }
        table(rows, "Number", "Label", "Contact", "Mobile", "Address", "Neighborhood");
        Set<String> valid = new HashSet<>();
        for (String[] r : rows) valid.add(r[0].toUpperCase());
        while (true) {
            String c = ask("Enter household number to select (blank = cancel): ", false, 0).toUpperCase();
            if (c.isEmpty()) return null;
            if (valid.contains(c)) return c;
            System.out.println("  ! That number is not in the list above.");
        }
    }

    // Loads one household (with neighborhood label and revision number) by code
    static Hh load(String code) throws SQLException {
        List<String[]> r = query("SELECT h.hh_code, h.reg_date, h.hh_label, h.contact, h.mobile_num, h.address, "
            + "h.zone_code, z.zone_name, h.rev_no FROM HOUSEHOLDS h JOIN ZONES z ON z.zone_code=h.zone_code "
            + "WHERE h.hh_code=?", code);
        if (r.isEmpty()) return null;
        String[] x = r.get(0);
        return new Hh(x[0], LocalDate.parse(x[1]), x[2], x[3], x[4], x[5], x[6], x[7], Integer.parseInt(x[8]));
    }

    // Prints all saved values and the assignment history of a household
    static void show(Hh h) throws SQLException {
        System.out.println("\nHousehold number : " + h.code()
            + "\nRegistration date: " + h.reg()
            + "\nLabel            : " + h.label()
            + "\nContact          : " + h.contact()
            + "\nMobile           : " + (h.mobile() == null ? "(not available)" : h.mobile())
            + "\nAddress          : " + h.address()
            + "\nNeighborhood     : " + h.zone() + " - " + h.zoneName()
            + "\nRevision         : " + h.rev());
        List<String[]> hist = query("SELECT a.assign_code, a.plot_code, p.plot_location, a.start_date, a.end_date, a.remarks "
            + "FROM ASSIGNMENTS a JOIN PLOTS p ON p.plot_code=a.plot_code WHERE a.hh_code=? "
            + "ORDER BY a.start_date, a.assign_code", h.code());
        System.out.println("\nAssignment history:");
        if (hist.isEmpty()) System.out.println("  (no assignments recorded)");
        else table(hist, "Assign", "Plot", "Location", "Start", "End", "Remarks");
    }

    // Action to run on a selected household (edit or delete)
    interface Action { void run(Hh h) throws Exception; }

    // READ: search, select, display; then optionally run an action (update / delete) on the selection
    static void searchAndLoad(Action action) throws SQLException {
        String[] s = chooseSearch();
        String code = pickHousehold(searchHouseholds(s[0], s[1]));
        if (code == null) return;
        Hh h = load(code);
        show(h);
        if (action != null) {
            try { action.run(h); } catch (SQLException e) { throw e; } catch (Exception e) { System.out.println("  ! " + e.getMessage()); }
        }
    }

    // SECTION: CREATE - register a new household
    static void create() throws SQLException {
        System.out.println("\n-- New household registration --\nStep 1: search for possible existing registrations.");

        // Step 1: pre-registration search to spot possible existing registrations
        String[] s = chooseSearch();
        if (!s[1].isEmpty()) {
            List<String[]> rows = searchHouseholds(s[0], s[1]);
            if (rows.isEmpty()) System.out.println("No matching households found.");
            else {
                System.out.println("Possible existing registrations:");
                List<String[]> v = new ArrayList<>();
                for (String[] r : rows) v.add(new String[]{r[0], r[1], r[2], r[4]});
                table(v, "Number", "Label", "Contact", "Address");
                if (!confirm("Review done. Continue creating a NEW household?")) return;
            }
        }

        // Step 2: collect required input
        String code = ask("Issued household number (max 5 chars): ", true, 5).toUpperCase();
        LocalDate reg = askDate("Registration date (YYYY-MM-DD, not future): ", false);
        String label = ask("Household label: ", true, 100);
        String contact = ask("Contact name: ", true, 100);

        // Similar-name review prompt (not an automatic duplicate finding)
        List<String[]> sim = query("SELECT hh_code, hh_label, contact, address FROM HOUSEHOLDS "
            + "WHERE contact LIKE ? OR SOUNDEX(contact)=SOUNDEX(?) OR hh_label LIKE ? OR SOUNDEX(hh_label)=SOUNDEX(?)",
            like(contact), contact, like(label), label);
        if (!sim.isEmpty()) {
            System.out.println("Similar existing names were found (review only):");
            table(sim, "Number", "Label", "Contact", "Address");
            if (!confirm("Is this still a different household? Continue?")) return;
        }

        // Optional mobile number (blank = not available)
        String mobile;
        while (true) {
            mobile = ask("Mobile number (optional, blank = not available): ", false, 24);
            if (mobile.isEmpty() || MOBILE_RE.matcher(mobile).matches()) break;
            System.out.println("  ! Mobile may contain digits, spaces, '-' and an optional leading '+'.");
        }
        String address = ask("Address: ", true, 100);

        // Neighborhood code and its matching label
        System.out.println("Existing neighborhoods:");
        table(query("SELECT zone_code, zone_name FROM ZONES ORDER BY zone_code"), "Code", "Label");
        String zcode = ask("Neighborhood code: ", true, 5).toUpperCase();
        String zlabel = ask("Matching neighborhood label: ", true, 100);

        // Step 3: save-time validation and insert, all in one transaction
        final String fMobile = mobile.isEmpty() ? null : mobile;
        tx(() -> {
            if (!CODE_RE.matcher(code).matches()) throw new Invalid("Household number must be 1-5 letters/digits.");
            if (!CODE_RE.matcher(zcode).matches()) throw new Invalid("Neighborhood code must be 1-5 letters/digits.");
            if (reg.isAfter(LocalDate.now())) throw new Invalid("Registration date cannot be in the future.");

            // Duplicate household number check (locked row read)
            if (!query("SELECT 1 FROM HOUSEHOLDS WHERE hh_code=? FOR UPDATE", code).isEmpty())
                throw new Invalid("Household number " + code + " already exists.");

            // Neighborhood: existing code must keep its current label; new code is created after confirmation
            List<String[]> z = query("SELECT zone_name FROM ZONES WHERE zone_code=? FOR UPDATE", zcode);
            if (!z.isEmpty()) {
                if (!z.get(0)[0].equals(zlabel))
                    throw new Invalid("Neighborhood code " + zcode + " is already in use with the label '" + z.get(0)[0]
                        + "'. Use that label, or correct it via menu option 6.");
            } else {
                List<String[]> d = query("SELECT zone_code FROM ZONES WHERE zone_name=?", zlabel);
                if (!d.isEmpty()) throw new Invalid("The label '" + zlabel + "' already belongs to code " + d.get(0)[0] + ".");
                if (!confirm("Neighborhood " + zcode + " does not exist. Create it as '" + zlabel + "'?"))
                    throw new Invalid("Cancelled; neighborhood not created.");
                update("INSERT INTO ZONES (zone_code, zone_name) VALUES (?,?)", zcode, zlabel);
            }

            // Insert the household
            update("INSERT INTO HOUSEHOLDS (hh_code, reg_date, hh_label, contact, mobile_num, address, zone_code) "
                 + "VALUES (?,?,?,?,?,?,?)", code, reg, label, contact, fMobile, address, zcode);
            System.out.println("Household " + code + " registered.");
        });
    }

    // SECTION: UPDATE - communication details (household number is protected)
    static void edit(Hh h) {
        System.out.println("\nEdit communication details (blank = keep current; '-' = clear mobile).");

        // Collect new values (blank keeps the current value)
        String c = ask("Contact [" + h.contact() + "]: ", false, 100);
        String contact = c.isEmpty() ? h.contact() : c;
        String mobile;
        while (true) {
            String m = ask("Mobile [" + nz(h.mobile()) + "]: ", false, 24);
            if (m.isEmpty()) { mobile = h.mobile(); break; }
            if (m.equals("-")) { mobile = null; break; }
            if (MOBILE_RE.matcher(m).matches()) { mobile = m; break; }
            System.out.println("  ! Invalid mobile format.");
        }
        String a = ask("Address [" + h.address() + "]: ", false, 100);
        String address = a.isEmpty() ? h.address() : a;

        // Nothing changed -> nothing to save
        if (contact.equals(h.contact()) && Objects.equals(mobile, h.mobile()) && address.equals(h.address())) {
            System.out.println("No changes."); return;
        }
        if (!confirm("Save changes?")) return;

        // Save with revision check (optimistic locking) and revision increment
        final String fMobile = mobile;
        tx(() -> {
            int n = update("UPDATE HOUSEHOLDS SET contact=?, mobile_num=?, address=?, rev_no=rev_no+1 "
                         + "WHERE hh_code=? AND rev_no=?", contact, fMobile, address, h.code(), h.rev());
            if (n != 1) throw new Invalid("Record was changed or removed by someone else. Reload it and try again.");
            System.out.println("Updated (contact replaced on the same household; no new household).");
        });
    }

    // SECTION: Neighborhood label correction (coordinated validation)
    static void correctZone() throws SQLException {
        // Show neighborhoods with how many households share each label
        List<String[]> zs = query("SELECT z.zone_code, z.zone_name, COUNT(h.hh_code), z.rev_no FROM ZONES z "
            + "LEFT JOIN HOUSEHOLDS h ON h.zone_code=z.zone_code GROUP BY z.zone_code, z.zone_name, z.rev_no ORDER BY z.zone_code");
        List<String[]> v = new ArrayList<>();
        for (String[] z : zs) v.add(new String[]{z[0], z[1], z[2]});
        table(v, "Code", "Label", "Households using it");

        String code = ask("Neighborhood code to correct (blank = cancel): ", false, 0).toUpperCase();
        if (code.isEmpty()) return;
        String[] z = zs.stream().filter(x -> x[0].equals(code)).findFirst().orElse(null);
        if (z == null) { System.out.println("  ! Unknown neighborhood code."); return; }
        String nl = ask("New label for " + code + " (currently '" + z[1] + "'): ", true, 100);

        tx(() -> {
            // Reject a label already used by another neighborhood
            List<String[]> d = query("SELECT zone_code FROM ZONES WHERE zone_name=? AND zone_code<>?", nl, code);
            if (!d.isEmpty()) throw new Invalid("Label already used by neighborhood " + d.get(0)[0] + ".");
            if (!confirm("This changes the label for ALL " + z[2] + " household(s) in " + code + ". Proceed?"))
                throw new Invalid("Cancelled.");
            // Single update keeps every household's label consistent; revision check protects against stale data
            int n = update("UPDATE ZONES SET zone_name=?, rev_no=rev_no+1 WHERE zone_code=? AND rev_no=?",
                           nl, code, Integer.parseInt(z[3]));
            if (n != 1) throw new Invalid("Neighborhood changed by someone else. Reload and retry.");
            System.out.println("Label corrected; all households now show the same label.");
        });
    }

    // SECTION: DELETE - erroneous, unreferenced registration only
    static void delete(Hh h) throws SQLException {
        // Block if any assignment refers to the household
        if (!query("SELECT 1 FROM ASSIGNMENTS WHERE hh_code=? LIMIT 1", h.code()).isEmpty()) {
            System.out.println("  ! Deletion blocked: assignments refer to this household."); return;
        }
        // Explicit confirmation: user must retype the household number
        if (!ask("Type the household number (" + h.code() + ") to confirm deletion: ", false, 0).equalsIgnoreCase(h.code())) {
            System.out.println("Deletion cancelled."); return;
        }
        tx(() -> {
            // Re-check inside the transaction, then delete with revision check
            if (!query("SELECT 1 FROM ASSIGNMENTS WHERE hh_code=? FOR UPDATE", h.code()).isEmpty())
                throw new Invalid("An assignment now refers to this household.");
            if (update("DELETE FROM HOUSEHOLDS WHERE hh_code=? AND rev_no=?", h.code(), h.rev()) != 1)
                throw new Invalid("Record changed or already removed. Reload and retry.");
            System.out.println("Household deleted.");
        });
    }

    // SECTION: REPORT 1 - Household Planting Participation

    static void report1() throws SQLException {
        System.out.println("\n-- Report 1: Household Planting Participation --");
        String[] s = chooseSearch();
        List<String[]> rows = searchHouseholds(s[0], s[1]);   // ordered by label, then number
        if (rows.isEmpty()) { System.out.println("No households match the selected search."); return; }
        table(rows, "Number", "Label", "Contact", "Mobile", "Address", "Neighborhood");

        // Optionally drill into one household (details + assignment history)
        String c = ask("Enter a household number to review details (blank = back): ", false, 0).toUpperCase();
        if (c.isEmpty()) return;
        if (rows.stream().anyMatch(r -> r[0].equalsIgnoreCase(c))) show(load(c));
        else System.out.println("  ! Not in the list.");
    }

    // SECTION: REPORT 2 - Household Planting Activity by Period
    static void report2() throws SQLException {
        System.out.println("\n-- Report 2: Household Planting Activity by Period --");

        // Inclusive period; end date must not precede start date
        LocalDate start = askDate("Start date (YYYY-MM-DD): ", true), end;
        while (true) {
            end = askDate("End date   (YYYY-MM-DD): ", true);
            if (!end.isBefore(start)) break;
            System.out.println("  ! End date must be on or after the start date.");
        }

        // Optional filters (blank = no restriction)
        String hh = ask("Household number filter (blank = all): ", false, 0).toUpperCase();
        String label = ask("Household label filter (blank = all): ", false, 0);
        String zone = ask("Neighborhood code (blank = all): ", false, 0).toUpperCase();
        int min;
        while (true) {
            String m = ask("Minimum batch count (>= 0, blank = 0): ", false, 0);
            if (m.isEmpty()) { min = 0; break; }
            if (m.matches("\\d{1,9}")) { min = Integer.parseInt(m); break; }
            System.out.println("  ! Enter a whole number of 0 or more.");
        }

        // LEFT JOINs keep households with no qualifying planting; distinct plots count only qualifying batches
        StringBuilder sql = new StringBuilder(
            "SELECT h.hh_code, h.hh_label, h.contact, COUNT(p.plant_code) AS batches, "
          + "COUNT(DISTINCT CASE WHEN p.plant_code IS NOT NULL THEN a.plot_code END) AS plots "
          + "FROM HOUSEHOLDS h LEFT JOIN ASSIGNMENTS a ON a.hh_code=h.hh_code "
          + "LEFT JOIN PLANTS p ON p.assign_code=a.assign_code AND p.plant_date BETWEEN ? AND ? "
          + "WHERE h.reg_date <= ?");
        List<Object> p = new ArrayList<>(List.of(start, end, end));
        if (!hh.isEmpty()) { sql.append(" AND h.hh_code=?"); p.add(hh); }
        if (!label.isEmpty()) { sql.append(" AND h.hh_label LIKE ?"); p.add(like(label)); }
        if (!zone.isEmpty()) { sql.append(" AND h.zone_code=?"); p.add(zone); }
        // HAVING applies the minimum batch count; order by batches (high to low), then household number
        sql.append(" GROUP BY h.hh_code, h.hh_label, h.contact HAVING COUNT(p.plant_code) >= ? "
                 + "ORDER BY batches DESC, h.hh_code");
        p.add(min);

        // Run and print
        List<String[]> rows = query(sql.toString(), p.toArray());
        System.out.println("\nPlanting activity " + start + " to " + end + " (inclusive)");
        if (rows.isEmpty()) { System.out.println("No households match the selected criteria."); return; }
        table(rows, "Number", "Label", "Current contact", "Batches", "Distinct plots");
        System.out.println("\nNote: 0 batches = no planting entries dated in this period; the household "
            + "may still be cultivating a batch planted earlier.");
    }

    // SECTION: Main menu and program entry point
    public static void main(String[] args) {
        // Connect using environment variables (with defaults)
        String host = env("DB_HOST", "localhost"), port = env("DB_PORT", "3306"), db = env("DB_NAME", "G04_V01");
        String url = "jdbc:mysql://" + host + ":" + port + "/" + db + "?useSSL=false&allowPublicKeyRetrieval=true";
        try {
            conn = DriverManager.getConnection(url, env("DB_USER", "root"), env("DB_PASSWORD", ""));
        } catch (SQLException e) {
            System.out.println("Cannot connect to database: " + e.getMessage());
            return;
        }

        // Menu loop: invalid choices are explained and re-entered
        while (true) {
            System.out.println("\n=== Household Registration (Member 1) ===\n"
                + " 1. Register new household\n 2. Search / load household\n 3. Update contact details\n"
                + " 4. Delete erroneous household\n 5. Report 1 - Household Planting Participation\n"
                + " 6. Correct a neighborhood label\n 7. Report 2 - Household Planting Activity by Period\n 0. Exit");
            String c = ask("Choice: ", false, 0);
            try {
                switch (c) {
                    case "0" -> { conn.close(); return; }                       // Exit
                    case "1" -> create();                                       // Create
                    case "2" -> searchAndLoad(null);                            // Read
                    case "3" -> searchAndLoad(Member1HouseholdsCRUD::edit);              // Update
                    case "4" -> searchAndLoad(Member1HouseholdsCRUD::delete);            // Delete
                    case "5" -> report1();                                      // Report 1
                    case "6" -> correctZone();                                  // Neighborhood label correction
                    case "7" -> report2();                                      // Report 2
                    default -> System.out.println("  ! Invalid choice. Enter one of the numbers shown in the menu.");
                }
            } catch (SQLException e) {
                rollback();
                System.out.println("  ! Database error: " + e.getMessage());
            }
        }
    }

    // Reads an environment variable with a default value
    static String env(String k, String d) { String v = System.getenv(k); return v == null ? d : v; }
}
