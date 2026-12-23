package com.aws.carddemo.online;

import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.cics.Task;
import java.util.List;

/** The part COMEN01C and COADM01C have in common. */
abstract class MenuSupport extends OnlineSupport {

    /** One entry of COMEN02Y or COADM02Y. */
    record Option(String name, String program) {
    }

    private final List<Option> options;

    MenuSupport(String program, String transid, String mapset, List<Option> options) {
        super(program, transid, mapset);
        this.options = options;
    }

    @Override
    void procedureDivision() {
        if (noCommarea()) {
            throw returnToSignonScreen();
        }
        loadCommarea();
        if (!reenter()) {
            setReenter();
            map.lowValues();
            sendMenuScreen();
            return;
        }
        receiveMap();
        switch (task.aid()) {
            case ENTER -> processEnterKey();
            case PF3 -> {
                commarea.text(Cocom01y.CDEMO_TO_PROGRAM, "COSGN00C");
                throw returnToSignonScreen();
            }
            default -> {
                error(null, CCDA_MSG_INVALID_KEY);
                sendMenuScreen();
            }
        }
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        String option = map.get("OPTION");
        int idx = option.length();
        while (option.charAt(idx - 1) == ' ' && idx > 1) {
            idx--;
        }
        // WS-OPTION-X is JUSTIFIED RIGHT and its spaces become zeros.
        String wsOption = Text.toUnsignedInteger(option.substring(0, idx), 2);
        map.set("OPTION", wsOption);
        if (!Text.isNumeric(wsOption) || Integer.parseInt(wsOption) > options.size() || wsOption.equals("00")) {
            error(null, "Please enter a valid option number...");
            sendMenuScreen();
        }
        if (!errFlg) {
            select(options.get(Integer.parseInt(wsOption) - 1));
            sendMenuScreen();
        }
    }

    /** Transfers control to the program of the option, or leaves a message and returns. */
    abstract void select(Option option);

    final void prepareTransfer() {
        commarea.text(Cocom01y.CDEMO_FROM_TRANID, wsTranid);
        commarea.text(Cocom01y.CDEMO_FROM_PROGRAM, wsPgmname);
        commarea.num(Cocom01y.CDEMO_PGM_CONTEXT, 0);
    }

    final Task.Exit transferTo(Option option) {
        prepareTransfer();
        return task.xctl(option.program(), commarea.raw());
    }

    /** RETURN-TO-SIGNON-SCREEN: no COMMAREA is passed, so the sign-on program starts anew. */
    private Task.Exit returnToSignonScreen() {
        if (Text.isBlank(commarea.text(Cocom01y.CDEMO_TO_PROGRAM))) {
            commarea.text(Cocom01y.CDEMO_TO_PROGRAM, "COSGN00C");
        }
        return task.xctl(commarea.text(Cocom01y.CDEMO_TO_PROGRAM), null);
    }

    /** SEND-MENU-SCREEN with BUILD-MENU-OPTIONS. */
    private void sendMenuScreen() {
        for (int i = 1; i <= options.size(); i++) {
            map.set(String.format("OPTN%03d", i), String.format("%02d. %s", i, options.get(i - 1).name()));
        }
        sendMap();
    }
}
