package com.aws.carddemo.batch;

import com.aws.carddemo.cobol.AbendException;
import com.aws.carddemo.cobol.CobolDecimal;
import com.aws.carddemo.cobol.EditedPicture;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.copybook.Costm01;
import com.aws.carddemo.copybook.Cvact01y;
import com.aws.carddemo.copybook.Cvact03y;
import com.aws.carddemo.copybook.Cvcus01y;
import com.aws.carddemo.record.Rec;
import com.aws.carddemo.vsam.IndexedFile;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * CBSTM03A: account statements as text and HTML (JCL CREASTMT, STEP040), with the file access
 * of its subprogram CBSTM03B.
 *
 * <p>DD names: TRNXFILE (transactions by card), XREFFILE, CUSTFILE, ACCTFILE (input), STMTFILE
 * and HTMLFILE (output). One statement is written per cross reference record, also for a card
 * without transactions.
 *
 * <p>The original keeps the transactions in a table of 51 cards with 10 transactions each and
 * overwrites storage beyond that. Here the table grows as needed; everything else, including
 * the digits lost in the total, follows the original.
 */
public final class Cbstm03a implements BatchProgram {

    static final Pic WS_TOTAL_AMT = Pic.of("S9(9)V99");
    private static final EditedPicture ST_CURR_BAL = EditedPicture.of("9(9).99-");
    private static final EditedPicture ST_AMOUNT = EditedPicture.of("Z(9).99-");
    private static final int STMT_LRECL = 80;
    private static final int HTML_LRECL = 100;

    private static final String ST_LINE0 = "*".repeat(31) + "START OF STATEMENT" + "*".repeat(31);
    private static final String ST_RULE = "-".repeat(80);
    private static final String ST_LINE6 = " ".repeat(33) + "Basic Details";
    private static final String ST_LINE11 = " ".repeat(30) + "TRANSACTION SUMMARY ";
    private static final String ST_LINE13 = "Tran ID         " + Text.move("Tran Details    ", 51) + "  Tran Amount";
    private static final String ST_LINE15 = "*".repeat(32) + "END OF STATEMENT" + "*".repeat(32);

    private static final String HTML_L01 = "<!DOCTYPE html>";
    private static final String HTML_L02 = "<html lang=\"en\">";
    private static final String HTML_L03 = "<head>";
    private static final String HTML_L04 = "<meta charset=\"utf-8\">";
    private static final String HTML_L05 = "<title>HTML Table Layout</title>";
    private static final String HTML_L06 = "</head>";
    private static final String HTML_L07 = "<body style=\"margin:0px;\">";
    private static final String HTML_L08 = "<table  align=\"center\" frame=\"box\" style=\"width:70%; font:12px Segoe UI,sans-serif;\">";
    private static final String HTML_LTRS = "<tr>";
    private static final String HTML_LTRE = "</tr>";
    private static final String HTML_LTDE = "</td>";
    private static final String HTML_L10 = "<td colspan=\"3\" style=\"padding:0px 5px;background-color:#1d1d96b3;\">";
    private static final String HTML_L15 = "<td colspan=\"3\" style=\"padding:0px 5px;background-color:#FFAF33;\">";
    private static final String HTML_L16 = "<p style=\"font-size:16px\">Bank of XYZ</p>";
    private static final String HTML_L17 = "<p>410 Terry Ave N</p>";
    private static final String HTML_L18 = "<p>Seattle WA 99999</p>";
    private static final String HTML_L22_35 = "<td colspan=\"3\" style=\"padding:0px 5px;background-color:#f2f2f2;\">";
    private static final String HTML_L30_42 = "<td colspan=\"3\" style=\"padding:0px 5px;background-color:#33FFD1; text-align:center;\">";
    private static final String HTML_L31 = "<p style=\"font-size:16px\">Basic Details</p>";
    private static final String HTML_L43 = "<p style=\"font-size:16px\">Transaction Summary</p>";
    private static final String HTML_L47 = "<td style=\"width:25%; padding:0px 5px; background-color:#33FF5E; text-align:left;\">";
    private static final String HTML_L48 = "<p style=\"font-size:16px\">Tran ID</p>";
    private static final String HTML_L50 = "<td style=\"width:55%; padding:0px 5px; background-color:#33FF5E; text-align:left;\">";
    private static final String HTML_L51 = "<p style=\"font-size:16px\">Tran Details</p>";
    private static final String HTML_L53 = "<td style=\"width:20%; padding:0px 5px; background-color:#33FF5E; text-align:right;\">";
    private static final String HTML_L54 = "<p style=\"font-size:16px\">Amount</p>";
    private static final String HTML_L58 = "<td style=\"width:25%; padding:0px 5px; background-color:#f2f2f2; text-align:left;\">";
    private static final String HTML_L61 = "<td style=\"width:55%; padding:0px 5px; background-color:#f2f2f2; text-align:left;\">";
    private static final String HTML_L64 = "<td style=\"width:20%; padding:0px 5px; background-color:#f2f2f2; text-align:right;\">";
    private static final String HTML_L75 = "<h3>End of Statement</h3>";
    private static final String HTML_L78 = "</table>";
    private static final String HTML_L79 = "</body>";
    private static final String HTML_L80 = "</html>";

