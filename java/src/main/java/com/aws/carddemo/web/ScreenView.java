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
    record Item(String name, String label, String value, int row, int column, int length, String style, boolean input,
            boolean password, boolean numeric, boolean focus) {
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
            Color color = cell == null ? f.color() : cell.color();
            String style = color.cssClass() + (attribute.bright() ? " bright" : "") + (input || f.underline() ? " underline" : "");
            items.add(new Item(f.name(), input ? label(items, f) : null, input ? inputValue(cell, attribute) : text.stripTrailing(),
                    f.row() - 1, f.column(), f.length(), style, input, attribute.dark(), attribute.numeric(),
                    input && f.name().equals(screen.cursorField())));
        }
        Screen.Cell program = screen.cell("PGMNAME");
        return new ScreenView(program == null ? "" : program.value(), null, items, List.copyOf(keys.values()));
    }

    /** The underscores in the password field of COSGN00 only mark where to type. */
    private static String inputValue(Screen.Cell cell, FieldAttribute attribute) {
        return attribute.dark() && cell.value().equals(cell.definition().initial()) ? "" : cell.value();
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
