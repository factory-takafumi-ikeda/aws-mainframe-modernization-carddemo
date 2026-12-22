package com.aws.carddemo.online;

import com.aws.carddemo.bms.Color;
import com.aws.carddemo.cics.Resp;
import com.aws.carddemo.cics.Task;
import com.aws.carddemo.cobol.Numval;
import com.aws.carddemo.cobol.Pic;
import com.aws.carddemo.cobol.Text;
import com.aws.carddemo.cobol.Zoned;
import java.time.YearMonth;
import java.util.List;

/**
 * CORPT00C (transaction CR00, map CORPT00): submits the transaction report job TRANREPT for a
 * month, a year or a date range.
 *
 * <p>SEND-TRNRPT-SCREEN returns to CICS, so the first error ends the task.
 */
public final class Corpt00c extends OnlineSupport {

    private static final Pic WS_NUM_99 = Pic.of("99");
    private static final Pic WS_NUM_9999 = Pic.of("9999");
    private static final String WS_DATE_FORMAT = "YYYY-MM-DD";

    private static final String[][] CUSTOM_FIELDS = {
        {"SDTMM", "Start Date - Month"}, {"SDTDD", "Start Date - Day"}, {"SDTYYYY", "Start Date - Year"},
        {"EDTMM", "End Date - Month"}, {"EDTDD", "End Date - Day"}, {"EDTYYYY", "End Date - Year"}};

    private String wsReportName = "";

    public Corpt00c() {
        super("CORPT00C", "CR00", "CORPT00");
    }

    @Override
    void procedureDivision() {
        if (noCommarea()) {
            throw returnTo("COSGN00C");
        }
        loadCommarea();
        if (!reenter()) {
            setReenter();
            map.lowValues();
            map.cursor("MONTHLY");
            throw sendTrnrptScreen();
        }
        receiveMap();
        switch (task.aid()) {
            case ENTER -> processEnterKey();
            case PF3 -> throw returnTo("COMEN01C");
            default -> throw reject("MONTHLY", CCDA_MSG_INVALID_KEY);
        }
    }

    /** SEND-TRNRPT-SCREEN: sends the map and returns to CICS. */
    private Task.Exit sendTrnrptScreen() {
        sendMap();
        return returnToCics();
    }

    private Task.Exit reject(String field, String message) {
        error(field, message);
        return sendTrnrptScreen();
    }

    /** PROCESS-ENTER-KEY. */
    private void processEnterKey() {
        String today = task.clock().currentDate();
        String year = today.substring(0, 4);
        if (!map.isBlank("MONTHLY")) {
            wsReportName = "Monthly";
            YearMonth month = YearMonth.of(Integer.parseInt(year), Integer.parseInt(today.substring(4, 6)));
            submitJobToIntrdr(month.atDay(1).toString(), month.atEndOfMonth().toString());
        } else if (!map.isBlank("YEARLY")) {
            wsReportName = "Yearly";
            submitJobToIntrdr(year + "-01-01", year + "-12-31");
        } else if (!map.isBlank("CUSTOM")) {
            customReport();
        } else {
            throw reject("MONTHLY", "Select a report type to print report...");
        }
        initializeAllFields();
        map.color("ERRMSG", Color.GREEN);
        wsMessage = wsReportName + " report submitted for printing ...";
        throw sendTrnrptScreen();
    }

    /** The CUSTOM branch of PROCESS-ENTER-KEY. */
    private void customReport() {
        for (String[] f : CUSTOM_FIELDS) {
            if (map.isBlank(f[0])) {
                throw reject(f[0], f[1] + " can NOT be empty...");
            }
        }
        for (String[] f : CUSTOM_FIELDS) {
            Pic pic = f[0].endsWith("YYYY") ? WS_NUM_9999 : WS_NUM_99;
            map.set(f[0], Zoned.encode(pic.store(Numval.numvalC(map.get(f[0]))), pic));
        }
        // The original also tests NOT NUMERIC, which cannot happen after the MOVE from WS-NUM-99.
        checkMonthAndDay("SDTMM", "SDTDD", "Start Date");
        checkMonthAndDay("EDTMM", "EDTDD", "End Date");
        String start = map.get("SDTYYYY") + "-" + map.get("SDTMM") + "-" + map.get("SDTDD");
        String end = map.get("EDTYYYY") + "-" + map.get("EDTMM") + "-" + map.get("EDTDD");
        if (!Csutldtc.call(start, WS_DATE_FORMAT).acceptable()) {
            throw reject("SDTMM", "Start Date - Not a valid date...");
        }
        if (!Csutldtc.call(end, WS_DATE_FORMAT).acceptable()) {
            throw reject("EDTMM", "End Date - Not a valid date...");
        }
        wsReportName = "Custom";
        submitJobToIntrdr(start, end);
    }

    private void checkMonthAndDay(String month, String day, String name) {
        if (map.get(month).compareTo("12") > 0) {
            throw reject(month, name + " - Not a valid Month...");
        }
        if (map.get(day).compareTo("31") > 0) {
            throw reject(day, name + " - Not a valid Day...");
        }
    }

    /** SUBMIT-JOB-TO-INTRDR and WIRTE-JOBSUB-TDQ. */
    private void submitJobToIntrdr(String startDate, String endDate) {
        String confirm = map.get("CONFIRM");
        if (Text.isBlank(confirm)) {
            throw reject("CONFIRM", "Please confirm to print the " + wsReportName + " report...");
        }
        switch (confirm) {
            case "Y", "y" -> {
                if (task.submitJob(jobLines(startDate, endDate)) != Resp.NORMAL) {
                    throw reject("MONTHLY", "Unable to Write TDQ (JOBS)...");
                }
            }
            case "N", "n" -> {
                initializeAllFields();
                errFlg = true;
                throw sendTrnrptScreen();
            }
            default -> throw reject("CONFIRM", "\"" + confirm + "\" is not a valid value to confirm...");
        }
    }

    /** JOB-DATA. */
    static List<String> jobLines(String startDate, String endDate) {
        return List.of(
                "//TRNRPT00 JOB 'TRAN REPORT',CLASS=A,MSGCLASS=0,",
                "// NOTIFY=&SYSUID",
                "//*",
                "//JOBLIB JCLLIB ORDER=('AWS.M2.CARDDEMO.PROC')",
                "//*",
                "//STEP10 EXEC PROC=TRANREPT",
                "//*",
                "//STEP05R.SYMNAMES DD *",
                "TRAN-CARD-NUM,263,16,ZD",
                "TRAN-PROC-DT,305,10,CH",
                "PARM-START-DATE,C'" + startDate + "'",
                "PARM-END-DATE,C'" + endDate + "'",
                "/*",
                "//STEP10R.DATEPARM DD *",
                startDate + " " + endDate,
                "/*",
                "/*EOF");
    }

    /** INITIALIZE-ALL-FIELDS. */
    private void initializeAllFields() {
        map.cursor("MONTHLY");
        map.spaces("MONTHLY", "YEARLY", "CUSTOM", "SDTMM", "SDTDD", "SDTYYYY", "EDTMM", "EDTDD", "EDTYYYY", "CONFIRM");
        wsMessage = "";
    }
}