    private final Rec customerRecord = Rec.workingStorage(Cvcus01y.LAYOUT);
    private final Rec accountRecord = Rec.workingStorage(Cvact01y.LAYOUT);
    private BatchEnvironment env;
    private List<String> stmtFile;
    private List<String> htmlFile;

    @Override
    public String programId() {
        return "CBSTM03A";
    }

    @Override
    public int run(BatchEnvironment environment, String parm) {
        env = environment;
        stmtFile = env.openSequentialOutput(DataSet.STATEMNT_PS);
        htmlFile = env.openSequentialOutput(DataSet.STATEMNT_HTML);
        Map<String, List<Rec>> trnxTable = readTrnx();
        List<String> xrefFile = env.readSequential(DataSet.CARDXREF); // 8200-XREFFILE-OPEN
        IndexedFile custFile = env.openInput(DataSet.CUSTDATA); // 8300-CUSTFILE-OPEN
        IndexedFile acctFile = env.openInput(DataSet.ACCTDATA); // 8400-ACCTFILE-OPEN
        for (String record : xrefFile) { // 1000-MAINLINE, 1000-XREFFILE-GET-NEXT
            Rec xref = Rec.of(Cvact03y.LAYOUT, record);
            read(custFile, xref.text(Cvact03y.XREF_CUST_ID), customerRecord, "CUSTFILE"); // 2000-CUSTFILE-GET
            read(acctFile, xref.text(Cvact03y.XREF_ACCT_ID), accountRecord, "ACCTFILE"); // 3000-ACCTFILE-GET
            createStatement();
            trnxfileGet(trnxTable.getOrDefault(xref.text(Cvact03y.XREF_CARD_NUM), List.of()));
        }
        return 0;
    }

    /** 8100-TRNXFILE-OPEN and 8500-READTRNX-READ: the transactions of every card, in file order. */
    private Map<String, List<Rec>> readTrnx() {
        List<String> trnxFile = env.readSequential(DataSet.TRXFL);
        if (trnxFile.isEmpty()) {
            throw error("TRNXFILE", "10");
        }
        Map<String, List<Rec>> table = new LinkedHashMap<>();
        for (String record : trnxFile) {
            Rec trnx = Rec.of(Costm01.LAYOUT, record);
            table.computeIfAbsent(trnx.text(Costm01.TRNX_CARD_NUM), k -> new ArrayList<>()).add(trnx);
        }
        return table;
    }

    private void read(IndexedFile file, String key, Rec into, String dd) {
        into.raw(file.read(key).orElseThrow(() -> error(dd, "23")));
    }

    /** 9999-ABEND-PROGRAM: CALL 'CEE3ABD' without an abend code. */
    private AbendException error(String dd, String status) {
        env.display("ERROR READING " + dd);
        env.display("RETURN CODE: " + status);
        env.display("ABENDING PROGRAM");
        return new AbendException("U0999", "ERROR READING " + dd + " (file status " + status + ")");
    }

    /** 4000-TRNXFILE-GET. */
    private void trnxfileGet(List<Rec> transactions) {
        CobolDecimal wsTotalAmt = CobolDecimal.zero(WS_TOTAL_AMT);
        for (Rec trnx : transactions) {
            writeTrans(trnx);
            wsTotalAmt = wsTotalAmt.add(trnx.num(Costm01.TRNX_AMT));
        }
        stmt(ST_RULE);
        stmt("Total EXP:" + " ".repeat(56) + "$" + ST_AMOUNT.format(wsTotalAmt.value()));
        stmt(ST_LINE15);
        html(HTML_LTRS, HTML_L10, HTML_L75, HTML_LTDE, HTML_LTRE, HTML_L78, HTML_L79, HTML_L80);
    }

