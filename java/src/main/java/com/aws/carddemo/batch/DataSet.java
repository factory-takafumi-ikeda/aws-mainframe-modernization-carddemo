package com.aws.carddemo.batch;

import com.aws.carddemo.vsam.IndexedFile;

/**
 * The data sets used by the batch jobs, with the file name used in {@code --in}/{@code --out}
 * directories. File names of the master files match {@code app/data/ASCII}.
 * Text files are line sequential: one fixed-length record per line, LF terminated. Files with
 * COMP or COMP-3 items ({@link #binary()}) hold the records back to back without line ends.
 */
public enum DataSet {
    ACCTDATA("acctdata.txt", 300, 0, 11),
    CARDDATA("carddata.txt", 150, 0, 16, 16, 11),
    CARDXREF("cardxref.txt", 50, 0, 16, 25, 11),
    CUSTDATA("custdata.txt", 500, 0, 9),
    DISCGRP("discgrp.txt", 50, 0, 16),
    TCATBAL("tcatbal.txt", 50, 0, 17),
    TRANCATG("trancatg.txt", 60, 0, 6),
    TRANTYPE("trantype.txt", 60, 0, 2),
    /** AWS.M2.CARDDEMO.TRANSACT.VSAM.KSDS, the posted transaction master. */
    TRANSACT("transact.txt", 350, 0, 16),
    /** AWS.M2.CARDDEMO.USRSEC.VSAM.KSDS, the sign-on users. */
    USRSEC("usrsec.txt", 80, 0, 8),
    /** AWS.M2.CARDDEMO.DALYTRAN.PS, POSTTRAN input. */
    DALYTRAN("dailytran.txt", 350),
    /** AWS.M2.CARDDEMO.DALYREJS(+1), POSTTRAN rejects: 350-byte transaction + 80-byte validation trailer. */
    DALYREJS("dalyrejs.txt", 430),
    /** AWS.M2.CARDDEMO.SYSTRAN(+1), interest transactions written by INTCALC. */
    SYSTRAN("systran.txt", 350),
    /** AWS.M2.CARDDEMO.TRANSACT.BKUP(+1), unloaded by TRANBKP and TRANREPT. */
    TRANSACT_BKUP("transact.bkup.txt", 350),
    /** AWS.M2.CARDDEMO.TRANSACT.COMBINED(+1), written by the sort of COMBTRAN. */
    TRANSACT_COMBINED("transact.combined.txt", 350),
    /** AWS.M2.CARDDEMO.TRANSACT.DALY(+1), the transactions selected for the report, by card. */
    TRANSACT_DALY("transact.daly.txt", 350),
    /** AWS.M2.CARDDEMO.DATEPARM: start date, a space, end date. */
    DATEPARM("dateparm.txt", 80),
    /** AWS.M2.CARDDEMO.TRANREPT(+1), the daily transaction report. */
    TRANREPT("tranrept.txt", 133),
    /** AWS.M2.CARDDEMO.TCATBALF.BKUP(+1), unloaded by PRTCATBL. */
    TCATBALF_BKUP("tcatbalf.bkup.txt", 50),
    /** AWS.M2.CARDDEMO.TCATBALF.REPT. */
    TCATBALF_REPT("tcatbalf.rept.txt", 40),
    /** AWS.M2.CARDDEMO.TRXFL.VSAM.KSDS, the transactions with the card number first (COSTM01). */
    TRXFL("trxfl.txt", 350, 0, 32),
    STATEMNT_PS("statemnt.ps.txt", 80),
    STATEMNT_HTML("statemnt.html", 100),
    /** AWS.M2.CARDDEMO.ACCTDATA.PSCOMP, .ARRYPS and .VBPS, written by READACCT. */
    ACCTDATA_PSCOMP("acctdata.pscomp.dat", 107, true),
    ACCTDATA_ARRYPS("acctdata.arryps.dat", 110, true),
    ACCTDATA_VBPS("acctdata.vbps.txt", 80),
    /** AWS.M2.CARDDEMO.EXPORT.DATA. */
    EXPORT_DATA("export.dat", 500, true),
    CUSTDATA_IMPORT("custdata.import.txt", 500),
    ACCTDATA_IMPORT("acctdata.import.txt", 300),
    CARDXREF_IMPORT("cardxref.import.txt", 50),
    TRANSACT_IMPORT("transact.import.txt", 350),
    CARDDATA_IMPORT("carddata.import.txt", 150),
    IMPORT_ERRORS("import.errors.txt", 132);

    private final String fileName;
    private final int recordLength;
    private final int keyOffset;
    private final int keyLength;
    private final int altOffset;
    private final int altLength;
    private final boolean binary;

    DataSet(String fileName, int recordLength) {
        this(fileName, recordLength, false);
    }

    DataSet(String fileName, int recordLength, boolean binary) {
        this(fileName, recordLength, -1, 0, -1, 0, binary);
    }

    DataSet(String fileName, int recordLength, int keyOffset, int keyLength) {
        this(fileName, recordLength, keyOffset, keyLength, -1, 0);
    }

    DataSet(String fileName, int recordLength, int keyOffset, int keyLength, int altOffset, int altLength) {
        this(fileName, recordLength, keyOffset, keyLength, altOffset, altLength, false);
    }

    DataSet(String fileName, int recordLength, int keyOffset, int keyLength, int altOffset, int altLength, boolean binary) {
        this.binary = binary;
        this.fileName = fileName;
        this.recordLength = recordLength;
        this.keyOffset = keyOffset;
        this.keyLength = keyLength;
        this.altOffset = altOffset;
        this.altLength = altLength;
    }

    public String fileName() {
        return fileName;
    }

    public int recordLength() {
        return recordLength;
    }

    public boolean binary() {
        return binary;
    }

    public boolean indexed() {
        return keyOffset >= 0;
    }

    /** A generation data group: a job writes a new generation (+1), and the ones before it stay. */
    public boolean generation() {
        return generationLimit() > 0;
    }

    /**
     * How many generations stay: LIMIT(5) in DEFGDGB.jcl and DALYREJS.jcl. REPTFILE.jcl has LIMIT(10) for
     * TRANREPT, but DEFGDGB defines it too, and app/catlg/LISTCAT.txt shows it with 5.
     */
    public int generationLimit() {
        return switch (this) {
            case DALYREJS, SYSTRAN, TRANSACT_BKUP, TRANSACT_COMBINED, TRANSACT_DALY, TRANREPT, TCATBALF_BKUP -> 5;
            default -> 0;
        };
    }

    public int keyOffset() {
        return keyOffset;
    }

    public int keyLength() {
        return keyLength;
    }

    public int altOffset() {
        return altOffset;
    }

    public int altLength() {
        return altLength;
    }

    /** An empty KSDS with this record length, key and alternate index. */
    public IndexedFile newIndexedFile() {
        return new IndexedFile(name(), recordLength, keyOffset, keyLength, altOffset, altLength);
    }
}
