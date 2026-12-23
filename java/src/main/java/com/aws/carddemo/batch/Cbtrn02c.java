package com.aws.carddemo.batch;

import static com.aws.carddemo.batch.BatchSupport.ioError;

import com.aws.carddemo.cobol.CobolDecimal;
import com.aws.carddemo.cobol.Ebcdic;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Zoned;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvtra01y;
import com.aws.carddemo.copybook.Cvtra05y;
import com.aws.carddemo.copybook.Cvtra06y;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.vsam.IndexedFile;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * CBTRN02C: posts the records of the daily transaction file (JCL POSTTRAN, STEP15).
 *
 * <p>DD names: DALYTRAN (input), TRANFILE (TRANSACT KSDS, opened OUTPUT), XREFFILE (input),
 * DALYREJS (output), ACCTFILE (I-O), TCATBALF (I-O). Methods are named after the COBOL
 * paragraphs they replace.
 */
public final class Cbtrn02c implements BatchProgram {

    static final Pic COUNTER = Pic.of("9(09)");
    /** WS-TEMP-BAL PIC S9(09)V99: one integer digit fewer than the account balances. */
    static final Pic WS_TEMP_BAL = Pic.of("S9(09)V99");
    static final Pic FAIL_REASON = Pic.of("9(04)");

    @Override
    public String programId() {
        return "CBTRN02C";
    }

    @Override
    public int run(BatchEnvironment env, String parm) {
        return new Run(env).procedureDivision();
    }

    private static final class Run {
        private final BatchEnvironment env;

        // WORKING-STORAGE SECTION
        private final Rec dalytranRecord = Rec.workingStorage(Cvtra06y.LAYOUT);
        private final Rec tranRecord = Rec.workingStorage(Cvtra05y.LAYOUT);
        private final Rec cardXrefRecord = Rec.workingStorage(Cvact03y.LAYOUT);
        private final Rec accountRecord = Rec.workingStorage(Cvact01y.LAYOUT);
        private final Rec tranCatBalRecord = Rec.workingStorage(Cvtra01y.LAYOUT);
        private CobolDecimal wsTransactionCount = CobolDecimal.zero(COUNTER);
        private CobolDecimal wsRejectCount = CobolDecimal.zero(COUNTER);
        private CobolDecimal wsTempBal = CobolDecimal.zero(WS_TEMP_BAL);
        private int wsValidationFailReason;
        private String wsValidationFailReasonDesc = "";
        private boolean endOfFile;

        // Files
        private List<String> dalytranFile;
        private int dalytranNext;
        private IndexedFile transactFile;
        private IndexedFile xrefFile;
        private List<String> dalyrejsFile;
        private IndexedFile accountFile;
        private IndexedFile tcatbalFile;

        Run(BatchEnvironment env) {
            this.env = env;
        }

        int procedureDivision() {
            env.display("START OF EXECUTION OF PROGRAM CBTRN02C");
            dalytranFile = env.readSequential(DataSet.DALYTRAN); // 0000-DALYTRAN-OPEN
            // Status 37: VSAM cannot open a file with records for OUTPUT unless it is defined with REUSE.
            transactFile = env.openOutput(DataSet.TRANSACT) // 0100-TRANFILE-OPEN
                    .orElseThrow(() -> ioError(env, "ERROR OPENING TRANSACTION FILE", "37"));
            xrefFile = env.openInput(DataSet.CARDXREF); // 0200-XREFFILE-OPEN
            dalyrejsFile = env.openSequentialOutput(DataSet.DALYREJS); // 0300-DALYREJS-OPEN
            accountFile = env.openIo(DataSet.ACCTDATA); // 0400-ACCTFILE-OPEN
            tcatbalFile = env.openIo(DataSet.TCATBAL); // 0500-TCATBALF-OPEN

            while (!endOfFile) {
                dalytranGetNext();
                if (!endOfFile) {
                    wsTransactionCount = wsTransactionCount.add(BigDecimal.ONE);
                    wsValidationFailReason = 0;
                    wsValidationFailReasonDesc = "";
                    validateTran();
                    if (wsValidationFailReason == 0) {
                        postTransaction();
                    } else {
                        wsRejectCount = wsRejectCount.add(BigDecimal.ONE);
                        writeRejectRec();
                    }
                }
            }

            env.display("TRANSACTIONS PROCESSED :" + Zoned.encode(wsTransactionCount.value(), COUNTER));
            env.display("TRANSACTIONS REJECTED  :" + Zoned.encode(wsRejectCount.value(), COUNTER));
            int returnCode = wsRejectCount.signum() > 0 ? 4 : 0;
            env.display("END OF EXECUTION OF PROGRAM CBTRN02C");
            return returnCode;
        }