    /** 5000-CREATE-STATEMENT. */
    private void createStatement() {
        String stName = Text.move(words(customerRecord.text(Cvcus01y.CUST_FIRST_NAME),
                customerRecord.text(Cvcus01y.CUST_MIDDLE_NAME), customerRecord.text(Cvcus01y.CUST_LAST_NAME)), 75);
        String stAdd1 = customerRecord.text(Cvcus01y.CUST_ADDR_LINE_1);
        String stAdd2 = customerRecord.text(Cvcus01y.CUST_ADDR_LINE_2);
        String stAdd3 = Text.move(words(customerRecord.text(Cvcus01y.CUST_ADDR_LINE_3),
                customerRecord.text(Cvcus01y.CUST_ADDR_STATE_CD), customerRecord.text(Cvcus01y.CUST_ADDR_COUNTRY_CD),
                customerRecord.text(Cvcus01y.CUST_ADDR_ZIP)), 80);
        String stAcctId = Text.move(accountRecord.text(Cvact01y.ACCT_ID), 20);
        String stCurrBal = ST_CURR_BAL.format(accountRecord.num(Cvact01y.ACCT_CURR_BAL));
        String stFicoScore = Text.move(customerRecord.text(Cvcus01y.CUST_FICO_CREDIT_SCORE), 20);
        stmt(ST_LINE0);
        writeHtmlHeader(stAcctId);
        writeHtmlNmadbs(stName, stAdd1, stAdd2, stAdd3, stAcctId, stCurrBal, stFicoScore);
        stmt(stName);
        stmt(stAdd1);
        stmt(stAdd2);
        stmt(stAdd3);
        stmt(ST_RULE);
        stmt(ST_LINE6);
        stmt(ST_RULE);
        stmt("Account ID         :" + stAcctId);
        stmt("Current Balance    :" + stCurrBal);
        stmt("FICO Score         :" + stFicoScore);
        stmt(ST_RULE);
        stmt(ST_LINE11);
        stmt(ST_RULE);
        stmt(ST_LINE13);
        stmt(ST_RULE);
    }

    /** STRING of each item DELIMITED BY ' ' and a space: only the first word of each item is kept. */
    private static String words(String... items) {
        StringBuilder sb = new StringBuilder();
        for (String item : items) {
            sb.append(Text.upTo(item, " ")).append(' ');
        }
        return sb.toString();
    }

    /** 5100-WRITE-HTML-HEADER. */
    private void writeHtmlHeader(String stAcctId) {
        html(HTML_L01, HTML_L02, HTML_L03, HTML_L04, HTML_L05, HTML_L06, HTML_L07, HTML_L08, HTML_LTRS, HTML_L10);
        html("<h3>Statement for Account Number: " + stAcctId + "</h3>");
        html(HTML_LTDE, HTML_LTRE, HTML_LTRS, HTML_L15, HTML_L16, HTML_L17, HTML_L18, HTML_LTDE, HTML_LTRE, HTML_LTRS,
                HTML_L22_35);
    }

    /** 5200-WRITE-HTML-NMADBS. */
    private void writeHtmlNmadbs(String stName, String stAdd1, String stAdd2, String stAdd3, String stAcctId,
            String stCurrBal, String stFicoScore) {
        html("<p style=\"font-size:16px\">" + Text.upTo(stName.substring(0, 50), "  ") + "  </p>");
        html("<p>" + Text.upTo(stAdd1, "  ") + "  </p>");
        html("<p>" + Text.upTo(stAdd2, "  ") + "  </p>");
        html("<p>" + Text.upTo(stAdd3, "  ") + "  </p>");
        html(HTML_LTDE, HTML_LTRE, HTML_LTRS, HTML_L30_42, HTML_L31, HTML_LTDE, HTML_LTRE, HTML_LTRS, HTML_L22_35);
        html("<p>Account ID         : " + stAcctId + "</p>");
        html("<p>Current Balance    : " + stCurrBal + "</p>");
        html("<p>FICO Score         : " + stFicoScore + "</p>");
        html(HTML_LTDE, HTML_LTRE, HTML_LTRS, HTML_L30_42, HTML_L43, HTML_LTDE, HTML_LTRE, HTML_LTRS, HTML_L47, HTML_L48,
                HTML_LTDE, HTML_L50, HTML_L51, HTML_LTDE, HTML_L53, HTML_L54, HTML_LTDE, HTML_LTRE);
    }

    /** 6000-WRITE-TRANS. */
    private void writeTrans(Rec trnx) {
        String stTranid = trnx.text(Costm01.TRNX_ID);
        String stTrandt = trnx.text(Costm01.TRNX_DESC).substring(0, 49);
        String stTranamt = ST_AMOUNT.format(trnx.num(Costm01.TRNX_AMT));
        stmt(stTranid + " " + stTrandt + "$" + stTranamt);
        html(HTML_LTRS, HTML_L58);
        html("<p>" + Text.upTo(stTranid, "*") + "</p>");
        html(HTML_LTDE, HTML_L61);
        html("<p>" + Text.upTo(stTrandt, "*") + "</p>");
        html(HTML_LTDE, HTML_L64);
        html("<p>" + Text.upTo(stTranamt, "*") + "</p>");
        html(HTML_LTDE, HTML_LTRE);
    }

    private void stmt(String line) {
        stmtFile.add(Text.move(line, STMT_LRECL));
    }

    private void html(String... lines) {
        for (String line : lines) {
            htmlFile.add(Text.move(line, HTML_LRECL));
        }
    }
}
