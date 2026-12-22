package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.bms.FieldAttribute;
import com.aws.carddemo.cics.Aid;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Cocom01y;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;

/** COACTVWC (transaction CAVW, map COACTVW): shows an account and its customer. */
public final class Coactvwc extends AccountSupport {

    private static final Layout WS_THIS_PROGCOMMAREA;

    static {
        Layout.Builder b = Layout.builder("WS-THIS-PROGCOMMAREA");
        b.x("CA-FROM-PROGRAM", 8);
        b.x("CA-FROM-TRANID", 4);
        WS_THIS_PROGCOMMAREA = b.build(12);
    }

    private static final String WS_PROMPT_FOR_INPUT = "Enter or update id of account to display";

    public Coactvwc() {
        super("COACTVWC", "CAVW", "COACTVW", WS_THIS_PROGCOMMAREA, " Cross ref file.  Resp:");
    }

    /** 0000-MAIN. */
    @Override
    void procedureDivision() {
        if (!noCommarea()) {
            loadBothCommareas();
        }
        ccardAid = task.aid().folded() == Aid.PF3 ? Aid.PF3 : Aid.ENTER;
        if (ccardAid == Aid.PF3) {
            throw exitToCaller();
        }
        if (reenter()) {
            processInputs();
            if (!inputError) {
                wsInfoMsg = "";
                readAccount(commarea.text(Cocom01y.CDEMO_ACCT_ID));
            }
        }
        sendMapPara();
    }

    /** 2000-PROCESS-INPUTS. */
    private void processInputs() {
        receiveMap();
        acctFilter = Flag.VALID;
        ccAcctId = received("ACCTSID");
        editAccount();
        if (acctFilter == Flag.BLANK) {
            returnMsg(NO_INPUT_RECEIVED);
        }
    }

    /** 2210-EDIT-ACCOUNT. */
    private void editAccount() {
        if (Text.isBlank(ccAcctId)) {
            inputError = true;
            acctFilter = Flag.BLANK;
            commarea.num(Cocom01y.CDEMO_ACCT_ID, 0);
        } else if (!Text.isNumeric(ccAcctId) || isZero(ccAcctId)) {
            inputError = true;
            acctFilter = Flag.NOT_OK;
            firstMsg("Account Filter must  be a non-zero 11 digit number");
            commarea.num(Cocom01y.CDEMO_ACCT_ID, 0);
        } else {
            commarea.text(Cocom01y.CDEMO_ACCT_ID, ccAcctId);
            acctFilter = Flag.VALID;
        }
    }

    /** 1000-SEND-MAP. */
    private void sendMapPara() {
        screenInit();
        setupScreenVars();
        setupScreenAttrs();
        setReenter();
        sendScreen();
    }

    /** 1200-SETUP-SCREEN-VARS. */
    private void setupScreenVars() {
        if (!noCommarea()) {
            if (acctFilter != Flag.BLANK) {
                map.set("ACCTSID", ccAcctId);
            }
            if (foundAcct || foundCust) {
                acct("ACSTTUS", Cvact01y.ACCT_ACTIVE_STATUS);
                amount("ACURBAL", Cvact01y.ACCT_CURR_BAL);
                amount("ACRDLIM", Cvact01y.ACCT_CREDIT_LIMIT);
                amount("ACSHLIM", Cvact01y.ACCT_CASH_CREDIT_LIMIT);
                amount("ACRCYCR", Cvact01y.ACCT_CURR_CYC_CREDIT);
                amount("ACRCYDB", Cvact01y.ACCT_CURR_CYC_DEBIT);
                acct("ADTOPEN", Cvact01y.ACCT_OPEN_DATE);
                acct("AEXPDT", Cvact01y.ACCT_EXPIRAION_DATE);
                acct("AREISDT", Cvact01y.ACCT_REISSUE_DATE);
                acct("AADDGRP", Cvact01y.ACCT_GROUP_ID);
            }
            if (foundCust) {
                cust("ACSTNUM", Cvcus01y.CUST_ID);
                String ssn = customerRecord.text(Cvcus01y.CUST_SSN);
                map.set("ACSTSSN", ssn.substring(0, 3) + "-" + ssn.substring(3, 5) + "-" + ssn.substring(5, 9));
                cust("ACSTFCO", Cvcus01y.CUST_FICO_CREDIT_SCORE);
                cust("ACSTDOB", Cvcus01y.CUST_DOB_YYYY_MM_DD);
                cust("ACSFNAM", Cvcus01y.CUST_FIRST_NAME);
                cust("ACSMNAM", Cvcus01y.CUST_MIDDLE_NAME);
                cust("ACSLNAM", Cvcus01y.CUST_LAST_NAME);
                cust("ACSADL1", Cvcus01y.CUST_ADDR_LINE_1);
                cust("ACSADL2", Cvcus01y.CUST_ADDR_LINE_2);
                cust("ACSCITY", Cvcus01y.CUST_ADDR_LINE_3);
                cust("ACSSTTE", Cvcus01y.CUST_ADDR_STATE_CD);
                cust("ACSZIPC", Cvcus01y.CUST_ADDR_ZIP);
                cust("ACSCTRY", Cvcus01y.CUST_ADDR_COUNTRY_CD);
                cust("ACSPHN1", Cvcus01y.CUST_PHONE_NUM_1);
                cust("ACSPHN2", Cvcus01y.CUST_PHONE_NUM_2);
                cust("ACSGOVT", Cvcus01y.CUST_GOVT_ISSUED_ID);
                cust("ACSEFTC", Cvcus01y.CUST_EFT_ACCOUNT_ID);
                cust("ACSPFLG", Cvcus01y.CUST_PRI_CARD_HOLDER_IND);
            }
        }
        if (wsInfoMsg.isEmpty()) {
            wsInfoMsg = WS_PROMPT_FOR_INPUT;
        }
        setMessages();
    }

    private void acct(String field, Field item) {
        map.set(field, accountRecord.text(item));
    }

    private void amount(String field, Field item) {
        map.set(field, AMOUNT.format(accountRecord.num(item)));
    }

    private void cust(String field, Field item) {
        map.set(field, customerRecord.text(item));
    }

    /** 1300-SETUP-SCREEN-ATTRS. */
    private void setupScreenAttrs() {
        map.attribute("ACCTSID", FieldAttribute.DFHBMFSE);
        map.cursor("ACCTSID");
        map.color("ACCTSID", Color.DEFAULT);
        if (acctFilter == Flag.NOT_OK) {
            map.color("ACCTSID", Color.RED);
        }
        if (acctFilter == Flag.BLANK && reenter()) {
            map.set("ACCTSID", "*");
            map.color("ACCTSID", Color.RED);
        }
        map.color("INFOMSG", Color.NEUTRAL);
    }
}
