package com.aws.carddemo.cobol;

import java.math.BigDecimal;

/**
 * FUNCTION NUMVAL, NUMVAL-C and TEST-NUMVAL-C.
 *
 * <p>Accepted forms (currency symbol {@code $} only for NUMVAL-C, CR/DB in any case):
 * <pre>
 *   [sp][+|-][sp][$][sp]digits[.[digits]][sp]
 *   [sp][$][sp]digits[.[digits]][sp][+|-|CR|DB][sp]
 * </pre>
 * NUMVAL-C allows single commas between two digits of the integer part. The value is returned as
 * an exact decimal; the receiving item then applies its own truncation.
 */
public final class Numval {

    private Numval() {
    }

    /** FUNCTION NUMVAL-C; an invalid argument returns 0 (IBM leaves the result undefined; programs test first). */
    public static BigDecimal numvalC(String argument) {
        return parse(argument, true).value;
    }

    /** FUNCTION NUMVAL. */
    public static BigDecimal numval(String argument) {
        return parse(argument, false).value;
    }

    /** FUNCTION TEST-NUMVAL-C: 0 when valid, otherwise the 1-based position of the first invalid character. */
    public static int testNumvalC(String argument) {
        return parse(argument, true).errorPosition;
    }

    /** FUNCTION TEST-NUMVAL. */
    public static int testNumval(String argument) {
        return parse(argument, false).errorPosition;
    }

    private record Result(BigDecimal value, int errorPosition) {
    }

    private static Result parse(String raw, boolean currency) {
        String s = raw;
        int n = s.length();
        int i = 0;
        boolean negative = false;
        boolean leadingSign = false;
        i = skipSpaces(s, i);
        if (i < n && (s.charAt(i) == '+' || s.charAt(i) == '-')) {
            negative = s.charAt(i) == '-';
            leadingSign = true;
            i = skipSpaces(s, i + 1);
        }
        if (currency && i < n && s.charAt(i) == '$') {
            i = skipSpaces(s, i + 1);
        }
        StringBuilder digits = new StringBuilder();
        int scale = 0;
        boolean seenPoint = false;
        boolean anyDigit = false;
        while (i < n) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
                anyDigit = true;
                if (seenPoint) {
                    scale++;
                }
            } else if (c == '.' && !seenPoint) {
                seenPoint = true;
            } else if (c == ',' && currency && !seenPoint && anyDigit
                    && i + 1 < n && Character.isDigit(s.charAt(i + 1))) {
                // thousands separator
            } else {
                break;
            }
            i++;
        }
        if (!anyDigit) {
            return new Result(BigDecimal.ZERO, i < n ? i + 1 : n + 1);
        }
        i = skipSpaces(s, i);
        if (!leadingSign && i < n) {
            char c = Character.toUpperCase(s.charAt(i));
            if (c == '+' || c == '-') {
                negative = c == '-';
                i = skipSpaces(s, i + 1);
            } else if (i + 1 < n && (c == 'C' || c == 'D')) {
                String two = s.substring(i, i + 2).toUpperCase();
                if (two.equals("CR") || two.equals("DB")) {
                    negative = true;
                    i = skipSpaces(s, i + 2);
                }
            }
        }
        if (i < n) {
            return new Result(BigDecimal.ZERO, i + 1);
        }
        BigDecimal v = new BigDecimal(digits.toString()).movePointLeft(scale);
        return new Result(negative ? v.negate() : v, 0);
    }

    private static int skipSpaces(String s, int i) {
        while (i < s.length() && s.charAt(i) == ' ') {
            i++;
        }
        return i;
    }
}
