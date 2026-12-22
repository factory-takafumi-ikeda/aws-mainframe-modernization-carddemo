package com.aws.carddemo.batch;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One generation of a generation data group. The latest one has the plain name of the data set
 * ({@code transact.bkup.txt}); the others have their number in it ({@code transact.bkup.G0001V00.txt}).
 *
 * @param number the number in the absolute generation name GnnnnV00
 * @param storedName the name under which the store keeps it
 */
public record Generation(DataSet dataSet, int number, String storedName, Instant written) {

    private static final Pattern NUMBER = Pattern.compile("G(\\d{4,9})V00");

    /** The name with the number, also for the latest generation. */
    public String absoluteName() {
        return absoluteName(dataSet, number);
    }

    static String absoluteName(DataSet ds, int number) {
        int dot = ds.fileName().lastIndexOf('.');
        return ds.fileName().substring(0, dot) + String.format(".G%04dV00", number) + ds.fileName().substring(dot);
    }

    /** The generations of {@code ds} among the stored names, oldest first. */
    public static List<Generation> of(DataSet ds, Map<String, Instant> stored) {
        List<Generation> generations = new ArrayList<>();
        stored.forEach((name, written) -> {
            Matcher m = NUMBER.matcher(name);
            if (m.find() && name.equals(absoluteName(ds, Integer.parseInt(m.group(1))))) {
                generations.add(new Generation(ds, Integer.parseInt(m.group(1)), name, written));
            }
        });
        generations.sort(Comparator.comparingInt(Generation::number));
        if (stored.containsKey(ds.fileName())) {
            int number = generations.isEmpty() ? 1 : generations.getLast().number() + 1;
            generations.add(new Generation(ds, number, ds.fileName(), stored.get(ds.fileName())));
        }
        return generations;
    }

    /** Makes room for a new latest generation: deletes the oldest beyond the limit and renames the latest. */
    public static void roll(DataSet ds, List<Generation> generations, Consumer<String> delete, BiConsumer<String, String> rename) {
        int surplus = generations.size() + 1 - ds.generationLimit();
        for (Generation g : generations.subList(0, Math.max(0, surplus))) {
            delete.accept(g.storedName());
        }
        if (!generations.isEmpty() && generations.getLast().storedName().equals(ds.fileName())) {
            rename.accept(ds.fileName(), generations.getLast().absoluteName());
        }
    }
}
