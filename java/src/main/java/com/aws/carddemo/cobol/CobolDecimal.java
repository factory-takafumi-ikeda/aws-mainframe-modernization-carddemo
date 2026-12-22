package com.aws.carddemo.cobol;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * An immutable numeric value held in an item described by a {@link Pic}. Every amount in the
 * application passes through this type (or through {@link Pic#store}) so that truncation and
 * high-order digit loss happen exactly where the COBOL program would apply them.
 */
public final class CobolDecimal implements Comparable<CobolDecimal> {

    private final Pic pic;
    private final BigDecimal value;

    private CobolDecimal(Pic pic, BigDecimal storedValue) {
        this.pic = pic;
        this.value = storedValue;
    }

    /** MOVE {@code value} TO item (or COMPUTE item = value). */
    public static CobolDecimal of(Pic pic, BigDecimal value) {
        return new CobolDecimal(pic, pic.store(value));
    }

    public static CobolDecimal of(String picture, BigDecimal value) {
        return of(Pic.of(picture), value);
    }

    public static CobolDecimal of(String picture, String value) {
        return of(Pic.of(picture), new BigDecimal(value));
    }

    public static CobolDecimal zero(Pic pic) {
        return of(pic, BigDecimal.ZERO);
    }

    /** COMPUTE item ROUNDED = value. */
    public static CobolDecimal rounded(Pic pic, BigDecimal value) {
        return new CobolDecimal(pic, pic.storeRounded(value));
    }

    /** ADD {@code addend} TO this item. */
    public CobolDecimal add(BigDecimal addend) {
        return of(pic, value.add(addend));
    }

    public CobolDecimal add(CobolDecimal addend) {
        return add(addend.value);
    }

    /** SUBTRACT {@code subtrahend} FROM this item. */
    public CobolDecimal subtract(BigDecimal subtrahend) {
        return of(pic, value.subtract(subtrahend));
    }

    public CobolDecimal subtract(CobolDecimal subtrahend) {
        return subtract(subtrahend.value);
    }

    /** MOVE {@code newValue} TO this item: a new value of the same PIC. */
    public CobolDecimal set(BigDecimal newValue) {
        return of(pic, newValue);
    }

    public BigDecimal value() {
        return value;
    }

    public Pic pic() {
        return pic;
    }

    public int signum() {
        return value.signum();
    }

    public boolean isZero() {
        return value.signum() == 0;
    }

    @Override
    public int compareTo(CobolDecimal o) {
        return value.compareTo(o.value);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CobolDecimal c && c.pic.equals(pic) && c.value.compareTo(value) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(pic, value.stripTrailingZeros());
    }

    @Override
    public String toString() {
        return value.toPlainString();
    }
}
