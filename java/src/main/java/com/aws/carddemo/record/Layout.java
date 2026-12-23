package com.aws.carddemo.record;

import com.aws.carddemo.cobol.Pic;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The record layout of a copybook 01 level: named elementary items plus FILLER areas. */
public final class Layout {

    private final String name;
    private final int length;
    private final List<Field> fields;

    private Layout(String name, int length, List<Field> fields) {
        this.name = name;
        this.length = length;
        this.fields = Collections.unmodifiableList(fields);
    }

    public String name() {
        return name;
    }

    public int length() {
        return length;
    }

    /** Named items in record order (FILLER excluded). */
    public List<Field> fields() {
        return fields;
    }

    public Field field(String cobolName) {
        return fields.stream()
                .filter(f -> f.name().equals(cobolName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(name + " has no field " + cobolName));
    }

    public static Builder builder(String name) {
        return new Builder(name);
    }

    /** Declares items in copybook order; each call returns the new field. */
    public static final class Builder {
        private final String name;
        private final List<Field> fields = new ArrayList<>();
        private int offset;

        private Builder(String name) {
            this.name = name;
        }

        /** {@code PIC X(length)}. */
        public Field x(String cobolName, int length) {
            Field f = new Field(cobolName, offset, length, null, Usage.DISPLAY);
            fields.add(f);
            offset += length;
            return f;
        }

        /** Numeric USAGE DISPLAY item, for example {@code num("ACCT-CURR-BAL", "S9(10)V99")}. */
        public Field num(String cobolName, String picture) {
            return num(cobolName, picture, Usage.DISPLAY);
        }

        public Field num(String cobolName, String picture, Usage usage) {
            Pic pic = Pic.of(picture);
            Field f = new Field(cobolName, offset, usage.length(pic), pic, usage);
            fields.add(f);
            offset += f.length();
            return f;
        }

        public void filler(int length) {
            offset += length;
        }

        public Layout build(int expectedLength) {
            if (offset != expectedLength) {
                throw new IllegalStateException(name + " length " + offset + " != " + expectedLength);
            }
            return new Layout(name, offset, new ArrayList<>(fields));
        }
    }
}
