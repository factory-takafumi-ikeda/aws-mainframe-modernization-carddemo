package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.record.Layout;

/** The search key checks and messages that COCRDSLC and COCRDUPC have in common; COCRDLIC shares the texts. */
abstract class CardSupport extends AccountCardSupport {

    static final String WS_PROMPT_FOR_INPUT = "Please enter Account and Card Number";
    static final String DID_NOT_FIND_ACCTCARD_COMBO = "Did not find cards for this search condition";
    static final String ACCT_NOT_NUMERIC = "ACCOUNT FILTER,IF SUPPLIED MUST BE A 11 DIGIT NUMBER";
    static final String CARD_NOT_NUMERIC = "CARD ID FILTER,IF SUPPLIED MUST BE A 16 DIGIT NUMBER";

    CardSupport(String program, String transid, String mapset, Layout progCommarea) {
        super(program, transid, mapset, progCommarea);
    }

    /** EDIT-ACCOUNT. */
    final void editAccount() {
        if (Text.isBlank(ccAcctId) || isZero(ccAcctId)) {
            inputError = true;
            acctFilter = Flag.BLANK;
            firstMsg("Account number not provided");
            commarea.num(Cocom01y.CDEMO_ACCT_ID, 0);
        } else if (!Text.isNumeric(ccAcctId)) {
            inputError = true;
            acctFilter = Flag.NOT_OK;
            firstMsg(ACCT_NOT_NUMERIC);
            commarea.num(Cocom01y.CDEMO_ACCT_ID, 0);
        } else {
            commarea.text(Cocom01y.CDEMO_ACCT_ID, ccAcctId);
            acctFilter = Flag.VALID;
        }
    }

    /** EDIT-CARD. */
    final void editCard() {
        if (Text.isBlank(ccCardNum) || isZero(ccCardNum)) {
            inputError = true;
            cardFilter = Flag.BLANK;
            firstMsg("Card number not provided");
            commarea.num(Cocom01y.CDEMO_CARD_NUM, 0);
        } else if (!Text.isNumeric(ccCardNum)) {
            inputError = true;
            cardFilter = Flag.NOT_OK;
            firstMsg(CARD_NOT_NUMERIC);
            commarea.num(Cocom01y.CDEMO_CARD_NUM, 0);
        } else {
            commarea.text(Cocom01y.CDEMO_CARD_NUM, ccCardNum);
            cardFilter = Flag.VALID;
        }
    }

    /** Red for a wrong search key; a red '*' for a missing one, but not on the first display. */
    final void markKeyField(String field, Flag flag) {
        if (flag == Flag.NOT_OK) {
            map.color(field, Color.RED);
        } else if (flag == Flag.BLANK && reenter()) {
            map.set(field, "*");
            map.color(field, Color.RED);
        }
    }

    static boolean wrong(Flag flag) {
        return flag == Flag.NOT_OK || flag == Flag.BLANK;
    }
}