        /** 1000-DALYTRAN-GET-NEXT. */
        private void dalytranGetNext() {
            if (dalytranNext < dalytranFile.size()) {
                dalytranRecord.raw(dalytranFile.get(dalytranNext++));
            } else {
                endOfFile = true;
            }
        }

        /** 1500-VALIDATE-TRAN. */
        private void validateTran() {
            lookupXref();
            if (wsValidationFailReason == 0) {
                lookupAcct();
            }
        }

        /** 1500-A-LOOKUP-XREF. */
        private void lookupXref() {
            Optional<String> xref = xrefFile.read(dalytranRecord.text(Cvtra06y.DALYTRAN_CARD_NUM));
            if (xref.isEmpty()) {
                wsValidationFailReason = 100;
                wsValidationFailReasonDesc = "INVALID CARD NUMBER FOUND";
            } else {
                cardXrefRecord.raw(xref.get());
            }
        }

        /** 1500-B-LOOKUP-ACCT. */
        private void lookupAcct() {
            Optional<String> account = accountFile.read(cardXrefRecord.text(Cvact03y.XREF_ACCT_ID));
            if (account.isEmpty()) {
                wsValidationFailReason = 101;
                wsValidationFailReasonDesc = "ACCOUNT RECORD NOT FOUND";
                return;
            }
            accountRecord.raw(account.get());
            // COMPUTE WS-TEMP-BAL = ACCT-CURR-CYC-CREDIT - ACCT-CURR-CYC-DEBIT + DALYTRAN-AMT
            // The result is stored in S9(09)V99, so a 10th integer digit is dropped before the limit check.
            wsTempBal = wsTempBal.set(accountRecord.num(Cvact01y.ACCT_CURR_CYC_CREDIT)
                    .subtract(accountRecord.num(Cvact01y.ACCT_CURR_CYC_DEBIT))
                    .add(dalytranRecord.num(Cvtra06y.DALYTRAN_AMT)));
            if (accountRecord.num(Cvact01y.ACCT_CREDIT_LIMIT).compareTo(wsTempBal.value()) < 0) {
                wsValidationFailReason = 102;
                wsValidationFailReasonDesc = "OVERLIMIT TRANSACTION";
            }
            String origDate = dalytranRecord.text(Cvtra06y.DALYTRAN_ORIG_TS).substring(0, 10);
            if (Ebcdic.compare(accountRecord.text(Cvact01y.ACCT_EXPIRAION_DATE), origDate) < 0) {
                wsValidationFailReason = 103;
                wsValidationFailReasonDesc = "TRANSACTION RECEIVED AFTER ACCT EXPIRATION";
            }
        }

        /** 2000-POST-TRANSACTION. */
        private void postTransaction() {
            copy(Cvtra06y.DALYTRAN_ID.offset(), tranRecord, Cvtra05y.TRAN_ID);
            copy(Cvtra06y.DALYTRAN_TYPE_CD.offset(), tranRecord, Cvtra05y.TRAN_TYPE_CD);
            copy(Cvtra06y.DALYTRAN_CAT_CD.offset(), tranRecord, Cvtra05y.TRAN_CAT_CD);
            copy(Cvtra06y.DALYTRAN_SOURCE.offset(), tranRecord, Cvtra05y.TRAN_SOURCE);
            copy(Cvtra06y.DALYTRAN_DESC.offset(), tranRecord, Cvtra05y.TRAN_DESC);
            copy(Cvtra06y.DALYTRAN_AMT.offset(), tranRecord, Cvtra05y.TRAN_AMT);
            copy(Cvtra06y.DALYTRAN_MERCHANT_ID.offset(), tranRecord, Cvtra05y.TRAN_MERCHANT_ID);
            copy(Cvtra06y.DALYTRAN_MERCHANT_NAME.offset(), tranRecord, Cvtra05y.TRAN_MERCHANT_NAME);
            copy(Cvtra06y.DALYTRAN_MERCHANT_CITY.offset(), tranRecord, Cvtra05y.TRAN_MERCHANT_CITY);
            copy(Cvtra06y.DALYTRAN_MERCHANT_ZIP.offset(), tranRecord, Cvtra05y.TRAN_MERCHANT_ZIP);
            copy(Cvtra06y.DALYTRAN_CARD_NUM.offset(), tranRecord, Cvtra05y.TRAN_CARD_NUM);
            copy(Cvtra06y.DALYTRAN_ORIG_TS.offset(), tranRecord, Cvtra05y.TRAN_ORIG_TS);
            tranRecord.text(Cvtra05y.TRAN_PROC_TS, env.clock().db2Timestamp()); // Z-GET-DB2-FORMAT-TIMESTAMP

            updateTcatbal();
            updateAccountRec();
            writeTransactionFile();
        }

