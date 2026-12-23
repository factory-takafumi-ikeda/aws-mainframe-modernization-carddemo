package com.aws.carddemo.cobol;

import java.math.BigDecimal;

/**
 * Zoned decimal (USAGE DISPLAY) text in the ASCII form used by {@code app/data/ASCII}: a signed
 * field carries its sign in the last digit as the EBCDIC "overpunch" character, {@code {}A..I}
 * for positive 0..9 and {@code }}J..R} for negative 0..9. Unsigned fields hold plain digits.
 */
public final class Zoned {

    private static final String POSITIVE = "{ABCDEFGHI";
    private static final String NEGATIVE = "}JKLMNOPQR";
    // GnuCOBOL's native ASCII sign encoding for negative digits, accepted on input only.
    private static final String NEGATIVE_ASCII = "pqrstuvwxy";

    private Zoned() {
    }

    /** Decodes the text of a field. Non-numeric content is a data exception (S0C7) on z/OS. */
    public static BigDecimal decode(String text, Pic pic) {
        if (text.length() != pic.digits()) {
            throw new IllegalArgumentException("Field length " + text.length() + " does not match " + pic);
        }
        StringBuilder digits = new StringBuilder(text.length() + 1);
        boolean negative = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            } else if (i == text.length() - 1 && POSITIVE.indexOf(c) >= 0) {
                digits.append((char) ('0' + POSITIVE.indexOf(c)));
            } else if (i == text.length() - 1 && NEGATIVE.indexOf(c) >= 0) {
                digits.append((char) ('0' + NEGATIVE.indexOf(c)));
                negative = true;
            } else if (i == text.length() - 1 && NEGATIVE_ASCII.indexOf(c) >= 0) {
                digits.append((char) ('0' + NEGATIVE_ASCII.indexOf(c)));
                negative = true;
            } else {
                throw new AbendException("S0C7", "DATA EXCEPTION: '" + text + "' is not " + pic);
            }
        }
        BigDecimal v = new BigDecimal(digits.toString()).movePointLeft(pic.scale());
        if (negative && pic.signed()) {
            v = v.negate();
        }
        return pic.store(v);
    }

    /** True when {@link #decode} would succeed (the IF ... NUMERIC class test for the field). */
    public static boolean isNumeric(String text, Pic pic) {
        if (!pic.signed() && !text.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return false;
        }
        try {
            decode(text, pic);
            return true;
        } catch (AbendException e) {
            return false;
        }
    }

    /** Encodes a value already stored per {@link Pic#store}; a positive sign uses the C (preferred) zone. */
    public static String encode(BigDecimal value, Pic pic) {
        BigDecimal stored = pic.store(value);
        String digits = stored.abs().movePointRight(pic.scale()).toBigIntegerExact().toString();
        StringBuilder sb = new StringBuilder(pic.digits());
        sb.append("0".repeat(pic.digits() - digits.length())).append(digits);
        if (pic.signed()) {
            int last = sb.charAt(sb.length() - 1) - '0';
            sb.setCharAt(sb.length() - 1, (stored.signum() < 0 ? NEGATIVE : POSITIVE).charAt(last));
        }
        return sb.toString();
    }

    /**
     * The value IBM code computes from an unsigned item that may hold non-digits (NUMCLS and
     * zone bits are ignored): the low-order half of each byte. A space or X'00' counts as 0.
     */
    public static BigDecimal lowOrderDigits(String text) {
        BigDecimal value = BigDecimal.ZERO;
        for (char c : text.toCharArray()) {
            int low = Ebcdic.byteOf(c) & 0x0F;
            value = value.movePointRight(1).add(BigDecimal.valueOf(low > 9 ? 0 : low));
        }
        return value;
    }
}
