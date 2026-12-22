package com.aws.carddemo.cics;

/** EXEC CICS response codes used by the programs, with the EIBRESP and EIBRESP2 values shown in their messages. */
public enum Resp {
    NORMAL(0, 0),
    NOTFND(13, 80),
    DUPREC(14, 150),
    DUPKEY(15, 140),
    INVREQ(16, 34),
    IOERR(17, 120),
    ENDFILE(20, 90),
    PGMIDERR(27, 1),
    MAPFAIL(36, 0);

    private final int code;
    private final int code2;

    Resp(int code, int code2) {
        this.code = code;
        this.code2 = code2;
    }

    public int code() {
        return code;
    }

    /** EIBRESP2 as file control sets it for the response. */
    public int code2() {
        return code2;
    }
}
