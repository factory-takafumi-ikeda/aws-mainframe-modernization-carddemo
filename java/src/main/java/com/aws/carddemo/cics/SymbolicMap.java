package com.aws.carddemo.cics;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.bms.FieldAttribute;
import com.aws.carddemo.bms.MapDefinition;
import com.aws.carddemo.bms.MapField;
import com.aws.carddemo.cobol.Text;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The symbolic map of a program ({@code COPY COBIL00}). The input and output views redefine
 * the same storage, so {@code ACTIDINI} and {@code ACTIDINO} are one item here: {@link #get}
 * and {@link #set}. The xxxxL, xxxxA and xxxxC items are {@link #cursor}, {@link #attribute}
 * and {@link #color}.
 */
public final class SymbolicMap {

    static final class Item {
        final MapField definition;
        String data;
        int length;
        FieldAttribute attribute;
        Color color;

        Item(MapField definition) {
            this.definition = definition;
            clear();
        }

        void clear() {
            data = Text.lowValues(definition.length());
            length = 0;
            attribute = null;
            color = null;
        }
    }

    private final MapDefinition definition;
    private final Map<String, Item> items = new LinkedHashMap<>();

    public SymbolicMap(MapDefinition definition) {
        this.definition = definition;
        definition.named().values().forEach(f -> items.put(f.name(), new Item(f)));
    }

    public MapDefinition definition() {
        return definition;
    }

    Map<String, Item> items() {
        return items;
    }

    private Item item(String name) {
        Item i = items.get(name);
        if (i == null) {
            throw new IllegalArgumentException(definition.map() + " has no field " + name);
        }
        return i;
    }

    /** MOVE LOW-VALUES TO the whole map: data, lengths, attributes and colors. */
    public void lowValues() {
        items.values().forEach(Item::clear);
    }

    /** The xxxxI item, always at its full length. */
    public String get(String field) {
        return item(field).data;
    }

    /** MOVE {@code value} TO the xxxxI or xxxxO item. */
    public void set(String field, String value) {
        Item i = item(field);
        i.data = Text.move(value, i.definition.length());
    }

    /** MOVE LOW-VALUES TO the xxxxI or xxxxO item. */
    public void setLowValues(String field) {
        Item i = item(field);
        i.data = Text.lowValues(i.definition.length());
    }

    /** MOVE SPACES TO each item. */
    public void spaces(String... fields) {
        for (String f : fields) {
            set(f, "");
        }
    }

    /** MOVE -1 TO the xxxxL item: SEND MAP CURSOR puts the cursor there. */
    public void cursor(String field) {
        item(field).length = -1;
    }

    /** The xxxxL item. */
    public int length(String field) {
        return item(field).length;
    }

    /** MOVE to the xxxxA item. */
    public void attribute(String field, FieldAttribute attribute) {
        item(field).attribute = attribute;
    }

    /** MOVE to the xxxxC item. */
    public void color(String field, Color color) {
        item(field).color = color;
    }

    public boolean isBlank(String field) {
        return Text.isBlank(get(field));
    }
}
