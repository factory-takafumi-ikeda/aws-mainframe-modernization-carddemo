package com.aws.carddemo.cobol;

import java.math.BigDecimal;

/** COMP-3 (packed decimal) items in a record held as characters: each character stands for one byte. */
public final class Packed {

    private Packed() {
    }

    /** The sign is C or D for a signed item and F for an unsigned one. */
    public static String encode(BigDecimal value, Pic pic) {
        BigDecimal stored = pic.store(value);
        String digits = stored.abs().movePointRight(pic.scale()).toBigIntegerExact().toString();
        int length = pic.digits() / 2 + 1;
        String nibbles = "0".repeat(2 * length - 1 - digits.length()) + digits
                + (!pic.signed() ? 'F' : stored.signum() < 0 ? 'D' : 'C');
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < nibbles.length(); i += 2) {
            sb.append((char) Integer.parseInt(nibbles, i, i + 2, 16));
        }
        return sb.toString();
    }

    public static BigDecimal decode(String bytes, Pic pic) {
        StringBuilder digits = new StringBuilder();
        for (char c : bytes.toCharArray()) {
            digits.append(Character.forDigit(c >> 4 & 0xF, 16)).append(Character.forDigit(c & 0xF, 16));
        }
        char sign = digits.charAt(digits.length() - 1);
        digits.setLength(digits.length() - 1);
        if (Character.isDigit(sign) || !Text.isNumeric(digits.toString())) {
            throw new AbendException("S0C7", "DATA EXCEPTION: X'" + digits + sign + "' is not packed " + pic);
        }
        BigDecimal v = new BigDecimal(digits.toString()).movePointLeft(pic.scale());
        return pic.store(sign == 'd' || sign == 'b' ? v.negate() : v);
    }
}
