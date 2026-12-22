package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.cobol.Text;
import java.util.List;

/** COMEN01C (transaction CM00, map COMEN01): main menu for regular users. */
public final class Comen01c extends MenuSupport {

    /** COMEN02Y. Every option has user type 'U', so the 'Admin Only' check of the program never applies. */
    private static final List<Option> OPTIONS = List.of(
            new Option("Account View", "COACTVWC"),
            new Option("Account Update", "COACTUPC"),
            new Option("Credit Card List", "COCRDLIC"),
            new Option("Credit Card View", "COCRDSLC"),
            new Option("Credit Card Update", "COCRDUPC"),
            new Option("Transaction List", "COTRN00C"),
            new Option("Transaction View", "COTRN01C"),
            new Option("Transaction Add", "COTRN02C"),
            new Option("Transaction Reports", "CORPT00C"),
            new Option("Bill Payment", "COBIL00C"),
            new Option("Pending Authorization View", "COPAUS0C"));

    public Comen01c() {
        super("COMEN01C", "CM00", "COMEN01", OPTIONS);
    }

    @Override
    void select(Option option) {
        // COPAUS0C belongs to the optional authorization module; the program asks CICS whether it is installed.
        if (option.program().equals("COPAUS0C") && !task.programInstalled(option.program())) {
            map.color("ERRMSG", Color.RED);
            wsMessage = "This option " + Text.upTo(Text.move(option.name(), 35), "  ") + " is not installed...";
            return;
        }
        throw transferTo(option);
    }
}
