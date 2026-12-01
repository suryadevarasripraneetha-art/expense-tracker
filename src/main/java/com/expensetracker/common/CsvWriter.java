package com.expensetracker.common;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Minimal, safe CSV building (RFC 4180).
 * <ul>
 *   <li>Fields with a comma, quote or line break are wrapped in quotes; quotes are doubled.</li>
 *   <li><b>CSV / formula injection:</b> Excel runs a cell starting with = + - @ (or tab/CR) as a
 *       formula, e.g. {@code =HYPERLINK("http://evil",...)}. Such text values get a leading
 *       apostrophe so they're shown as plain text.</li>
 * </ul>
 */
public final class CsvWriter {

    /** Byte-order mark: tells Excel the file is UTF-8 (otherwise non-ASCII text is garbled). */
    public static final String UTF8_BOM = "﻿";

    private CsvWriter() {
    }

    public static String row(List<String> fields) {
        return fields.stream().map(CsvWriter::field).collect(Collectors.joining(",")) + "\r\n";
    }

    /** A text cell: neutralised against formulas, then quoted if needed. */
    public static String field(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String safe = startsLikeFormula(value) ? "'" + value : value;
        boolean needsQuotes = safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r");
        return needsQuotes ? "\"" + safe.replace("\"", "\"\"") + "\"" : safe;
    }

    private static boolean startsLikeFormula(String value) {
        char first = value.charAt(0);
        return first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r';
    }
}
