package com.aws.carddemo.copybook;

import com.aws.carddemo.record.Field;
import com.aws.carddemo.record.Layout;
import com.aws.carddemo.record.Usage;

/** CVEXPORT: EXPORT-RECORD, 500 bytes, with one layout per record type (EXPORT-RECORD-DATA redefined). */
public final class Cvexport {

    /** The header items, the same in every record type. */
    public static final Field EXPORT_REC_TYPE;
    public static final Field EXPORT_TIMESTAMP;
    public static final Field EXPORT_SEQUENCE_NUM;
    public static final Field EXPORT_BRANCH_ID;
    public static final Field EXPORT_REGION_CODE;
    public static final Layout EXPORT_RECORD;

    static {
        Layout.Builder b = Layout.builder("EXPORT-RECORD");
        EXPORT_REC_TYPE = b.x("EXPORT-REC-TYPE", 1);
        EXPORT_TIMESTAMP = b.x("EXPORT-TIMESTAMP", 26);
        EXPORT_SEQUENCE_NUM = b.num("EXPORT-SEQUENCE-NUM", "9(9)", Usage.COMP);
        EXPORT_BRANCH_ID = b.x("EXPORT-BRANCH-ID", 4);
        EXPORT_REGION_CODE = b.x("EXPORT-REGION-CODE", 5);
        b.x("EXPORT-RECORD-DATA", 460);
        EXPORT_RECORD = b.build(500);
    }

    private static Layout.Builder data(String name) {
        Layout.Builder b = Layout.builder(name);
        b.filler(40);
        return b;
    }

    /** EXPORT-CUSTOMER-DATA. */
    public static final class Customer {
        private static final Layout.Builder B = data("EXPORT-CUSTOMER-DATA");
        public static final Field EXP_CUST_ID = B.num("EXP-CUST-ID", "9(09)", Usage.COMP);
        public static final Field EXP_CUST_FIRST_NAME = B.x("EXP-CUST-FIRST-NAME", 25);
        public static final Field EXP_CUST_MIDDLE_NAME = B.x("EXP-CUST-MIDDLE-NAME", 25);
        public static final Field EXP_CUST_LAST_NAME = B.x("EXP-CUST-LAST-NAME", 25);
        public static final Field EXP_CUST_ADDR_LINE_1 = B.x("EXP-CUST-ADDR-LINE-1", 50);
        public static final Field EXP_CUST_ADDR_LINE_2 = B.x("EXP-CUST-ADDR-LINE-2", 50);
        public static final Field EXP_CUST_ADDR_LINE_3 = B.x("EXP-CUST-ADDR-LINE-3", 50);
        public static final Field EXP_CUST_ADDR_STATE_CD = B.x("EXP-CUST-ADDR-STATE-CD", 2);
        public static final Field EXP_CUST_ADDR_COUNTRY_CD = B.x("EXP-CUST-ADDR-COUNTRY-CD", 3);
        public static final Field EXP_CUST_ADDR_ZIP = B.x("EXP-CUST-ADDR-ZIP", 10);
        public static final Field EXP_CUST_PHONE_NUM_1 = B.x("EXP-CUST-PHONE-NUM-1", 15);
        public static final Field EXP_CUST_PHONE_NUM_2 = B.x("EXP-CUST-PHONE-NUM-2", 15);
        public static final Field EXP_CUST_SSN = B.num("EXP-CUST-SSN", "9(09)");
        public static final Field EXP_CUST_GOVT_ISSUED_ID = B.x("EXP-CUST-GOVT-ISSUED-ID", 20);
        public static final Field EXP_CUST_DOB_YYYY_MM_DD = B.x("EXP-CUST-DOB-YYYY-MM-DD", 10);
        public static final Field EXP_CUST_EFT_ACCOUNT_ID = B.x("EXP-CUST-EFT-ACCOUNT-ID", 10);
        public static final Field EXP_CUST_PRI_CARD_HOLDER_IND = B.x("EXP-CUST-PRI-CARD-HOLDER-IND", 1);
        public static final Field EXP_CUST_FICO_CREDIT_SCORE = B.num("EXP-CUST-FICO-CREDIT-SCORE", "9(03)", Usage.COMP_3);
        static {
            B.filler(134);
        }
        public static final Layout LAYOUT = B.build(500);

        private Customer() {
        }
    }

