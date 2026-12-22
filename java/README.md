# CardDemo in Java

This is the CardDemo base application, converted from COBOL to a Java web application: the 17 CICS programs with their BMS screens, and the 14 batch programs with the SORT and IDCAMS steps of their jobs. VSAM files are tables in PostgreSQL. The optional modules (`app-authorization-ims-db2-mq`, `app-transaction-type-db2`, `app-vsam-mq`) are not converted.

The results are meant to be the same as on the mainframe, to the cent and to the byte. Oddities of the original programs are therefore kept. They are listed in [Behavior that looks like a bug](#behavior-that-looks-like-a-bug).

## Start

With Docker:

```
cd java
docker compose up --build
```

Open http://localhost:8080 and sign on as `USER0001` (user) or `ADMIN001` (administrator), password `PASSWORD`. The first start creates the tables and loads the sample data. `docker compose down --volumes` removes them again.

Without Docker you need JDK 25 and PostgreSQL 16:

```
cd java
./gradlew installDist
export CARDDEMO_DB_URL=jdbc:postgresql://localhost:5432/carddemo CARDDEMO_DB_USER=carddemo CARDDEMO_DB_PASSWORD=...
build/install/carddemo-batch/bin/carddemo-web
```

`CARDDEMO_PORT` changes the port and `TZ` the time zone of the dates on screens and in records.

This is a demo. Like the original, it stores passwords as plain text, and it has no HTTPS. Compose publishes the port on this computer only.

## Screens

Each page is one BMS map with the same fields, messages and colors. The buttons under the screen and the keys F1 to F12 of the keyboard (with Shift, F13 to F24) are the function keys; **All keys** has the rest. A browser session is one terminal.

When a transaction abends, the page shows the abend code and the way back to the sign-on screen. Other sessions are not affected.

**Batch jobs** in the page header shows the jobs that ran, their DISPLAY output, and the latest reports. Reports requested on the screen CR00 appear there.

## Batch jobs

`carddemo-batch` runs jobs by their JCL names, in the order given, and stops after an abend or a JCL error. The exit code is then 16, otherwise the highest return code. With the sample data the daily run ends with 4. That is normal: POSTTRAN returns 4 when it rejects transactions, and some of the sample transactions are rejected.

On the database, also while the web application is running:

```
docker compose run --rm app carddemo-batch TRANBKP POSTTRAN INTCALC TRANBKP COMBTRAN CREASTMT TRANREPT --db
```

From files to files, without a database:

```
build/install/carddemo-batch/bin/carddemo-batch TRANBKP POSTTRAN INTCALC TRANBKP COMBTRAN --in ../app/data/ASCII --out /tmp/out
```

(`--in` must also have the transaction master, `transact.txt`; an empty file is fine.)

`carddemo-batch --help` lists the options. `--db --in DIR` replaces the data sets in the database with the files in `DIR` first.

### Daily run

`TRANBKP`, `POSTTRAN`, `INTCALC`, `TRANBKP`, `COMBTRAN`, then the reports `CREASTMT`, `TRANREPT` and `PRTCATBL`.

- The first TRANBKP is needed. POSTTRAN opens the transaction master for OUTPUT, which fails when it holds records, and the sample data has one. POSTTRAN then abends with file status 37 and changes nothing.
- Between the two TRANBKP runs the transaction master holds only what POSTTRAN wrote, and COMBTRAN reads only the backup from the second one. The transactions from before the first TRANBKP, such as payments made on the screens, are then only in the older generation of the backup. With TRANREPT, which also makes a backup, a daily run makes three, so this generation is deleted during the next day's run. Copy it before that if you need it (see [Generations](#generations)). Every report requested on the screen CR00 makes a backup too.
- `INTCALC` takes its date from `--parm INTCALC=2022071800` (that is also the default, as in the JCL).
- `TRANREPT` has two date ranges. SORT selects 2022-01-01 to 2022-07-06, fixed in the JCL. CBTRN03C reads the DATEPARM data set (`dateparm.txt`), or uses the same dates when there is none. `--parm TRANREPT=2022-01-01,2022-12-31` sets both, as the screen CR00 does.
- With the default dates the report is empty after a daily run on the sample data. The dates are compared with the processing date, and POSTTRAN sets that to the current date. Give the day of the run to get a report with content (`date -u`, because the containers use UTC unless you set `TZ`):

  ```
  docker compose run --rm app carddemo-batch TRANREPT --parm "TRANREPT=$(date -u +%F),$(date -u +%F)" --db
  ```

### Generations

Backups, rejects, interest transactions and reports are generation data groups, as in the JCL. Every run of a job adds a generation. The latest one has the plain name (`transact.bkup.txt`), and jobs that read generation (0) get this one. Older ones have a number (`transact.bkup.G0001V00.txt`). When there are more than five, the oldest is deleted. An abended step leaves no generation.

| Group | Written by |
|---|---|
| `transact.bkup.txt` | `TRANBKP`, `TRANREPT` |
| `transact.combined.txt` | `COMBTRAN` |
| `transact.daly.txt`, `tranrept.txt` | `TRANREPT` |
| `systran.txt` | `INTCALC` |
| `dalyrejs.txt` | `POSTTRAN` |
| `tcatbalf.bkup.txt` | `PRTCATBL` |

To list the generations in the database, and to copy them to files:

```
docker compose run --rm app carddemo-batch --generations --db
mkdir -p generations
docker compose run --rm --user "$(id -u):$(id -g)" -v "$PWD/generations:/out" app carddemo-batch --generations --db --out /out
```

The copies all have their number in the name, so copies from an earlier day stay. Use a directory of their own for them. With `--in DIR` instead of `--db`, the command works on a directory of files. The copies contain card numbers; `java/generations` is in `.gitignore`.

Copied records can contain X'00', and `grep` then treats the file as binary. Search with `grep -a`, for example for payments made on the screens:

```
grep -a 'BILL PAYMENT - ONLINE' generations/transact.bkup.*
```

With files, use the same directory for `--in` and `--out` to build up generations from run to run. Otherwise `--in` is not changed, and `--out` gets the generations from `--in` and the new ones. On the database, a file in `--in` that belongs to a group becomes a new generation.

The limit is `LIMIT(5) SCRATCH` in `DEFGDGB.jcl` and `DALYREJS.jcl`. `REPTFILE.jcl` has `LIMIT(10)` for the report `TRANREPT`, but `DEFGDGB.jcl` defines the same group with 5. The catalog listing of the original system, `app/catlg/LISTCAT.txt`, also shows it with a limit of 5 and five generations, so 5 is used here. (That listing has NOSCRATCH for `TRANSACT.BKUP` and `TRANSACT.DALY`, which keeps old data sets on disk outside the catalog. The JCL says SCRATCH, and that is what happens here.)

### Jobs

| Job | Program | What it does |
|---|---|---|
| `POSTTRAN` | CBTRN02C | Posts the daily transactions |
| `INTCALC` | CBACT04C | Calculates interest |
| `TRANBKP`, `COMBTRAN` | IDCAMS, SORT | Backs up and empties the transaction master; loads backup and interest transactions |
| `CREASTMT` | CBSTM03A, CBSTM03B | Statements, as text and HTML |
| `TRANREPT` | CBTRN03C | Transaction report |
| `PRTCATBL` | SORT | List of the category balances |
| `READACCT`, `READCARD`, `READXREF`, `READCUST` | CBACT01C, CBACT02C, CBACT03C, CBCUS01C | Print the master files; READACCT also writes three extracts |
| `CBTRN01C` | CBTRN01C | Checks the daily transactions against the master files |
| `CBEXPORT`, `CBIMPORT` | the same | Export to and import from one file |
| `WAITSTEP` | COBSWAIT | Waits; `--parm WAITSTEP=` hundredths of a second |
| `ACCTFILE`, `CARDFILE`, `CUSTFILE`, `XREFFILE`, `TRANFILE`, `DISCGRP`, `TCATBALF`, `TRANCATG`, `TRANTYPE`, `DUSRSECJ` | IDCAMS | Load one file with the sample data again |

Closing files in CICS, defining alternate indexes and GDG bases have no equivalent.

## Code

| Package (`com.aws.carddemo`) | Content |
|---|---|
| `cobol` | PICTURE types, arithmetic, NUMVAL, edited pictures, EBCDIC order, packed and binary data |
| `record`, `copybook` | Fixed-length records and the layouts of `app/cpy` |
| `bms`, `cics` | Reads the maps in `app/bms`; SEND, RECEIVE, XCTL, RETURN and the file commands |
| `online`, `batch` | The programs, one class each, named after the program |
| `vsam`, `db` | Indexed files in memory and in PostgreSQL; the schema is in `src/main/resources/db/schema.sql` |
| `web` | Spring MVC controllers and Thymeleaf pages |

[docs/paragraphs.md](docs/paragraphs.md) names the Java method for every COBOL paragraph.

Amounts are never `double`. Every calculation goes through the PICTURE of the item that receives it, so that decimals are cut off and high-order digits are lost where the original does it (compiler option TRUNC(STD)).

A table keeps the record as bytes in the column `record`, and its key in EBCDIC order in `vsam_key`. The other columns are computed from the record and are for queries only.

### Tests

```
./gradlew test
CARDDEMO_DB_URL=jdbc:postgresql://localhost:5432/carddemo_test ./gradlew dbTest
```

`dbTest` empties the database it gets. Do not point it at one you want to keep.

GitHub Actions runs both with PostgreSQL 16 for pull requests and for pushes to `main` that change the application or the files it takes from `app` ([java-tests.yml](../.github/workflows/java-tests.yml)). The summary of a run shows the number of tests. A run without tests, or with skipped ones, fails.

The check `Java tests` reports the result of every pull request, and passes without running the tests when nothing that affects the application changed. To require the tests for merging, require this check and not `test and dbTest`, which GitHub counts as passed when it is skipped.

### Comparison with the original

The [verification report](docs/verification/verification-report.md) (in Japanese) describes how the original COBOL programs, run with GnuCOBOL and stand-ins for CICS and other IBM parts, were compared with this version, and what was not checked. [boundary-values.zip](docs/verification/boundary-values.zip) holds the boundary value cases as CSV files.

## Behavior that looks like a bug

All of this comes from the original programs and is kept on purpose.

**Files**
- No file is recoverable (`RECOVERY(NONE)`): what a transaction or job wrote before it failed stays written.

**Accounts and cards**
- COACTUPC writes the account group into the ZIP code position and leaves the group empty.
- INTCALC looks up its rates by the account group (positions 113 to 122). The group is empty in the sample data, where `A000000000` stands in the ZIP code position, so all sample accounts get the `DEFAULT` rates.
- COACTUPC shows amounts with nine integer digits and reads them back from the screen, so saving an account cuts a ten-digit amount even when nobody touched it. Empty fields are saved as X'00'.
- An empty group or middle name in COACTUPC always counts as a change. After "Record changed by some one else" nothing can be saved until F12.
- When the customer cannot be locked, COACTUPC says "Changes committed to database" although nothing was saved. When only the customer cannot be rewritten, the account stays changed.
- COACTVWC and COACTUPC go on to read the customer when the account does not exist.
- COCRDUPC sets the CVV to 000 and accepts letters in the month and the year of the expiry date (see below). COCRDUPC and COCRDSLC look for the card number only, so COCRDUPC can assign a card to another account.
- COCRDLIC says "NO PREVIOUS PAGES TO DISPLAY" when F7 did go back to the first page, and offers a next page that the filter leaves empty.
- The page number of COCRDLIC has one digit. The page after 9 is numbered 1, and F7 does not go back from there.

**Payments and transactions**
- COBIL00C and COTRN02C take the highest transaction ID plus one. The end of the new payment record (FILLER) is copied from the last transaction.
- COBIL00C reduces the balance even when the card is not found or the transaction cannot be written. Of a balance of 1,000,000,000.00 or more it pays only the last nine integer digits. When these and the cents are all zero, it records a payment of 0.00 and leaves the balance unchanged, as often as the payment is confirmed.
- COBIL00C fills a short account number with zeros on the right.
- An account with several cards is an error for COACTVWC, COACTUPC and COTRN02C. COBIL00C pays with the lowest card number.
- COTRN00C, COTRN01C and COTRN02C show amounts with eight integer digits, so the ninth digit of an amount is missing.
- F5 in COTRN01C goes back to a list that leaves out the first transaction.

**Lists, users, menus**
- COTRN00C and COUSR00C abend with AEIP when the file is empty or the search key is behind the last record; so does COCRDLIC when there are no cards. After F7 they always offer a next page.
- A failed delete in COUSR03C says "Unable to Update User...". COUSR02C sends the stored password to the screen; the page hides it, but the value is in the page source.
- COUSR01C saves a user ID or password in lower case, but COSGN00C converts what is typed to upper case, so such a user cannot sign on.
- After the options 5 and 6 of the administrator menu, which are not installed, the next key only shows the menu again.

**Batch**
- INTCALC does not add interest to the last account and does not reset its cycle amounts.
- INTCALC abends at an account with several cards, because it takes the file status 02 of the READ by account number as an error. The accounts before it are already updated, and the interest transactions are lost.
- POSTTRAN changes the balances before it writes the transaction, so a duplicate transaction ID abends with the balances already changed. Its limit check has nine integer digits.
- TRANREPT adds the last transaction twice to the last page total and the grand total, and does not print the total of the last account. A transaction outside the dates of CBTRN03C ends the report without totals. An amount or total of zero is printed as spaces.
- PRTCATBL prints negative balances without a sign.
- CREASTMT cuts names at the first space and balances to nine digits, and cuts the end of the processing time.
- READACCT shows the debit of the record before when an account has a debit that is not zero.
- CBTRN01C checks the last transaction twice.
- CBCUS01C and CBACT03C print every record twice.
- The JCL of CBEXPORT defines the key one byte too far to the right: `KEYS(4 28)`, while the sequence number starts at offset 27.
- COMBTRAN needs a backup and interest transactions. Without one of them it ends with a JCL error and changes nothing.

## Differences from the original

- CBSTM03A has no limit on the number of cards and of transactions per card. The original has room for 51 cards with 10 transactions each. It also does not list the DD names of the job step.
- CBIMPORT writes the cards to CARDOUT. The JCL does not define it, so with that JCL the original may abend when it opens the file.
- READACCT writes a debit of 0.00 for the accounts before the first one without a debit. The original gives the field no value there, so its content is not defined.
- A terminal sends the fields the user changed. A browser sends all of them, so the web application passes on only those with a new value. Typing the same value again does not count as input.
- After a wrong password the field keeps what was typed. A click into it puts the cursor in or behind the old value, and new text is added there instead of replacing it, so clear the field first.
- Characters that code page 037 does not have become `?`.
- An online update waits up to 10 seconds for a record in use, for example while a batch job runs, and then reports a file error.

## Not checked on z/OS

These points follow IBM documentation, or are assumptions where it is not clear:

- POSTTRAN on a transaction master with records: file status 37.
- A VSAM file that never held a record, such as a transaction master that was defined again and got no transactions and no interest, is an empty file here. On z/OS it probably cannot be opened for input (file status 35): CBEXPORT and CBTRN01C would abend, and the first copy of TRANBKP and TRANREPT would end with return code 12. TRANBKP would then delete the transaction master and skip the step that defines it again (`COND=(4,LT)`). No amounts change.
- The transaction loaded by TRANFILE has X'00' in its amount. The screens show it as zero. CBEXPORT abends with S0C7 on it; run TRANBKP first, or export after the daily run.
- COBIL00C abends with ASRA when it cannot read the last transaction.
- COCRDUPC accepts letters as a month or a year when their low-order bits form a number from 1 to 12, or from 1950 to 2099.
- COUSR02C and COUSR03C accept F5 for a user ID that was typed on the screen itself, using the values displayed.
- The return codes 8 and 12 of COMBTRAN for duplicate transactions.
- COACTUPC rounds an amount typed with more than two decimal places to the nearest cent. An amount exactly halfway between two cents may differ by one cent.
- COBIL00C reads the missing digits on the right of a short account number as zeros.
- Reading the card of an account with several cards returns DUPKEY in the online programs and file status 02 in INTCALC.
- The SORT of TRANREPT does not say in which order it leaves transactions of the same card (no EQUALS). Here they stay in the order of the transaction master. On z/OS the order of the lines can differ, and with it the page totals and the grand total, which counts the last transaction twice.
- The SORT of COMBTRAN has no EQUALS either. When two transactions have the same ID, the first one after the SORT is kept. Here that is the one from the backup, before the interest transactions; on z/OS it can be the other one.
- The abend AEIP after a STARTBR that finds no record.
- When COACTUPC cannot rewrite the customer, the account stays changed: its SYNCPOINT ROLLBACK has no effect on files with `RECOVERY(NONE)`.
- An amount that becomes zero because its high-order digits do not fit is shown without a minus sign.
- SORT cuts the 41-byte lines of PRTCATBL to 40 bytes and fills the 328-byte records of CREASTMT with spaces to 350 bytes.
- The JCL of CBEXPORT puts the key at offset 28 and the program at 27, so on z/OS the OPEN of the export file may fail. The Java version writes the file.
