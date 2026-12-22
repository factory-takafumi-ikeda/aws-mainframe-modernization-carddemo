package com.aws.carddemo.record;

import com.aws.carddemo.cobol.Pic;

/** USAGE of a numeric item: how its digits are stored and how many bytes it takes. */
public enum Usage {
    DISPLAY,
    /** COMP: big-endian two's complement in 2, 4 or 8 bytes. */
    COMP,
    /** COMP-3: packed decimal, sign in the last half byte. */
    COMP_3;

    public int length(Pic pic) {
        return switch (this) {
            case DISPLAY -> pic.digits();
            case COMP -> pic.digits() <= 4 ? 2 : pic.digits() <= 9 ? 4 : 8;
            case COMP_3 -> pic.digits() / 2 + 1;
        };
    }
}
