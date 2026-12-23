package com.aws.carddemo.batch;

import java.util.List;

/** Where data sets are kept between jobs. */
public interface RecordStore {

    /** For a generation data group: whether it has a generation, which is the relative generation (0). */
    boolean exists(DataSet ds);

    /** All records of a data set, each at its full record length, in file order. For a generation data group: of the latest generation. */
    List<String> read(DataSet ds);

    /**
     * Replaces the content of a data set. For a generation data group: adds a generation, and deletes the
     * oldest ones beyond {@link DataSet#generationLimit()}.
     */
    void write(DataSet ds, List<String> records);

    /** Deletes a sequential data set, if it exists. */
    void delete(DataSet ds);

    /** The generations of a generation data group, oldest first. */
    List<Generation> generations(DataSet ds);

    /** All records of one generation. */
    List<String> read(DataSet ds, Generation generation);
}
