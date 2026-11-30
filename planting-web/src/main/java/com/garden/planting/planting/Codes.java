package com.garden.planting.planting;

/** Small helpers for the text filters and identifiers users type in. */
final class Codes {

    private Codes() {
    }

    static String blankToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /** Blank or "All" both remove a restriction, as the spec asks for report and search menus. */
    static String allToNull(String s) {
        String t = blankToNull(s);
        return t == null || t.equalsIgnoreCase("ALL") ? null : t;
    }

    static String upper(String s) {
        return s == null ? null : s.trim().toUpperCase();
    }

    static String normalize(String code) {
        String t = blankToNull(code);
        return t == null ? "" : t.toUpperCase();
    }
}
