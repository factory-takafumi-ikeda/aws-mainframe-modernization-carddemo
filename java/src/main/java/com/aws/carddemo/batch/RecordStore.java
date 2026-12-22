package com.aws.carddemo.batch;

import java.util.List;

/** Where data sets are kept between jobs. */
public interface RecordStore {

    boolean exists(DataSet ds);

    /** All records of a data set, each at its full record length, in file order. */
    List<String> read(DataSet ds);

    /** Replaces the content of a data set. */
    void write(DataSet ds, List<String> records);

    /** Deletes a sequential data set, if it exists. */
    void delete(DataSet ds);
}
