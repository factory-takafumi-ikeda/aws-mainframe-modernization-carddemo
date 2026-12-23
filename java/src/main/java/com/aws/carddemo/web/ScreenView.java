package com.aws.carddemo.web;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.bms.FieldAttribute;
import com.aws.carddemo.bms.MapField;
import com.aws.carddemo.cics.Screen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A 3270 screen for the page template: its texts and input fields, and the keys its last line offers. */
record ScreenView(String program, String message, List<Item> items, List<Key> keys) {

    /** {@code row} and {@code column} count from 0 and point at the first character. */
    record Item(String name, String label, String value, int row, int column, int length, int maxLength, String style,
            boolean input, boolean password, boolean numeric, boolean selectOnFocus, boolean focus) {
    }

    record Key(String aid, String key, String label) {
    }

    private static final Pattern KEY = Pattern.compile("(ENTER|F\\d+)=(.+?)(?=\\s+(?:ENTER|F\\d+)=|$)");

    static ScreenView of(Screen screen) {
        if (screen.map() == null) {
            return new ScreenView("", screen.text(), List.of(), List.of(new Key("ENTER", "Enter", "Sign on")));
        }
        List<Item> items = new ArrayList<>();
        Map<String, Key> keys = new LinkedHashMap<>();
        keys.put("ENTER", new Key("ENTER", "Enter", "Continue"));
        for (MapField f : screen.map().fields().stream().sorted(Comparator.comparing(MapField::row).thenComparing(MapField::column)).toList()) {
            Screen.Cell cell = f.named() ? screen.cell(f.name()) : null;
            FieldAttribute attribute = cell == null ? f.attribute() : cell.attribute();
            boolean input = cell != null && !attribute.isProtected();
            String text = cell == null ? f.initial() == null ? "" : f.initial() : cell.shown();
            if (!input && (text.isBlank() || attribute.dark())) {
                continue;
            }
            if (!input && text.stripLeading().matches("(ENTER|F\\d+)=.*")) {
                keys(text.strip(), keys);
                continue;
            }
            boolean hiddenInitial = input && hasHiddenInitial(cell);
            Color color = cell == null ? f.color() : cell.color();
            String style = color.cssClass() + (attribute.bright() ? " bright" : "") + (input || f.underline() ? " underline" : "");
            items.add(new Item(f.name(), input ? label(items, f) : null, input ? cell.value() : text.stripTrailing(),
                    f.row() - 1, f.column(), f.length(), hiddenInitial ? 2 * f.length() : f.length(), style, input, attribute.dark(),
                    attribute.numeric(), hiddenInitial,
                    input && f.name().equals(screen.cursorField())));
        }
        Screen.Cell program = screen.cell("PGMNAME");
        return new ScreenView(program == null ? "" : program.value(), null, items, List.copyOf(keys.values()));
    }

    /**
     * The password field of COSGN00 holds eight underscores that are sent when the user leaves it
     * alone. The page has to keep them, because a user who erases the field gets another message.
     */
    private static boolean hasHiddenInitial(Screen.Cell cell) {
        return cell.attribute().dark() && !cell.value().isEmpty() && cell.value().equals(cell.definition().initial());
    }

    /**
     * What the user typed into {@code cell}. A terminal types over a hidden initial value, a browser
     * inserts next to it unless the script of the page has selected it, so it is taken out again.
     */
    static String entered(Screen.Cell cell, String value) {
        if (hasHiddenInitial(cell)) {
            String initial = cell.value();
            for (int i = initial.length(); i >= 0 && value.length() > initial.length(); i--) {
                if (value.startsWith(initial.substring(0, i)) && value.substring(i).endsWith(initial.substring(i))) {
                    return value.substring(i, value.length() - initial.length() + i);
                }
            }
        }
        return value;
    }

    private static void keys(String legend, Map<String, Key> keys) {
        Matcher m = KEY.matcher(legend);
        while (m.find()) {
            boolean enter = m.group(1).equals("ENTER");
            String aid = enter ? "ENTER" : "PF" + m.group(1).substring(1);
            keys.put(aid, new Key(aid, enter ? "Enter" : m.group(1), m.group(2).strip()));
        }
    }

    /** The text before the field, or for a field in a table, the text above it. */
    private static String label(List<Item> before, MapField f) {
        Item sameRow = null;
        Item above = null;
        for (Item i : before) {
            if (i.name() != null || i.value().matches("[-\\s:/()]*")) {
                continue;
            }
            if (i.row() == f.row() - 1) {
                sameRow = i;
            } else if (i.column() <= f.column() + f.length() && i.column() + i.length() > f.column()) {
                above = i;
            }
        }
        Item label = sameRow != null ? sameRow : above;
        return label == null ? f.name() : label.value().strip() + " (" + f.name() + ")";
    }
}
