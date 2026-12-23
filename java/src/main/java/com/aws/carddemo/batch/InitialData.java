package com.aws.carddemo.batch;

import com.aws.carddemo.online.InitialUsers;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The data the repository ships for each file: {@code app/data} and the users of DUSRSECJ.jcl. */
public final class InitialData {

    /** What the jobs of the initial load create. */
    public static final List<DataSet> DATA_SETS = List.of(DataSet.ACCTDATA, DataSet.CARDDATA, DataSet.CARDXREF,
            DataSet.CUSTDATA, DataSet.DISCGRP, DataSet.TCATBAL, DataSet.TRANCATG, DataSet.TRANTYPE, DataSet.TRANSACT,
            DataSet.USRSEC, DataSet.DALYTRAN);

    private InitialData() {
    }

    public static List<String> records(DataSet ds) {
        return switch (ds) {
            case USRSEC -> InitialUsers.records();
            // One record of X'00', which keeps the new file from being empty. There is no ASCII copy of it.
            case TRANSACT -> List.of(resource("AWS.M2.CARDDEMO.DALYTRAN.PS.INIT", Charset.forName("IBM037")));
            default -> RecordFiles.lines(ds.fileName(), resource(ds.fileName(), StandardCharsets.ISO_8859_1), ds.recordLength());
        };
    }

    private static String resource(String name, Charset charset) {
        try (InputStream in = InitialData.class.getResourceAsStream("/data/" + name)) {
            return new String(in.readAllBytes(), charset);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
