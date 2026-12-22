package com.aws.carddemo.cics;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * CICS file control over the VSAM data sets, with the RESP code of each command. Every write is
 * permanent at once, also when the task fails later (see {@link #rollback}).
 */
public abstract class FileControl {

    /** Key of the record held by READ UPDATE, per file. */
    private final Map<CicsFile, String> held = new EnumMap<>(CicsFile.class);

    /** Result of a READ, READNEXT or READPREV: {@code record} is null unless a record was retrieved. */
    public record Read(Resp resp, String record) {
        public static Read of(Resp resp) {
            return new Read(resp, null);
        }
    }

    /** A read or write that the data set could not carry out; the command answers IOERR. */
    public static final class IoError extends RuntimeException {
        public IoError(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * EXEC CICS READ. Through a path with non-unique keys, the first record is returned with
     * DUPKEY when more records have the same key.
     */
    public final Read read(CicsFile file, String ridfld) {
        try {
            return fetch(file, ridfld);
        } catch (IoError e) {
            return Read.of(Resp.IOERR);
        }
    }

    /** EXEC CICS READ UPDATE: the record stays locked until the task ends. */
    public final Read readUpdate(CicsFile file, String ridfld) {
        try {
            Read read = fetchLocked(file, ridfld);
            if (read.record() != null) {
                held.put(file, keyOf(file, read.record()));
            }
            return read;
        } catch (IoError e) {
            return Read.of(Resp.IOERR);
        }
    }

    /** EXEC CICS WRITE: DUPREC when the key exists. */
    public final Resp write(CicsFile file, String record) {
        return respOf(() -> insert(file, record));
    }

    /** EXEC CICS REWRITE: INVREQ unless {@link #readUpdate} holds the record with this key. */
    public final Resp rewrite(CicsFile file, String record) {
        if (!keyOf(file, record).equals(held.get(file))) {
            return Resp.INVREQ;
        }
        held.remove(file);
        return respOf(() -> replace(file, record));
    }

    /** EXEC CICS DELETE without RIDFLD: INVREQ unless {@link #readUpdate} holds a record. */
    public final Resp delete(CicsFile file) {
        String key = held.remove(file);
        return key == null ? Resp.INVREQ : respOf(() -> remove(file, key));
    }

    private static Resp respOf(Supplier<Resp> command) {
        try {
            return command.get();
        } catch (IoError e) {
            return Resp.IOERR;
        }
    }

    protected abstract Read fetch(CicsFile file, String ridfld);

    protected abstract Read fetchLocked(CicsFile file, String ridfld);

    protected abstract Resp insert(CicsFile file, String record);

    protected abstract Resp replace(CicsFile file, String record);

    protected abstract Resp remove(CicsFile file, String key);

    /** First record with a key equal to or greater than {@code key} (greater only when {@code exclusive}), or null. */
    protected abstract String atOrAfter(CicsFile file, String key, boolean exclusive);

    /** Last record with a key lower than {@code key}, or null; a null key means the end of the file. */
    protected abstract String before(CicsFile file, String key);

    /** EXEC CICS SYNCPOINT, and the end of a task: gives up the records held for update. */
    public final void syncpoint() {
        held.clear();
        release();
    }

    /**
     * EXEC CICS SYNCPOINT ROLLBACK, and the end of a task that abends. All files are defined with
     * RECOVERY(NONE) in app/csd/CARDDEMO.CSD, so what was written stays written.
     */
    public final void rollback() {
        syncpoint();
    }

    /** Lets other tasks update the records that {@link #fetchLocked} kept from them. */
    protected abstract void release();

    /** EXEC CICS STARTBR (GTEQ, full key). */
    public final Browse startBrowse(CicsFile file, String ridfld) {
        return new Browse(this, file, ridfld);
    }

    public static String keyOf(CicsFile file, String record) {
        int offset = file.dataSet().keyOffset();
        return record.substring(offset, offset + file.dataSet().keyLength());
    }
}
