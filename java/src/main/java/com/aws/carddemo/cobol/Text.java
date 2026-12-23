package com.aws.carddemo.cobol;

/** Alphanumeric MOVE, comparison with figurative constants, and MOVE of PIC X into an integer item. */
public final class Text {

    private Text() {
    }

    /** MOVE {@code value} TO an item of PIC X({@code length}): space padded or cut on the right. */
    public static String move(String value, int length) {
        return value.length() >= length ? value.substring(0, length) : value + " ".repeat(length - value.length());
    }

    /** {@code length} characters of LOW-VALUES. */
    public static String lowValues(int length) {
        return "\0".repeat(length);
    }

    public static boolean isSpaces(String s) {
        return s.chars().allMatch(c -> c == ' ');
    }

    public static boolean isLowValues(String s) {
        return s.chars().allMatch(c -> c == 0);
    }

    /** {@code item = SPACES OR LOW-VALUES}: all spaces or all X'00', not a mixture. */
    public static boolean isBlank(String s) {
        return isSpaces(s) || isLowValues(s);
    }

    /** {@code item IS NUMERIC} for an alphanumeric item or an unsigned DISPLAY item. */
    public static boolean isNumeric(String s) {
        return !s.isEmpty() && s.chars().allMatch(c -> c >= '0' && c <= '9');
    }

    /** The part of a STRING operand sent by {@code DELIMITED BY delimiter}. */
    public static String upTo(String s, String delimiter) {
        int i = s.indexOf(delimiter);
        return i < 0 ? s : s.substring(0, i);
    }

    /**
     * MOVE of a PIC X item to an unsigned integer DISPLAY item of {@code digits} positions,
     * returned as the characters left in the receiving item.
     *
     * <p>COBOL treats the sender as an integer aligned on its last character. IBM code takes the
     * low-order half of each byte, so a space or X'00' becomes the digit 0 in its position (a
     * short account number followed by spaces is not shifted right). Any other character is kept as it is,
     * so that a NUMERIC test on the receiver fails and a key built from it is not found.
     */
    public static String toUnsignedInteger(String s, int digits) {
        String aligned = s.length() >= digits ? s.substring(s.length() - digits) : "0".repeat(digits - s.length()) + s;
        return aligned.replace(' ', '0').replace('\0', '0');
    }

    /** FUNCTION UPPER-CASE for the characters of the EBCDIC code page. */
    public static String upperCase(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            sb.append(c >= 'a' && c <= 'z' ? (char) (c - 32) : c);
        }
        return sb.toString();
    }
}
