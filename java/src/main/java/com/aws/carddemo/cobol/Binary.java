package com.aws.carddemo.cobol;

import java.math.BigDecimal;
import java.math.BigInteger;

/** COMP (binary) items in a record held as characters: each character stands for one byte. */
public final class Binary {

    private Binary() {
    }

    public static String encode(BigDecimal value, Pic pic, int length) {
        long v = pic.store(value).movePointRight(pic.scale()).longValueExact();
        StringBuilder sb = new StringBuilder(length);
        for (int i = length - 1; i >= 0; i--) {
            sb.append((char) (v >> (8 * i) & 0xFF));
        }
        return sb.toString();
    }

    public static BigDecimal decode(String bytes, Pic pic) {
        byte[] b = new byte[bytes.length()];
        for (int i = 0; i < b.length; i++) {
            b[i] = (byte) bytes.charAt(i);
        }
        BigInteger v = pic.signed() ? new BigInteger(b) : new BigInteger(1, b);
        return pic.store(new BigDecimal(v, pic.scale()));
    }
}
