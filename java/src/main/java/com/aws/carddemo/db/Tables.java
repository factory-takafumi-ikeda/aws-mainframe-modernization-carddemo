package com.aws.carddemo.db;

import com.aws.carddemo.batch.DataSet;
import com.aws.carddemo.cobol.Ebcdic;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

/** The table of each VSAM file, and the bytes of its records and keys (see db/schema.sql). */
final class Tables {

    static final Map<DataSet, String> NAMES = new EnumMap<>(Map.of(
            DataSet.ACCTDATA, "account",
            DataSet.CARDDATA, "card",
            DataSet.CARDXREF, "card_xref",
            DataSet.CUSTDATA, "customer",
            DataSet.TRANSACT, "card_transaction",
            DataSet.USRSEC, "app_user",
            DataSet.TCATBAL, "tran_cat_balance",
            DataSet.DISCGRP, "disclosure_group",
            DataSet.TRANTYPE, "tran_type",
            DataSet.TRANCATG, "tran_category"));

    /**
     * Advisory lock on all files: shared by online tasks that update, exclusive for a batch job, which
     * on z/OS runs with the files closed in CICS.
     */
    static final String FILES_LOCK = "1, 1";

    private Tables() {
    }

    static byte[] bytes(String record) {
        return record.getBytes(StandardCharsets.ISO_8859_1);
    }

    static String record(byte[] bytes) {
        return new String(bytes, StandardCharsets.ISO_8859_1);
    }

    /** A key as the {@code ebcdic} function of the schema stores it. */
    static byte[] key(String key) {
        byte[] b = new byte[key.length()];
        for (int i = 0; i < b.length; i++) {
            b[i] = (byte) Ebcdic.byteOf(key.charAt(i));
        }
        return b;
    }
}
