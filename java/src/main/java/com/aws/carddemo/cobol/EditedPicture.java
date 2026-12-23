package com.aws.carddemo.cobol;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Numeric-edited PIC clause (for example {@code -ZZZ,ZZZ,ZZZ.ZZ}, {@code +9999999999.99},
 * {@code ++++++++9.99}, {@code $$$,$$9.99-}) and the MOVE of a number into it.
 *
 * <p>The value is first stored like a numeric MOVE: decimal places beyond the picture are
 * truncated and integer digits beyond the picture are dropped. Then zero suppression,
 * insertion characters and the sign are applied following the IBM Enterprise COBOL rules:
 * suppression ends at the first nonzero digit, the first 9 or the decimal point; a zero value
 * in a picture whose digit positions are all Z (or floating symbols) gives an all-space item,
 * and all {@code *} except the decimal point for check protection.
 */
public final class EditedPicture {

    private enum Kind { DIGIT9, ZSUP, STAR, FLOAT_LEAD, FLOAT_DIGIT, POINT, COMMA, BLANK, ZERO, SLASH, SIGN_PLUS, SIGN_MINUS, CR, DB, CURRENCY }

    private record Sym(Kind kind, char ch) {
    }

    private final String picture;
    private final List<Sym> symbols;
    private final int integerDigits;
    private final int decimalDigits;
    private final char floatChar;

    private EditedPicture(String picture, List<Sym> symbols, int integerDigits, int decimalDigits, char floatChar) {
        this.picture = picture;
        this.symbols = symbols;
        this.integerDigits = integerDigits;
        this.decimalDigits = decimalDigits;
        this.floatChar = floatChar;
    }

    public static EditedPicture of(String picture) {
        String p = expand(picture.trim().toUpperCase());
        List<Sym> syms = new ArrayList<>();
        // Floating insertion: the first of + - $ repeated (possibly with , B 0 / between) at the left.
        char first = p.isEmpty() ? 0 : p.charAt(0);
        int floatCount = 0;
        if (first == '+' || first == '-' || first == '$') {
            for (int i = 0; i < p.length(); i++) {
                char c = p.charAt(i);
                if (c == first) {
                    floatCount++;
                } else if (c != ',' && c != 'B' && c != '0' && c != '/') {
                    break;
                }
            }
        }
        boolean floating = floatCount >= 2;
        int floatSeen = 0;
        boolean afterPoint = false;
        int intDigits = 0;
        int decDigits = 0;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (floating && c == first && floatSeen < floatCount) {
                floatSeen++;
                if (floatSeen == 1) {
                    syms.add(new Sym(Kind.FLOAT_LEAD, c));
                } else {
                    syms.add(new Sym(Kind.FLOAT_DIGIT, c));
                    if (afterPoint) {
                        decDigits++;
                    } else {
                        intDigits++;
                    }
                }
                continue;
            }
            switch (c) {
                case '9', 'Z', '*' -> {
                    syms.add(new Sym(c == '9' ? Kind.DIGIT9 : c == 'Z' ? Kind.ZSUP : Kind.STAR, c));
                    if (afterPoint) {
                        decDigits++;
                    } else {
                        intDigits++;
                    }
                }
                case '.' -> {
                    syms.add(new Sym(Kind.POINT, c));
                    afterPoint = true;
                }
                case 'V' -> afterPoint = true;
                case ',' -> syms.add(new Sym(Kind.COMMA, c));
                case 'B' -> syms.add(new Sym(Kind.BLANK, c));
                case '0' -> syms.add(new Sym(Kind.ZERO, c));
                case '/' -> syms.add(new Sym(Kind.SLASH, c));
                case '+' -> syms.add(new Sym(Kind.SIGN_PLUS, c));
                case '-' -> syms.add(new Sym(Kind.SIGN_MINUS, c));
                case '$' -> syms.add(new Sym(Kind.CURRENCY, c));
                case 'C' -> {
                    syms.add(new Sym(Kind.CR, 'C'));
                    i++;
                }
                case 'D' -> {
                    syms.add(new Sym(Kind.DB, 'D'));
                    i++;
                }
                default -> throw new IllegalArgumentException("Unsupported edited picture: " + picture);
            }
        }
        return new EditedPicture(picture, syms, intDigits, decDigits, floating ? first : 0);
    }

    private static String expand(String p) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (i + 1 < p.length() && p.charAt(i + 1) == '(') {
                int close = p.indexOf(')', i);
                int n = Integer.parseInt(p.substring(i + 2, close));
                sb.append(String.valueOf(c).repeat(n));
                i = close;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Length of the edited item. */
    public int length() {
        int n = 0;
        for (Sym s : symbols) {
            n += (s.kind == Kind.CR || s.kind == Kind.DB) ? 2 : 1;
        }
        return n;
    }

    /** MOVE {@code value} TO the edited item. */
    public String format(BigDecimal value) {
        Pic pic = new Pic(Math.max(integerDigits, 0), decimalDigits, true);
        BigDecimal stored = integerDigits + decimalDigits == 0 ? BigDecimal.ZERO : pic.store(value);
        boolean negative = stored.signum() < 0;
        String digits = stored.abs().movePointRight(decimalDigits).toBigIntegerExact().toString();
        digits = "0".repeat(Math.max(0, integerDigits + decimalDigits - digits.length())) + digits;

        boolean allSuppressible = symbols.stream().noneMatch(s -> s.kind == Kind.DIGIT9);
        boolean star = symbols.stream().anyMatch(s -> s.kind == Kind.STAR);
        if (stored.signum() == 0 && allSuppressible) {
            StringBuilder z = new StringBuilder();
            for (Sym s : symbols) {
                int w = (s.kind == Kind.CR || s.kind == Kind.DB) ? 2 : 1;
                z.append(star ? (s.kind == Kind.POINT ? "." : "*".repeat(w)) : " ".repeat(w));
            }
            return z.toString();
        }

        StringBuilder out = new StringBuilder();
        int di = 0;
        boolean started = false;
        int startIndex = -1;
        char fill = star ? '*' : ' ';
        for (Sym s : symbols) {
            switch (s.kind) {
                case DIGIT9, ZSUP, STAR, FLOAT_DIGIT -> {
                    char d = digits.charAt(di++);
                    if (!started && (s.kind == Kind.DIGIT9 || d != '0')) {
                        started = true;
                        startIndex = out.length();
                    }
                    out.append(started ? d : (s.kind == Kind.STAR ? '*' : ' '));
                }
                case FLOAT_LEAD -> out.append(' ');
                case POINT -> {
                    if (!started) {
                        started = true;
                        startIndex = out.length();
                    }
                    out.append('.');
                }
                case COMMA, ZERO, SLASH -> out.append(started ? s.ch : fill);
                case BLANK -> out.append(started ? ' ' : fill);
                case SIGN_PLUS -> out.append(negative ? '-' : '+');
                case SIGN_MINUS -> out.append(negative ? '-' : ' ');
                case CR -> out.append(negative ? "CR" : "  ");
                case DB -> out.append(negative ? "DB" : "  ");
                case CURRENCY -> out.append('$');
            }
        }
        if (floatChar != 0) {
            char symbol = switch (floatChar) {
                case '+' -> negative ? '-' : '+';
                case '-' -> negative ? '-' : ' ';
                default -> '$';
            };
            int pos = (startIndex < 0 ? out.length() : startIndex) - 1;
            out.setCharAt(Math.max(pos, 0), symbol);
        }
        return out.toString();
    }

    @Override
    public String toString() {
        return picture;
    }
}
