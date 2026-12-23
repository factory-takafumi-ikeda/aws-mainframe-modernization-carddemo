package com.aws.carddemo.bms;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads the original BMS macro source ({@code app/bms/*.bms}, packaged as resources under
 * {@code /bms}), so the web screens keep the positions, constants, colors and attributes of
 * the 3270 maps without a second copy of them.
 */
public final class BmsParser {

    private static final Map<String, MapDefinition> CACHE = new ConcurrentHashMap<>();

    private BmsParser() {
    }

    /** The single map of a CardDemo mapset, for example {@code COBIL00}. */
    public static MapDefinition mapset(String mapset) {
        return CACHE.computeIfAbsent(mapset, BmsParser::load);
    }

    private static MapDefinition load(String mapset) {
        try (InputStream in = BmsParser.class.getResourceAsStream("/bms/" + mapset + ".bms")) {
            if (in == null) {
                throw new IllegalArgumentException("Unknown mapset " + mapset);
            }
            List<String> lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.ISO_8859_1)).lines().toList();
            return parse(mapset, lines);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static MapDefinition parse(String mapset, List<String> lines) {
        String map = null;
        List<MapField> fields = new ArrayList<>();
        for (String statement : statements(lines)) {
            String[] parts = splitStatement(statement);
            if (parts[1].equals("DFHMDI")) {
                map = parts[0];
            } else if (parts[1].equals("DFHMDF")) {
                fields.add(field(parts[0], operands(parts[2])));
            }
        }
        return new MapDefinition(mapset, map, fields);
    }

    /** Joins continued lines: column 72 is the continuation mark and continuation text starts in column 16. */
    private static List<String> statements(List<String> lines) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : lines) {
            if (line.startsWith("*") || line.isBlank()) {
                continue;
            }
            boolean continued = line.length() > 71 && line.charAt(71) != ' ';
            String body = line.length() > 71 ? line.substring(0, 71) : line;
            String part = current.isEmpty() ? body : body.length() > 15 ? body.substring(15) : "";
            String joined = current + part;
            current.setLength(0);
            current.append(insideQuotes(joined) ? joined : joined.stripTrailing());
            if (!continued) {
                out.add(current.toString());
                current.setLength(0);
            }
        }
        return out;
    }

    private static boolean insideQuotes(String s) {
        return s.chars().filter(c -> c == '\'').count() % 2 == 1;
    }

    private static String[] splitStatement(String s) {
        String label = "";
        int i = 0;
        if (s.charAt(0) != ' ') {
            i = s.indexOf(' ');
            i = i < 0 ? s.length() : i;
            label = s.substring(0, i);
        }
        String rest = s.substring(i).stripLeading();
        int sp = rest.indexOf(' ');
        return sp < 0 ? new String[] {label, rest, ""} : new String[] {label, rest.substring(0, sp), rest.substring(sp + 1).stripLeading()};
    }

    private static Map<String, String> operands(String s) {
        Map<String, String> out = new LinkedHashMap<>();
        int depth = 0;
        boolean quoted = false;
        int start = 0;
        for (int i = 0; i <= s.length(); i++) {
            char c = i < s.length() ? s.charAt(i) : ',';
            if (c == '\'') {
                quoted = !quoted;
            } else if (!quoted && c == '(') {
                depth++;
            } else if (!quoted && c == ')') {
                depth--;
            } else if (i == s.length() || !quoted && depth == 0 && c == ',') {
                String item = s.substring(start, i).strip();
                int eq = item.indexOf('=');
                if (eq > 0) {
                    out.put(item.substring(0, eq), item.substring(eq + 1));
                }
                start = i + 1;
            }
        }
        return out;
    }

    private static MapField field(String name, Map<String, String> ops) {
        List<String> pos = list(ops.get("POS"));
        FieldAttribute attribute = FieldAttribute.parse(list(ops.get("ATTRB")));
        List<String> justify = list(ops.get("JUSTIFY"));
        // Without JUSTIFY, a NUM field is right justified and zero filled; JUSTIFY=RIGHT alone also fills with zeros.
        boolean right = justify.contains("RIGHT") || justify.isEmpty() && attribute.numeric() && !attribute.autoSkip();
        boolean zero = right && !justify.contains("BLANK");
        String color = ops.get("COLOR");
        return new MapField(
                name.isEmpty() ? null : name,
                Integer.parseInt(pos.get(0)),
                Integer.parseInt(pos.get(1)),
                Integer.parseInt(ops.getOrDefault("LENGTH", "0")),
                attribute,
                color == null ? Color.DEFAULT : Color.valueOf(color),
                "UNDERLINE".equals(ops.get("HILIGHT")),
                list(ops.get("ATTRB")).contains("IC"),
                unquote(ops.get("INITIAL")),
                right,
                zero,
                ops.getOrDefault("VALIDN", "").contains("MUSTFILL"),
                unquote(ops.get("PICOUT")));
    }

    private static List<String> list(String operand) {
        if (operand == null) {
            return List.of();
        }
        String s = operand.startsWith("(") ? operand.substring(1, operand.length() - 1) : operand;
        return List.of(s.split(","));
    }

    private static String unquote(String s) {
        if (s == null) {
            return null;
        }
        return s.substring(1, s.length() - 1).replace("''", "'").replace("&&", "&");
    }
}
