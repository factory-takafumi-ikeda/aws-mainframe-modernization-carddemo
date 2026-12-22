package com.aws.carddemo.record;

import com.aws.carddemo.cobol.Pic;

/**
 * One elementary item of a copybook: its COBOL name, position in the record (0-based offset)
 * and length. {@code pic} is set for numeric USAGE DISPLAY items and null for PIC X items.
 */
public record Field(String name, int offset, int length, Pic pic) {

    public boolean numeric() {
        return pic != null;
    }

    public int end() {
        return offset + length;
    }
}