    /** EXPORT-ACCOUNT-DATA. */
    public static final class Account {
        private static final Layout.Builder B = data("EXPORT-ACCOUNT-DATA");
        public static final Field EXP_ACCT_ID = B.num("EXP-ACCT-ID", "9(11)");
        public static final Field EXP_ACCT_ACTIVE_STATUS = B.x("EXP-ACCT-ACTIVE-STATUS", 1);
        public static final Field EXP_ACCT_CURR_BAL = B.num("EXP-ACCT-CURR-BAL", "S9(10)V99", Usage.COMP_3);
        public static final Field EXP_ACCT_CREDIT_LIMIT = B.num("EXP-ACCT-CREDIT-LIMIT", "S9(10)V99");
        public static final Field EXP_ACCT_CASH_CREDIT_LIMIT = B.num("EXP-ACCT-CASH-CREDIT-LIMIT", "S9(10)V99", Usage.COMP_3);
        public static final Field EXP_ACCT_OPEN_DATE = B.x("EXP-ACCT-OPEN-DATE", 10);
        public static final Field EXP_ACCT_EXPIRAION_DATE = B.x("EXP-ACCT-EXPIRAION-DATE", 10);
        public static final Field EXP_ACCT_REISSUE_DATE = B.x("EXP-ACCT-REISSUE-DATE", 10);
        public static final Field EXP_ACCT_CURR_CYC_CREDIT = B.num("EXP-ACCT-CURR-CYC-CREDIT", "S9(10)V99");
        public static final Field EXP_ACCT_CURR_CYC_DEBIT = B.num("EXP-ACCT-CURR-CYC-DEBIT", "S9(10)V99", Usage.COMP);
        public static final Field EXP_ACCT_ADDR_ZIP = B.x("EXP-ACCT-ADDR-ZIP", 10);
        public static final Field EXP_ACCT_GROUP_ID = B.x("EXP-ACCT-GROUP-ID", 10);
        static {
            B.filler(352);
        }
        public static final Layout LAYOUT = B.build(500);

        private Account() {
        }
    }

    /** EXPORT-TRANSACTION-DATA. */
    public static final class Transaction {
        private static final Layout.Builder B = data("EXPORT-TRANSACTION-DATA");
        public static final Field EXP_TRAN_ID = B.x("EXP-TRAN-ID", 16);
        public static final Field EXP_TRAN_TYPE_CD = B.x("EXP-TRAN-TYPE-CD", 2);
        public static final Field EXP_TRAN_CAT_CD = B.num("EXP-TRAN-CAT-CD", "9(04)");
        public static final Field EXP_TRAN_SOURCE = B.x("EXP-TRAN-SOURCE", 10);
        public static final Field EXP_TRAN_DESC = B.x("EXP-TRAN-DESC", 100);
        public static final Field EXP_TRAN_AMT = B.num("EXP-TRAN-AMT", "S9(09)V99", Usage.COMP_3);
        public static final Field EXP_TRAN_MERCHANT_ID = B.num("EXP-TRAN-MERCHANT-ID", "9(09)", Usage.COMP);
        public static final Field EXP_TRAN_MERCHANT_NAME = B.x("EXP-TRAN-MERCHANT-NAME", 50);
        public static final Field EXP_TRAN_MERCHANT_CITY = B.x("EXP-TRAN-MERCHANT-CITY", 50);
        public static final Field EXP_TRAN_MERCHANT_ZIP = B.x("EXP-TRAN-MERCHANT-ZIP", 10);
        public static final Field EXP_TRAN_CARD_NUM = B.x("EXP-TRAN-CARD-NUM", 16);
        public static final Field EXP_TRAN_ORIG_TS = B.x("EXP-TRAN-ORIG-TS", 26);
        public static final Field EXP_TRAN_PROC_TS = B.x("EXP-TRAN-PROC-TS", 26);
        static {
            B.filler(140);
        }
        public static final Layout LAYOUT = B.build(500);

        private Transaction() {
        }
    }

    /** EXPORT-CARD-XREF-DATA. */
    public static final class CardXref {
        private static final Layout.Builder B = data("EXPORT-CARD-XREF-DATA");
        public static final Field EXP_XREF_CARD_NUM = B.x("EXP-XREF-CARD-NUM", 16);
        public static final Field EXP_XREF_CUST_ID = B.num("EXP-XREF-CUST-ID", "9(09)");
        public static final Field EXP_XREF_ACCT_ID = B.num("EXP-XREF-ACCT-ID", "9(11)", Usage.COMP);
        static {
            B.filler(427);
        }
        public static final Layout LAYOUT = B.build(500);

        private CardXref() {
        }
    }

    /** EXPORT-CARD-DATA. */
    public static final class Card {
        private static final Layout.Builder B = data("EXPORT-CARD-DATA");
        public static final Field EXP_CARD_NUM = B.x("EXP-CARD-NUM", 16);
        public static final Field EXP_CARD_ACCT_ID = B.num("EXP-CARD-ACCT-ID", "9(11)", Usage.COMP);
        public static final Field EXP_CARD_CVV_CD = B.num("EXP-CARD-CVV-CD", "9(03)", Usage.COMP);
        public static final Field EXP_CARD_EMBOSSED_NAME = B.x("EXP-CARD-EMBOSSED-NAME", 50);
        public static final Field EXP_CARD_EXPIRAION_DATE = B.x("EXP-CARD-EXPIRAION-DATE", 10);
        public static final Field EXP_CARD_ACTIVE_STATUS = B.x("EXP-CARD-ACTIVE-STATUS", 1);
        static {
            B.filler(373);
        }
        public static final Layout LAYOUT = B.build(500);

        private Card() {
        }
    }

    private Cvexport() {
    }
}
