package com.aws.carddemo.cics;

/** Attention identifier (EIBAID). */
public enum Aid {
    ENTER, CLEAR, PA1, PA2, PF1, PF2, PF3, PF4, PF5, PF6, PF7, PF8, PF9, PF10, PF11, PF12,
    PF13, PF14, PF15, PF16, PF17, PF18, PF19, PF20, PF21, PF22, PF23, PF24;

    /** YYYY-STORE-PFKEY (CSSTRPFY): PF13 to PF24 act as PF1 to PF12. */
    public Aid folded() {
        return compareTo(PF13) >= 0 ? values()[ordinal() - 12] : this;
    }
}
