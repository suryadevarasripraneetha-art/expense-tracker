package com.expensetracker.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvWriterTest {

    @Test
    void plainValuesAreJoinedWithCommas() {
        assertThat(CsvWriter.row(List.of("2026-11-05", "Groceries", "450.00"))).isEqualTo("2026-11-05,Groceries,450.00\r\n");
    }

    @Test
    void commasQuotesAndLineBreaksAreQuoted() {
        assertThat(CsvWriter.field("Rice, dal")).isEqualTo("\"Rice, dal\"");
        assertThat(CsvWriter.field("12\" pizza")).isEqualTo("\"12\"\" pizza\"");
        assertThat(CsvWriter.field("line1\nline2")).isEqualTo("\"line1\nline2\"");
    }

    @ParameterizedTest(name = "{0} is neutralised")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {   // ' is CsvSource's default quote char
            "=1+1|'=1+1",
            "+44 phone|'+44 phone",
            "-discount|'-discount",
            "@SUM(A1)|'@SUM(A1)"
    })
    void formulaInjectionIsNeutralised(String input, String expected) {
        assertThat(CsvWriter.field(input)).isEqualTo(expected);
    }

    @Test
    void dangerousFormulaWithCommaIsBothNeutralisedAndQuoted() {
        assertThat(CsvWriter.field("=HYPERLINK(\"http://evil\",\"click\")"))
                .isEqualTo("\"'=HYPERLINK(\"\"http://evil\"\",\"\"click\"\")\"");
    }

    @Test
    void nullAndEmptyBecomeEmptyCells() {
        assertThat(CsvWriter.field(null)).isEmpty();
        assertThat(CsvWriter.field("")).isEmpty();
    }
}
