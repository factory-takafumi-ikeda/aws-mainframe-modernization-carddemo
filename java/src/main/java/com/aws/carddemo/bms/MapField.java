package com.aws.carddemo.bms;

/**
 * One DFHMDF macro. {@code name} is null for constant fields. {@code row} and {@code column}
 * are the 1-based POS of the attribute byte; the data starts one column later.
 */
public record MapField(
        String name,
        int row,
        int column,
        int length,
        FieldAttribute attribute,
        Color color,
        boolean underline,
        boolean initialCursor,
        String initial,
        boolean justifyRight,
        boolean fillZero,
        boolean mustFill,
        String picOut) {

    public boolean named() {
        return name != null;
    }
}
