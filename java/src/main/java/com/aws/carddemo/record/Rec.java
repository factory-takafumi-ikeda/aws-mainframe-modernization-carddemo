package com.aws.carddemo.record;

import com.aws.carddemo.cobol.Binary;
import com.aws.carddemo.cobol.CobolDecimal;
import com.aws.carddemo.cobol.Packed;
import com.aws.carddemo.cobol.Zoned;
import java.math.BigDecimal;
import java.util.Arrays;

/**
 * A record area (working-storage 01 level or file record) holding the exact characters of the
 * record. Fields are read and written through their copybook definitions, so FILLER and any
 * content not touched by the program keep their characters, as in COBOL storage.
 */
public final class Rec {

    private final Layout layout;
    private final char[] data;

    private Rec(Layout layout, char[] data) {
        this.layout = layout;
        this.data = data;
    }

    /** A working-storage record without VALUE clauses: spaces in alphanumeric items and FILLER, zeros in numeric items. */
    public static Rec workingStorage(Layout layout) {
        char[] d = new char[layout.length()];
        Arrays.fill(d, ' ');
        Rec r = new Rec(layout, d);
        r.initialize();
        return r;
    }

    /** A record built from the characters of a file record (padded with spaces or cut to the record length). */
    public static Rec of(Layout layout, String raw) {
        Rec r = new Rec(layout, new char[layout.length()]);
        r.raw(raw);
        return r;
    }

    public Layout layout() {
        return layout;
    }

    /** INITIALIZE: alphanumeric items to spaces, numeric items to zero; FILLER is left unchanged. */
    public void initialize() {
        for (Field f : layout.fields()) {
            if (f.numeric()) {
                num(f, BigDecimal.ZERO);
            } else {
                Arrays.fill(data, f.offset(), f.end(), ' ');
            }
        }
    }

    /** Group MOVE of {@code raw} into the whole record (alphanumeric move: space padded or truncated). */
    public void raw(String raw) {
        for (int i = 0; i < data.length; i++) {
            data[i] = i < raw.length() ? raw.charAt(i) : ' ';
        }
    }

    public String raw() {
        return new String(data);
    }

    public String slice(int offset, int length) {
        return new String(data, offset, length);
    }

    /** The characters of a field as stored. */
    public String text(Field f) {
        return new String(data, f.offset(), f.length());
    }

    /** Alphanumeric MOVE into a field: left justified, padded with spaces, truncated on the right. */
    public void text(Field f, String value) {
        for (int i = 0; i < f.length(); i++) {
            data[f.offset() + i] = i < value.length() ? value.charAt(i) : ' ';
        }
    }

    /** Overwrites {@code value.length()} characters starting at a field, leaving the rest (STRING ... INTO). */
    public void overlay(Field f, String value) {
        int n = Math.min(value.length(), f.length());
        value.getChars(0, n, data, f.offset());
    }

    public BigDecimal num(Field f) {
        return switch (f.usage()) {
            case DISPLAY -> Zoned.decode(text(f), f.pic());
            case COMP -> Binary.decode(text(f), f.pic());
            case COMP_3 -> Packed.decode(text(f), f.pic());
        };
    }

    public CobolDecimal dec(Field f) {
        return CobolDecimal.of(f.pic(), num(f));
    }

    /** Numeric MOVE (or the store step of ADD/COMPUTE) into a numeric field: truncation per {@link com.aws.carddemo.cobol.Pic#store}. */
    public void num(Field f, BigDecimal value) {
        String stored = switch (f.usage()) {
            case DISPLAY -> Zoned.encode(value, f.pic());
            case COMP -> Binary.encode(value, f.pic(), f.length());
            case COMP_3 -> Packed.encode(value, f.pic());
        };
        stored.getChars(0, f.length(), data, f.offset());
    }

    public void num(Field f, CobolDecimal value) {
        num(f, value.value());
    }

    /** Numeric MOVE of an integer literal or counter. */
    public void num(Field f, long value) {
        num(f, BigDecimal.valueOf(value));
    }

    /** MOVE of an item of another record to an item of the same category in this one. */
    public void move(Rec from, Field sender, Field receiver) {
        if (receiver.numeric()) {
            num(receiver, from.num(sender));
        } else {
            text(receiver, from.text(sender));
        }
    }

    public Rec copy() {
        return new Rec(layout, data.clone());
    }

    @Override
    public String toString() {
        return raw();
    }
}
