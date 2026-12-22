package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import java.util.List;

/** COADM01C (transaction CA00, map COADM01): menu for administrators. */
public final class Coadm01c extends MenuSupport {

    /** COADM02Y. */
    private static final List<Option> OPTIONS = List.of(
            new Option("User List (Security)", "COUSR00C"),
            new Option("User Add (Security)", "COUSR01C"),
            new Option("User Update (Security)", "COUSR02C"),
            new Option("User Delete (Security)", "COUSR03C"),
            new Option("Transaction Type List/Update (Db2)", "COTRTLIC"),
            new Option("Transaction Type Maintenance (Db2)", "COTRTUPC"));

    public Coadm01c() {
        super("COADM01C", "CA00", "COADM01", OPTIONS);
    }

    @Override
    void select(Option option) {
        // HANDLE CONDITION PGMIDERR(PGMIDERR-ERR-PARA): the Db2 options belong to an optional module.
        // The context is already 0 when the XCTL fails, so the next key shows the menu afresh.
        if (!task.programInstalled(option.program())) {
            prepareTransfer();
            map.color("ERRMSG", Color.GREEN);
            wsMessage = "This option is not installed ...";
            return;
        }
        throw transferTo(option);
    }
}
