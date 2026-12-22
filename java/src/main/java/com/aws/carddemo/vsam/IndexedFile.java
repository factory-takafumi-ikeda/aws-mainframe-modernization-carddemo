package com.aws.carddemo.vsam;

import com.aws.carddemo.cobol.Ebcdic;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * A VSAM key-sequenced data set held in memory. Keys are ordered in the EBCDIC collating
 * sequence, as on z/OS. An optional non-unique alternate index returns, for a given alternate
 * key, the record with the lowest prime key (BLDINDEX order).
 */
public final class IndexedFile {

    private final String name;
    private final int recordLength;
    private final int keyOffset;
    private final int keyLength;
    private final int altOffset;
    private final int altLength;
    private final TreeMap<String, String> records = new TreeMap<>(Ebcdic.ORDER);
    private final TreeMap<String, TreeSet<String>> alternate = new TreeMap<>(Ebcdic.ORDER);

    public IndexedFile(String name, int recordLength, int keyOffset, int keyLength) {
        this(name, recordLength, keyOffset, keyLength, -1, 0);
    }

    public IndexedFile(String name, int recordLength, int keyOffset, int keyLength, int altOffset, int altLength) {
        this.name = name;
        this.recordLength = recordLength;
        this.keyOffset = keyOffset;
        this.keyLength = keyLength;
        this.altOffset = altOffset;
        this.altLength = altLength;
    }

    public String name() {
        return name;
    }

    public int recordLength() {
        return recordLength;
    }

    public int keyLength() {
        return keyLength;
    }

    public String keyOf(String record) {
        return record.substring(keyOffset, keyOffset + keyLength);
    }

    /** Pads or cuts a key value to the key length, as MOVE to the RECORD KEY field would. */
    public String normalizeKey(String key) {
        if (key.length() >= keyLength) {
            return key.substring(0, keyLength);
        }
        return key + " ".repeat(keyLength - key.length());
    }

    /** Random READ; empty means status 23 (INVALID KEY). */
    public Optional<String> read(String key) {
        return Optional.ofNullable(records.get(normalizeKey(key)));
    }

    /** READ ... KEY IS alternate key; empty means status 23. */
    public Optional<String> readByAlternate(String altKey) {
        if (altOffset < 0) {
            throw new IllegalStateException(name + " has no alternate index");
        }
        String k = altKey.length() >= altLength ? altKey.substring(0, altLength) : altKey + " ".repeat(altLength - altKey.length());
        TreeSet<String> primaries = alternate.get(k);
        return primaries == null || primaries.isEmpty() ? Optional.empty() : Optional.of(records.get(primaries.first()));
    }

    /** All records with the given alternate key, in prime key order. */
    public List<String> readAllByAlternate(String altKey) {
        TreeSet<String> primaries = alternate.get(altKey);
        if (primaries == null) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        primaries.forEach(p -> out.add(records.get(p)));
        return out;
    }

    /** WRITE; false means status 22 (duplicate key). */
    public boolean write(String record) {
        String r = fit(record);
        String key = keyOf(r);
        if (records.containsKey(key)) {
            return false;
        }
        records.put(key, r);
        indexAlternate(key, r);
        return true;
    }

    /** REWRITE; false means status 23 (record not found). */
    public boolean rewrite(String record) {
        String r = fit(record);
        String key = keyOf(r);
        String old = records.get(key);
        if (old == null) {
            return false;
        }
        unindexAlternate(key, old);
        records.put(key, r);
        indexAlternate(key, r);
        return true;
    }

    /** DELETE; false means status 23. */
    public boolean delete(String key) {
        String k = normalizeKey(key);
        String old = records.remove(k);
        if (old == null) {
            return false;
        }
        unindexAlternate(k, old);
        return true;
    }

    /** Records in key order (read-only view), for sequential access and browsing (STARTBR/READNEXT/READPREV). */
    public NavigableMap<String, String> records() {
        return Collections.unmodifiableNavigableMap(records);
    }

    public int size() {
        return records.size();
    }

    /** Loads records as IDCAMS REPRO would; a duplicate key is an error. */
    public void load(Iterable<String> input) {
        for (String r : input) {
            if (!write(r)) {
                throw new IllegalArgumentException(name + ": duplicate key '" + keyOf(fit(r)) + "' in input");
            }
        }
    }

    public void clear() {
        records.clear();
        alternate.clear();
    }

    private String fit(String record) {
        if (record.length() == recordLength) {
            return record;
        }
        if (record.length() > recordLength) {
            return record.substring(0, recordLength);
        }
        return record + " ".repeat(recordLength - record.length());
    }

    private void indexAlternate(String key, String record) {
        if (altOffset >= 0) {
            alternate.computeIfAbsent(record.substring(altOffset, altOffset + altLength), k -> new TreeSet<>(Ebcdic.ORDER)).add(key);
        }
    }

    private void unindexAlternate(String key, String record) {
        if (altOffset >= 0) {
            String ak = record.substring(altOffset, altOffset + altLength);
            TreeSet<String> s = alternate.get(ak);
            if (s != null) {
                s.remove(key);
                if (s.isEmpty()) {
                    alternate.remove(ak);
                }
            }
        }
    }

    @Override
    public String toString() {
        return name + records.size();
    }

    Map<String, String> snapshot() {
        return new TreeMap<>(records);
    }
}
