package com.aws.carddemo.cobol;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A numeric PIC clause with USAGE DISPLAY, such as {@code S9(10)V99}.
 *
 * <p>{@link #store(BigDecimal)} is the single place where a value is placed into a receiving
 * item. It follows IBM Enterprise COBOL with {@code TRUNC(STD)} for statements without
 * {@code ROUNDED} and without {@code ON SIZE ERROR}:
 *
 * <ol>
 *   <li>excess decimal places are truncated toward zero;
 *   <li>excess high-order integer digits are dropped (the value is taken modulo
 *       10<sup>integerDigits</sup>, keeping its sign);
 *   <li>an unsigned receiving item keeps the absolute value.
 * </ol>
 *
 * A zero result is always positive; {@link BigDecimal} has no negative zero.
 */
public record Pic(int integerDigits, int scale, boolean signed) {

    private static final Pattern NINES = Pattern.compile("9(?:\\((\\d+)\\))?");

    public Pic {
        if (integerDigits < 0 || scale < 0 || integerDigits + scale == 0 || integerDigits + scale > 31) {
            throw new IllegalArgumentException("Unsupported numeric PIC: " + integerDigits + "," + scale);
        }
    }

    /** Parses {@code S9(9)V99}, {@code 9(04)}, {@code S9(04)V99}, {@code 999}, {@code 9(3)V9(2)}. */
    public static Pic of(String picture) {
        String p = picture.trim().toUpperCase();
        boolean signed = p.startsWith("S");
        if (signed) {
            p = p.substring(1);
        }
        int v = p.indexOf('V');
        String integerPart = v < 0 ? p : p.substring(0, v);
        String decimalPart = v < 0 ? "" : p.substring(v + 1);
        return new Pic(countNines(integerPart, picture), countNines(decimalPart, picture), signed);
    }

    private static int countNines(String s, String picture) {
        int n = 0;
        int pos = 0;
        Matcher m = NINES.matcher(s);
        while (pos < s.length()) {
            if (!m.find(pos) || m.start() != pos) {
                throw new IllegalArgumentException("Unsupported numeric PIC: " + picture);
            }
            n += m.group(1) == null ? 1 : Integer.parseInt(m.group(1));
            pos = m.end();
        }
        return n;
    }

    /** Total number of digit positions (the length of the field in USAGE DISPLAY). */
    public int digits() {
        return integerDigits + scale;
    }

    /** Places {@code value} into an item of this PIC (MOVE / ADD / COMPUTE without ROUNDED). */
    public BigDecimal store(BigDecimal value) {
        BigDecimal truncated = value.setScale(scale, RoundingMode.DOWN);
        BigDecimal modulus = BigDecimal.ONE.movePointRight(integerDigits);
        BigDecimal result = truncated.remainder(modulus);
        if (!signed) {
            result = result.abs();
        }
        if (result.signum() == 0) {
            return BigDecimal.ZERO.setScale(scale);
        }
        return result.setScale(scale, RoundingMode.UNNECESSARY);
    }

    /** Places {@code value} into an item of this PIC with the ROUNDED phrase (half away from zero). */
    public BigDecimal storeRounded(BigDecimal value) {
        return store(value.setScale(scale, RoundingMode.HALF_UP));
    }

    /** True when storing {@code value} would raise a SIZE ERROR (high-order digits would be lost). */
    public boolean sizeError(BigDecimal value) {
        return value.setScale(scale, RoundingMode.DOWN).abs().compareTo(BigDecimal.ONE.movePointRight(integerDigits)) >= 0;
    }

    /** Same as {@link #sizeError(BigDecimal)} for a statement with ROUNDED. */
    public boolean sizeErrorRounded(BigDecimal value) {
        return sizeError(value.setScale(scale, RoundingMode.HALF_UP));
    }

    /** Largest value the item can hold, for example 999999999.99 for S9(9)V99. */
    public BigDecimal max() {
        return BigDecimal.ONE.movePointRight(digits()).subtract(BigDecimal.ONE).movePointLeft(scale);
    }

    @Override
    public String toString() {
        return (signed ? "S" : "") + "9(" + integerDigits + ")" + (scale > 0 ? "V9(" + scale + ")" : "");
    }
}
