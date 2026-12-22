package com.aws.carddemo.cics;

import java.util.EnumMap;
import java.util.Map;

/**
 * CICS file control over the VSAM data sets, with the RESP code of each command. Updates
 * belong to the unit of work of the running task.
 */
public abstract class FileControl {

    /** Key of the record held by READ UPDATE, per file. */
    private final Map<CicsFile, String> held = new EnumMap<>(CicsFile.class);

    /** Result of a READ, READNEXT or READPREV: {@code record} is null unless a record was retrieved. */
    public record Read(Resp resp, String record) {
        static Read of(Resp resp) {
            return new Read(resp, null);
        }
    }

    /**
     * EXEC CICS READ. Through a path with non-unique keys, the first record is returned with
     * DUPKEY when more records have the same key.
     */
    public abstract Read read(CicsFile file, String ridfld);

    /** EXEC CICS READ UPDATE: the record stays locked until the unit of work ends. */
    public final Read readUpdate(CicsFile file, String ridfld) {
        Read read = readLocked(file, ridfld);
        if (read.record() != null) {
            held.put(file, keyOf(file, read.record()));
        }
        return read;
    }

    /** EXEC CICS WRITE: DUPREC when the key exists. */
    public abstract Resp write(CicsFile file, String record);

    /** EXEC CICS REWRITE: INVREQ unless {@link #readUpdate} holds the record with this key. */
    public final Resp rewrite(CicsFile file, String record) {
        if (!keyOf(file, record).equals(held.get(file))) {
            return Resp.INVREQ;
        }
        held.remove(file);
        return replace(file, record);
    }

    /** EXEC CICS DELETE without RIDFLD: INVREQ unless {@link #readUpdate} holds a record. */
    public final Resp delete(CicsFile file) {
        String key = held.remove(file);
        return key == null ? Resp.INVREQ : remove(file, key);
    }

    protected abstract Read readLocked(CicsFile file, String ridfld);

    protected abstract Resp replace(CicsFile file, String record);

    protected abstract Resp remove(CicsFile file, String key);

    /** First record with a key equal to or greater than {@code key} (greater only when {@code exclusive}), or null. */
    protected abstract String atOrAfter(CicsFile file, String key, boolean exclusive);

    /** Last record with a key lower than {@code key}, or null; a null key means the end of the file. */
    protected abstract String before(CicsFile file, String key);

    /** EXEC CICS SYNCPOINT. */
    public final void syncpoint() {
        held.clear();
        commit();
    }

    /** EXEC CICS SYNCPOINT ROLLBACK. */
    public final void rollback() {
        held.clear();
        backOut();
    }

    protected abstract void commit();

    protected abstract void backOut();

    /** EXEC CICS STARTBR (GTEQ, full key). */
    public final Browse startBrowse(CicsFile file, String ridfld) {
        return new Browse(this, file, ridfld);
    }

    public static String keyOf(CicsFile file, String record) {
        int offset = file.dataSet().keyOffset();
        return record.substring(offset, offset + file.dataSet().keyLength());
    }
}
