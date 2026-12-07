package com.projecterp.ponto.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextUtilsTest {
    @Test
    void separatorOnlyBetweenItems() {
        StringBuilder sb = new StringBuilder(">");
        assertSame(sb, TextUtils.appendJoined(sb, List.of("a", "b", "c"), ", ", StringBuilder::append));
        assertEquals(">a, b, c", sb.toString());
        assertEquals(
                "a/b/c",
                TextUtils.appendJoined(new StringBuilder(), List.of("a", "b", "c"), '/', StringBuilder::append)
                        .toString());
    }

    @Test
    void singleAndEmptyLists() {
        assertEquals(
                "x",
                TextUtils.appendJoined(new StringBuilder(), List.of("x"), ";", StringBuilder::append)
                        .toString());
        assertEquals(
                "",
                TextUtils.appendJoined(new StringBuilder(), List.of(), ';', StringBuilder::append)
                        .toString());
    }

    @Test
    void nestedJoinBuildsCsv() {
        List<List<Object>> rows = List.of(List.of("a", 1), List.of("b", 2));
        StringBuilder sb = new StringBuilder();
        TextUtils.appendJoined(
                sb, rows, "\r\n", (row, l) -> TextUtils.appendJoined(row, l, ';', (o, x) -> o.append(x)));
        assertEquals("a;1\r\nb;2", sb.toString());
    }

    @Test
    void trimSpacesTakesEveryUnicodeSpaceButNotOtherControls() {
        assertEquals("a b", TextUtils.trimSpaces(" \t\n\r\u000B\f        　﻿a b  "));
        assertEquals("\u001Fa\u001C", TextUtils.trimSpaces("\u001Fa\u001C")); // String.strip would remove these
        assertEquals("​a", TextUtils.trimSpaces("​a")); // zero-width space is not a space separator
        assertNull(TextUtils.trimSpaces(null));
        assertEquals("", TextUtils.trimSpacesOrEmpty(null));
        assertEquals("x", TextUtils.trimSpacesOrEmpty(" x　"));
    }

    @Test
    void truncateAndTrimTo() {
        assertNull(TextUtils.truncate(null, 3));
        assertEquals("abc", TextUtils.truncate("abcdef", 3));
        assertEquals("ab", TextUtils.truncate("ab", 3));
        assertEquals(" ab", TextUtils.truncate(" ab ", 3)); // no trim
        assertEquals("a\uD83D", TextUtils.truncate("a😀", 2)); // UTF-16 units, as substring always cut
        assertEquals("", TextUtils.trimTo(null, 3));
        assertEquals("abc", TextUtils.trimTo("  abcdef ", 3));
        assertEquals(" ab", TextUtils.trimTo(" ab", 3)); // String.trim keeps the no-break space
    }

    @Test
    void csvFields() {
        assertEquals("", TextUtils.csvField(null));
        assertEquals("abc", TextUtils.csvField("abc"));
        assertEquals("\"a;b\"", TextUtils.csvField("a;b"));
        assertEquals("\"a\"\"b\"", TextUtils.csvField("a\"b"));
        assertEquals("\"a\nb\"", TextUtils.csvField("a\nb"));
        assertEquals("a\rb", TextUtils.csvField("a\rb")); // a lone CR never made these exports quote
        assertEquals("\"\"", TextUtils.csvQuotedOneLine(null));
        assertEquals("\"a \"\"b\"\"  c\"", TextUtils.csvQuotedOneLine("a \"b\"\r\nc"));
    }

    @Test
    void fixedDecimalsKeepsTheSignOfARoundedZero() {
        assertEquals("-23.55050", TextUtils.fixedDecimals(-23.5505, 5));
        assertEquals("-0.00001", TextUtils.fixedDecimals(-0.000005, 5));
        assertEquals("-0.00000", TextUtils.fixedDecimals(-0.000001, 5));
        assertEquals("0.00000", TextUtils.fixedDecimals(-0.0, 5));
        assertEquals("12.34567", TextUtils.fixedDecimals(12.345675, 5)); // 12.345675 is 12.3456749999... in binary
        assertEquals("180.00000", TextUtils.fixedDecimals(179.999995, 5));
    }

    /** golden (review item 13): the number text stored in the face descriptors and in the change log */
    @Test
    void shortestNumberIsFrozen() {
        assertEquals("1e+21", TextUtils.shortestNumber(1e21));
        assertEquals("1e-7", TextUtils.shortestNumber(1e-7));
        assertEquals("0.0000015", TextUtils.shortestNumber(1.5e-6));
        assertEquals("0.000001", TextUtils.shortestNumber(1e-6));
        assertEquals("123456789012345680000", TextUtils.shortestNumber(123456789012345680000.0));
        assertEquals("0.30000000000000004", TextUtils.shortestNumber(0.1 + 0.2));
        assertEquals("0", TextUtils.shortestNumber(-0.0));
        assertEquals("100", TextUtils.shortestNumber(100));
        assertEquals("-2.5e+30", TextUtils.shortestNumber(-2.5e30));
        assertEquals("4.9e-324", TextUtils.shortestNumber(5e-324));
        assertEquals("1.7976931348623157e+308", TextUtils.shortestNumber(Double.MAX_VALUE));
        assertEquals("1.23e-18", TextUtils.shortestNumber(123e-20));
        assertEquals("NaN", TextUtils.shortestNumber(Double.NaN));
        assertEquals("-Infinity", TextUtils.shortestNumber(Double.NEGATIVE_INFINITY));
    }
}