        /** MOVE between items of identical PIC: the characters are copied as they are. */
        private void copy(int sourceOffset, Rec target, com.aws.carddemo.record.Field targetField) {
            target.text(targetField, dalytranRecord.slice(sourceOffset, targetField.length()));
        }

        /** 2500-WRITE-REJECT-REC. */
        private void writeRejectRec() {
            String trailer = Zoned.encode(BigDecimal.valueOf(wsValidationFailReason), FAIL_REASON)
                    + pad(wsValidationFailReasonDesc, 76);
            dalyrejsFile.add(dalytranRecord.raw() + trailer);
        }

        /** 2700-UPDATE-TCATBAL. */
        private void updateTcatbal() {
            String key = cardXrefRecord.text(Cvact03y.XREF_ACCT_ID)
                    + dalytranRecord.text(Cvtra06y.DALYTRAN_TYPE_CD)
                    + dalytranRecord.text(Cvtra06y.DALYTRAN_CAT_CD);
            Optional<String> existing = tcatbalFile.read(key);
            if (existing.isEmpty()) {
                env.display("TCATBAL record not found for key : " + key + ".. Creating.");
                createTcatbalRec();
            } else {
                tranCatBalRecord.raw(existing.get());
                updateTcatbalRec();
            }
        }

        /** 2700-A-CREATE-TCATBAL-REC. INITIALIZE leaves FILLER as it was in TRAN-CAT-BAL-RECORD. */
        private void createTcatbalRec() {
            tranCatBalRecord.initialize();
            tranCatBalRecord.text(Cvtra01y.TRANCAT_ACCT_ID, cardXrefRecord.text(Cvact03y.XREF_ACCT_ID));
            tranCatBalRecord.text(Cvtra01y.TRANCAT_TYPE_CD, dalytranRecord.text(Cvtra06y.DALYTRAN_TYPE_CD));
            tranCatBalRecord.text(Cvtra01y.TRANCAT_CD, dalytranRecord.text(Cvtra06y.DALYTRAN_CAT_CD));
            addAmountToCatBal();
            if (!tcatbalFile.write(tranCatBalRecord.raw())) {
                throw ioError(env, "ERROR WRITING TRANSACTION BALANCE FILE", "22");
            }
        }

        /** 2700-B-UPDATE-TCATBAL-REC. */
        private void updateTcatbalRec() {
            addAmountToCatBal();
            if (!tcatbalFile.rewrite(tranCatBalRecord.raw())) {
                throw ioError(env, "ERROR REWRITING TRANSACTION BALANCE FILE", "23");
            }
        }

        /** ADD DALYTRAN-AMT TO TRAN-CAT-BAL (S9(09)V99, high-order digits dropped on overflow). */
        private void addAmountToCatBal() {
            tranCatBalRecord.num(Cvtra01y.TRAN_CAT_BAL,
                    tranCatBalRecord.dec(Cvtra01y.TRAN_CAT_BAL).add(dalytranRecord.num(Cvtra06y.DALYTRAN_AMT)));
        }

        /** 2800-UPDATE-ACCOUNT-REC. */
        private void updateAccountRec() {
            BigDecimal amount = dalytranRecord.num(Cvtra06y.DALYTRAN_AMT);
            accountRecord.num(Cvact01y.ACCT_CURR_BAL, accountRecord.dec(Cvact01y.ACCT_CURR_BAL).add(amount));
            if (amount.signum() >= 0) {
                accountRecord.num(Cvact01y.ACCT_CURR_CYC_CREDIT, accountRecord.dec(Cvact01y.ACCT_CURR_CYC_CREDIT).add(amount));
            } else {
                accountRecord.num(Cvact01y.ACCT_CURR_CYC_DEBIT, accountRecord.dec(Cvact01y.ACCT_CURR_CYC_DEBIT).add(amount));
            }
            if (!accountFile.rewrite(accountRecord.raw())) {
                // INVALID KEY: reason 109 is set but never used afterwards.
                wsValidationFailReason = 109;
                wsValidationFailReasonDesc = "ACCOUNT RECORD NOT FOUND";
            }
        }

        /** 2900-WRITE-TRANSACTION-FILE. */
        private void writeTransactionFile() {
            if (!transactFile.write(tranRecord.raw())) {
                throw ioError(env, "ERROR WRITING TO TRANSACTION FILE", "22");
            }
        }

        private static String pad(String s, int len) {
            return s.length() >= len ? s.substring(0, len) : s + " ".repeat(len - s.length());
        }
    }
}
