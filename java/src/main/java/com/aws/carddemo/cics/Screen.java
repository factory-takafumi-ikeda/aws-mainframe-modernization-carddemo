package com.aws.carddemo.cics;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.bms.FieldAttribute;
import com.aws.carddemo.bms.MapDefinition;
import com.aws.carddemo.bms.MapField;
import com.aws.carddemo.cobol.Text;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The 3270 screen buffer: what the user sees, and what a RECEIVE MAP returns to the program.
 */
public final class Screen {

    /** The current content and attributes of one named field. */
    public static final class Cell {
        private final MapField definition;
        private String data;
        private FieldAttribute attribute;
        private Color color;

        private Cell(MapField definition) {
            this.definition = definition;
            this.attribute = definition.attribute();
            this.color = definition.color();
            this.data = definition.initial() == null
                    ? Text.lowValues(definition.length())
                    : Text.move(definition.initial(), definition.length());
        }

        public MapField definition() {
            return definition;
        }

        public FieldAttribute attribute() {
            return attribute;
        }

        public Color color() {
            return color;
        }

        /** The visible characters; X'00' shows as a blank. */
        public String shown() {
            return data.replace('\0', ' ');
        }

        public String value() {
            return shown().stripTrailing();
        }
    }

    private MapDefinition map;
    private final Map<String, Cell> cells = new LinkedHashMap<>();
    private String cursorField;
    private String text;

    public MapDefinition map() {
        return map;
    }

    /** Named fields; empty after SEND TEXT. */
    public Map<String, Cell> cells() {
        return cells;
    }

    public Cell cell(String name) {
        return cells.get(name);
    }

    public String cursorField() {
        return cursorField;
    }

    /** The message of SEND TEXT, or null when a map is shown. */
    public String text() {
        return text;
    }

    void sendText(String message) {
        map = null;
        cells.clear();
        cursorField = null;
        text = message;
    }

    /**
     * SEND MAP. A field whose symbolic item starts with X'00' shows the INITIAL value of the
     * physical map, or, without ERASE, keeps what is on the screen; an attribute or color of
     * X'00' keeps the one of the physical map.
     */
    void sendMap(SymbolicMap symbolic, boolean erase) {
        MapDefinition definition = symbolic.definition();
        Map<String, Cell> previous = !erase && map == definition ? new LinkedHashMap<>(cells) : Map.of();
        map = definition;
        text = null;
        cells.clear();
        cursorField = null;
        for (SymbolicMap.Item item : symbolic.items().values()) {
            MapField f = item.definition;
            Cell cell = new Cell(f);
            if (item.data.isEmpty() || item.data.charAt(0) != 0) {
                cell.data = item.data;
            } else if (f.initial() == null && previous.containsKey(f.name())) {
                cell.data = previous.get(f.name()).data;
            }
            if (item.attribute != null) {
                cell.attribute = item.attribute;
            }
            if (item.color != null) {
                cell.color = item.color;
            }
            if (item.length == -1 && cursorField == null) {
                cursorField = f.name();
            }
            cells.put(f.name(), cell);
        }
        if (cursorField == null) {
            definition.named().values().stream().filter(MapField::initialCursor).findFirst().ifPresent(f -> cursorField = f.name());
        }
    }

    /**
     * The user erases unprotected fields and types new text into them, which sets their
     * modified data tags even when the text is the same as before.
     */
    void type(Map<String, String> typed) {
        typed.forEach((name, value) -> {
            Cell cell = cells.get(name);
            if (cell == null || cell.attribute.isProtected()) {
                return;
            }
            String v = value.length() > cell.definition.length() ? value.substring(0, cell.definition.length()) : value;
            cell.data = v + Text.lowValues(cell.definition.length() - v.length());
            FieldAttribute a = cell.attribute;
            cell.attribute = new FieldAttribute(a.isProtected(), a.numeric(), a.autoSkip(), a.bright(), a.dark(), true);
        });
    }

    /**
     * RECEIVE MAP: fields with the modified data tag are transmitted without their X'00'
     * characters and padded as JUSTIFY says; the others arrive as LOW-VALUES with length 0.
     * Returns false (MAPFAIL) when no field is transmitted.
     */
    boolean receiveMap(SymbolicMap into) {
        if (map != into.definition()) {
            return false;
        }
        boolean any = false;
        Map<String, String> transmitted = new LinkedHashMap<>();
        for (Cell cell : cells.values()) {
            if (cell.attribute.modified()) {
                transmitted.put(cell.definition.name(), cell.data.replace("\0", ""));
                any = true;
            }
        }
        if (!any) {
            return false;
        }
        into.lowValues();
        for (SymbolicMap.Item item : into.items().values()) {
            String data = transmitted.get(item.definition.name());
            if (data == null || data.isEmpty()) {
                continue;
            }
            MapField f = item.definition;
            item.length = data.length();
            if (f.justifyRight()) {
                String fill = f.fillZero() ? "0" : " ";
                String significant = data.stripTrailing();
                item.data = significant.isEmpty() ? data + " ".repeat(f.length() - data.length())
                        : fill.repeat(f.length() - significant.length()) + significant;
            } else {
                item.data = Text.move(data, f.length());
            }
        }
        return true;
    }
}
