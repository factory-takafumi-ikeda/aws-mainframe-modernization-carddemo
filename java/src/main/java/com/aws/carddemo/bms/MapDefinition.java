package com.aws.carddemo.bms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A BMS map (DFHMDI) with its fields in screen order. */
public final class MapDefinition {

    private final String mapset;
    private final String map;
    private final List<MapField> fields;
    private final Map<String, MapField> named = new LinkedHashMap<>();

    MapDefinition(String mapset, String map, List<MapField> fields) {
        this.mapset = mapset;
        this.map = map;
        this.fields = Collections.unmodifiableList(new ArrayList<>(fields));
        fields.stream().filter(MapField::named).forEach(f -> named.put(f.name(), f));
    }

    public String mapset() {
        return mapset;
    }

    public String map() {
        return map;
    }

    /** Every DFHMDF of the map, constants included. */
    public List<MapField> fields() {
        return fields;
    }

    public Map<String, MapField> named() {
        return Collections.unmodifiableMap(named);
    }

    public MapField field(String name) {
        MapField f = named.get(name);
        if (f == null) {
            throw new IllegalArgumentException(map + " has no field " + name);
        }
        return f;
    }
}
