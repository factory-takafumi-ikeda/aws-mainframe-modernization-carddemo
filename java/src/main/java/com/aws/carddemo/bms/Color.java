package com.aws.carddemo.bms;

/** Extended color of a field: COLOR of DFHMDF, or a value moved to the xxxxC item (DFHRED, DFHGREEN...). */
public enum Color {
    DEFAULT, NEUTRAL, RED, GREEN, BLUE, YELLOW, TURQUOISE, PINK;

    public String cssClass() {
        return "c-" + name().toLowerCase();
    }
}
