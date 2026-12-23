# Paragraphs and methods

Where to find each paragraph of `app/cbl` in the Java code. Classes are named after the programs (`CBTRN02C` is `Cbtrn02c`); the `...Support` classes hold paragraphs that several programs repeat. `-EXIT` paragraphs are left out.

The screens use `sendMap` and `receiveMap` of `OnlineSupport` for SEND MAP and RECEIVE MAP. Batch programs write their files at the end of the job, so the CLOSE paragraphs have no method of their own.

## Online programs

### COACTUPC

| Paragraph | Method |
|---|---|
| `0000-MAIN` | `Coactupc.procedureDivision` |
| `COMMON-RETURN` | `AccountCardSupport.returnToCics` |
| `1000-PROCESS-INPUTS` | `Coactupc.procedureDivision` |
| `1100-RECEIVE-MAP` | `Coactupc.receiveMapPara` |
| `1200-EDIT-MAP-INPUTS` | `Coactupc.editMapInputs` |
| `1205-COMPARE-OLD-NEW` | `Coactupc.noChangesFound` |
| `1210-EDIT-ACCOUNT` | `Coactupc.editAccount` |
| `1215-EDIT-MANDATORY` | `AccountEdits.editMandatory` |
| `1220-EDIT-YESNO` | `AccountEdits.editYesNo` |
| `1225-EDIT-ALPHA-REQD` | `AccountEdits.editAlphaReqd` |
| `1230-EDIT-ALPHANUM-REQD` | not performed in the original |
| `1235-EDIT-ALPHA-OPT` | `AccountEdits.editAlphaOpt` |
| `1240-EDIT-ALPHANUM-OPT` | not performed in the original |
| `1245-EDIT-NUM-REQD` | `AccountEdits.editNumReqd` |
| `1250-EDIT-SIGNED-9V2` | `AccountEdits.editSigned9v2` |
| `1260-EDIT-US-PHONE-NUM` | `AccountEdits.editUsPhoneNum` |
| `EDIT-AREA-CODE` | `AccountEdits.editUsPhoneNum` |
| `EDIT-US-PHONE-PREFIX` | `AccountEdits.editPhonePart` |
| `EDIT-US-PHONE-LINENUM` | `AccountEdits.editPhonePart` |
| `1265-EDIT-US-SSN` | `AccountEdits.editUsSsn` |
| `1270-EDIT-US-STATE-CD` | `AccountEdits.editUsStateCd` |
| `1275-EDIT-FICO-SCORE` | `AccountEdits.editFicoScore` |
| `1280-EDIT-US-STATE-ZIP-CD` | `AccountEdits.editUsStateZipCd` |
| `2000-DECIDE-ACTION` | `Coactupc.decideAction` |
| `3000-SEND-MAP` | `Coactupc.sendMapPara` |
| `3100-SCREEN-INIT` | `AccountCardSupport.screenInit` |
| `3200-SETUP-SCREEN-VARS` | `Coactupc.setupScreenVars` |
| `3201-SHOW-INITIAL-VALUES` | `Coactupc.setupScreenVars` |
| `3202-SHOW-ORIGINAL-VALUES` | `Coactupc.showOriginalValues` |
| `3203-SHOW-UPDATED-VALUES` | `Coactupc.showUpdatedValues` |
| `3250-SETUP-INFOMSG` | `Coactupc.setupInfomsg` |
| `3300-SETUP-SCREEN-ATTRS` | `Coactupc.setupScreenAttrs` |
| `3310-PROTECT-ALL-ATTRS` | `Coactupc.setupScreenAttrs` |
| `3320-UNPROTECT-FEW-ATTRS` | `Coactupc.setupScreenAttrs` |
| `3390-SETUP-INFOMSG-ATTRS` | `Coactupc.setupScreenAttrs` |
| `3400-SEND-SCREEN` | `AccountCardSupport.sendScreen` |
| `9000-READ-ACCT` | `Coactupc.readAcct` |
| `9200-GETCARDXREF-BYACCT` | `AccountSupport.getCardXrefByAcct` |
| `9300-GETACCTDATA-BYACCT` | `AccountSupport.getAcctDataByAcct` |
| `9400-GETCUSTDATA-BYCUST` | `AccountSupport.getCustDataByCust` |
| `9500-STORE-FETCHED-DATA` | `Coactupc.storeFetchedData` |
| `9600-WRITE-PROCESSING` | `Coactupc.writeProcessing` |
| `9700-CHECK-CHANGE-IN-REC` | `Coactupc.changedSinceRead` |
| `ABEND-ROUTINE` | `Region.run (AbendException)` |

### COACTVWC

| Paragraph | Method |
|---|---|
| `0000-MAIN` | `Coactvwc.procedureDivision` |
| `COMMON-RETURN` | `AccountCardSupport.returnToCics` |
| `1000-SEND-MAP` | `Coactvwc.sendMapPara` |
| `1100-SCREEN-INIT` | `AccountCardSupport.screenInit` |
| `1200-SETUP-SCREEN-VARS` | `Coactvwc.setupScreenVars` |
| `1300-SETUP-SCREEN-ATTRS` | `Coactvwc.setupScreenAttrs` |
| `1400-SEND-SCREEN` | `AccountCardSupport.sendScreen` |
| `2000-PROCESS-INPUTS` | `Coactvwc.processInputs` |
| `2100-RECEIVE-MAP` | `Coactvwc.processInputs` |
| `2200-EDIT-MAP-INPUTS` | `Coactvwc.processInputs` |
| `2210-EDIT-ACCOUNT` | `Coactvwc.editAccount` |
| `9000-READ-ACCT` | `AccountSupport.readAccount` |
| `9200-GETCARDXREF-BYACCT` | `AccountSupport.getCardXrefByAcct` |
| `9300-GETACCTDATA-BYACCT` | `AccountSupport.getAcctDataByAcct` |
| `9400-GETCUSTDATA-BYCUST` | `AccountSupport.getCustDataByCust` |
| `SEND-PLAIN-TEXT` | not reachable in the original: only for a program context that is neither ENTER nor REENTER |
| `SEND-LONG-TEXT` | not performed in the original |
| `ABEND-ROUTINE` | `Region.run (AbendException)` |

### COADM01C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `MenuSupport.procedureDivision` |
| `PROCESS-ENTER-KEY` | `MenuSupport.processEnterKey` |
| `RETURN-TO-SIGNON-SCREEN` | `MenuSupport.returnToSignonScreen` |
| `SEND-MENU-SCREEN` | `MenuSupport.sendMenuScreen` |
| `RECEIVE-MENU-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `BUILD-MENU-OPTIONS` | `MenuSupport.sendMenuScreen` |
| `PGMIDERR-ERR-PARA` | `Coadm01c.select` |

### COBIL00C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `Cobil00c.procedureDivision` |
| `PROCESS-ENTER-KEY` | `Cobil00c.processEnterKey` |
| `GET-CURRENT-TIMESTAMP` | `Cobil00c.currentTimestamp` |
| `RETURN-TO-PREV-SCREEN` | `OnlineSupport.returnToPrevScreen` |
| `SEND-BILLPAY-SCREEN` | `OnlineSupport.sendMap` |
| `RECEIVE-BILLPAY-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `READ-ACCTDAT-FILE` | `Cobil00c.readAcctdatFile` |
| `UPDATE-ACCTDAT-FILE` | `Cobil00c.updateAcctdatFile` |
| `READ-CXACAIX-FILE` | `Cobil00c.readCxacaixFile` |
| `STARTBR-TRANSACT-FILE` | `Cobil00c.lastTransactionId` |
| `READPREV-TRANSACT-FILE` | `Cobil00c.lastTransactionId` |
| `ENDBR-TRANSACT-FILE` | `Cobil00c.lastTransactionId` |
| `WRITE-TRANSACT-FILE` | `Cobil00c.writeTransactFile` |
| `CLEAR-CURRENT-SCREEN` | `Cobil00c.clearCurrentScreen` |
| `INITIALIZE-ALL-FIELDS` | `Cobil00c.initializeAllFields` |

### COCRDLIC

| Paragraph | Method |
|---|---|
| `0000-MAIN` | `Cocrdlic.procedureDivision` |
| `COMMON-RETURN` | `AccountCardSupport.returnToCics` |
| `1000-SEND-MAP` | `Cocrdlic.sendMapPara` |
| `1100-SCREEN-INIT` | `AccountCardSupport.screenInit` |
| `1200-SCREEN-ARRAY-INIT` | `Cocrdlic.sendMapPara` |
| `1250-SETUP-ARRAY-ATTRIBS` | `Cocrdlic.setupRowAttribute` |
| `1300-SETUP-SCREEN-ATTRS` | `Cocrdlic.setupScreenAttrs` |
| `1400-SETUP-MESSAGE` | `Cocrdlic.setupMessage` |
| `1500-SEND-SCREEN` | `AccountCardSupport.sendScreen` |
| `2000-RECEIVE-MAP` | `Cocrdlic.procedureDivision` |
| `2100-RECEIVE-SCREEN` | `Cocrdlic.receiveScreen` |
| `2200-EDIT-INPUTS` | `Cocrdlic.editInputs` |
| `2210-EDIT-ACCOUNT` | `Cocrdlic.editFilter` |
| `2220-EDIT-CARD` | `Cocrdlic.editFilter` |
| `2250-EDIT-ARRAY` | `Cocrdlic.editArray` |
| `9000-READ-FORWARD` | `Cocrdlic.readForward` |
| `9100-READ-BACKWARDS` | `Cocrdlic.readBackwards` |
| `9500-FILTER-RECORDS` | `Cocrdlic.excluded` |
| `SEND-PLAIN-TEXT` | not performed in the original |
| `SEND-LONG-TEXT` | not performed in the original |

### COCRDSLC

| Paragraph | Method |
|---|---|
| `0000-MAIN` | `Cocrdslc.procedureDivision` |
| `COMMON-RETURN` | `AccountCardSupport.returnToCics` |
| `1000-SEND-MAP` | `Cocrdslc.sendMapPara` |
| `1100-SCREEN-INIT` | `AccountCardSupport.screenInit` |
| `1200-SETUP-SCREEN-VARS` | `Cocrdslc.setupScreenVars` |
| `1300-SETUP-SCREEN-ATTRS` | `Cocrdslc.setupScreenAttrs` |
| `1400-SEND-SCREEN` | `AccountCardSupport.sendScreen` |
| `2000-PROCESS-INPUTS` | `Cocrdslc.processInputs` |
| `2100-RECEIVE-MAP` | `Cocrdslc.processInputs` |
| `2200-EDIT-MAP-INPUTS` | `Cocrdslc.processInputs` |
| `2210-EDIT-ACCOUNT` | `CardSupport.editAccount` |
| `2220-EDIT-CARD` | `CardSupport.editCard` |
| `9000-READ-DATA` | `Cocrdslc.getCardByAcctCard` |
| `9100-GETCARD-BYACCTCARD` | `Cocrdslc.getCardByAcctCard` |
| `9150-GETCARD-BYACCT` | not performed in the original |
| `SEND-LONG-TEXT` | not performed in the original |
| `SEND-PLAIN-TEXT` | not reachable in the original: only for a program context that is neither ENTER nor REENTER |
| `ABEND-ROUTINE` | `Region.run (AbendException)` |

### COCRDUPC

| Paragraph | Method |
|---|---|
| `0000-MAIN` | `Cocrdupc.procedureDivision` |
| `COMMON-RETURN` | `AccountCardSupport.returnToCics` |
| `1000-PROCESS-INPUTS` | `Cocrdupc.procedureDivision` |
| `1100-RECEIVE-MAP` | `Cocrdupc.receiveMapPara` |
| `1200-EDIT-MAP-INPUTS` | `Cocrdupc.editMapInputs` |
| `1210-EDIT-ACCOUNT` | `CardSupport.editAccount` |
| `1220-EDIT-CARD` | `CardSupport.editCard` |
| `1230-EDIT-NAME` | `Cocrdupc.editName` |
| `1240-EDIT-CARDSTATUS` | `Cocrdupc.edit` |
| `1250-EDIT-EXPIRY-MON` | `Cocrdupc.edit` |
| `1260-EDIT-EXPIRY-YEAR` | `Cocrdupc.edit` |
| `2000-DECIDE-ACTION` | `Cocrdupc.decideAction` |
| `3000-SEND-MAP` | `Cocrdupc.sendMapPara` |
| `3100-SCREEN-INIT` | `AccountCardSupport.screenInit` |
| `3200-SETUP-SCREEN-VARS` | `Cocrdupc.setupScreenVars` |
| `3250-SETUP-INFOMSG` | `Cocrdupc.setupInfomsg` |
| `3300-SETUP-SCREEN-ATTRS` | `Cocrdupc.setupScreenAttrs` |
| `3400-SEND-SCREEN` | `AccountCardSupport.sendScreen` |
| `9000-READ-DATA` | `Cocrdupc.readData` |
| `9100-GETCARD-BYACCTCARD` | `Cocrdupc.getCardByAcctCard` |
| `9200-WRITE-PROCESSING` | `Cocrdupc.writeProcessing` |
| `9300-CHECK-CHANGE-IN-REC` | `Cocrdupc.changedSinceRead` |
| `ABEND-ROUTINE` | `Region.run (AbendException)` |

### COMEN01C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `MenuSupport.procedureDivision` |
| `PROCESS-ENTER-KEY` | `MenuSupport.processEnterKey` |
| `RETURN-TO-SIGNON-SCREEN` | `MenuSupport.returnToSignonScreen` |
| `SEND-MENU-SCREEN` | `MenuSupport.sendMenuScreen` |
| `RECEIVE-MENU-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `BUILD-MENU-OPTIONS` | `MenuSupport.sendMenuScreen` |

### CORPT00C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `Corpt00c.procedureDivision` |
| `PROCESS-ENTER-KEY` | `Corpt00c.processEnterKey` |
| `SUBMIT-JOB-TO-INTRDR` | `Corpt00c.submitJobToIntrdr` |
| `WIRTE-JOBSUB-TDQ` | `Corpt00c.submitJobToIntrdr` |
| `RETURN-TO-PREV-SCREEN` | `OnlineSupport.returnToPrevScreen` |
| `SEND-TRNRPT-SCREEN` | `Corpt00c.sendTrnrptScreen` |
| `RETURN-TO-CICS` | `OnlineSupport.returnToCics` |
| `RECEIVE-TRNRPT-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `INITIALIZE-ALL-FIELDS` | `Corpt00c.initializeAllFields` |

### COSGN00C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `Cosgn00c.procedureDivision` |
| `PROCESS-ENTER-KEY` | `Cosgn00c.processEnterKey` |
| `SEND-SIGNON-SCREEN` | `Cosgn00c.sendSignonScreen` |
| `SEND-PLAIN-TEXT` | `Cosgn00c.procedureDivision` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `READ-USER-SEC-FILE` | `Cosgn00c.readUserSecFile` |

### COTRN00C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `ListSupport.procedureDivision` |
| `PROCESS-ENTER-KEY` | `ListSupport.processEnterKey` |
| `PROCESS-PF7-KEY` | `ListSupport.processPf7Key` |
| `PROCESS-PF8-KEY` | `ListSupport.processPf8Key` |
| `PROCESS-PAGE-FORWARD` | `ListSupport.processPageForward` |
| `PROCESS-PAGE-BACKWARD` | `ListSupport.processPageBackward` |
| `POPULATE-TRAN-DATA` | `Cotrn00c.populate` |
| `INITIALIZE-TRAN-DATA` | `Cotrn00c.clear` |
| `RETURN-TO-PREV-SCREEN` | `OnlineSupport.returnToPrevScreen` |
| `SEND-TRNLST-SCREEN` | `OnlineSupport.sendMap` |
| `RECEIVE-TRNLST-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `STARTBR-TRANSACT-FILE` | `ListSupport.startBrowse` |
| `READNEXT-TRANSACT-FILE` | `ListSupport.readNext` |
| `READPREV-TRANSACT-FILE` | `ListSupport.readPrev` |
| `ENDBR-TRANSACT-FILE` | `ListSupport.processPageForward / processPageBackward` |

### COTRN01C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `Cotrn01c.procedureDivision` |
| `PROCESS-ENTER-KEY` | `Cotrn01c.processEnterKey` |
| `RETURN-TO-PREV-SCREEN` | `OnlineSupport.returnToPrevScreen` |
| `SEND-TRNVIEW-SCREEN` | `OnlineSupport.sendMap` |
| `RECEIVE-TRNVIEW-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `READ-TRANSACT-FILE` | `Cotrn01c.readTransactFile` |
| `CLEAR-CURRENT-SCREEN` | `Cotrn01c.clearCurrentScreen` |
| `INITIALIZE-ALL-FIELDS` | `Cotrn01c.clearCurrentScreen` |

### COTRN02C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `Cotrn02c.procedureDivision` |
| `PROCESS-ENTER-KEY` | `Cotrn02c.processEnterKey` |
| `VALIDATE-INPUT-KEY-FIELDS` | `Cotrn02c.validateInputKeyFields` |
| `VALIDATE-INPUT-DATA-FIELDS` | `Cotrn02c.validateInputDataFields` |
| `ADD-TRANSACTION` | `Cotrn02c.addTransaction` |
| `COPY-LAST-TRAN-DATA` | `Cotrn02c.copyLastTranData` |
| `RETURN-TO-PREV-SCREEN` | `OnlineSupport.returnToPrevScreen` |
| `SEND-TRNADD-SCREEN` | `Cotrn02c.sendTrnaddScreen` |
| `RECEIVE-TRNADD-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `READ-CXACAIX-FILE` | `Cotrn02c.readXref` |
| `READ-CCXREF-FILE` | `Cotrn02c.readXref` |
| `STARTBR-TRANSACT-FILE` | `Cotrn02c.readLastTransaction` |
| `READPREV-TRANSACT-FILE` | `Cotrn02c.readLastTransaction` |
| `ENDBR-TRANSACT-FILE` | `Cotrn02c.readLastTransaction` |
| `WRITE-TRANSACT-FILE` | `Cotrn02c.writeTransactFile` |
| `CLEAR-CURRENT-SCREEN` | `Cotrn02c.procedureDivision` |
| `INITIALIZE-ALL-FIELDS` | `Cotrn02c.initializeAllFields` |

### COUSR00C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `ListSupport.procedureDivision` |
| `PROCESS-ENTER-KEY` | `ListSupport.processEnterKey` |
| `PROCESS-PF7-KEY` | `ListSupport.processPf7Key` |
| `PROCESS-PF8-KEY` | `ListSupport.processPf8Key` |
| `PROCESS-PAGE-FORWARD` | `ListSupport.processPageForward` |
| `PROCESS-PAGE-BACKWARD` | `ListSupport.processPageBackward` |
| `POPULATE-USER-DATA` | `Cousr00c.populate` |
| `INITIALIZE-USER-DATA` | `Cousr00c.clear` |
| `RETURN-TO-PREV-SCREEN` | `OnlineSupport.returnToPrevScreen` |
| `SEND-USRLST-SCREEN` | `OnlineSupport.sendMap` |
| `RECEIVE-USRLST-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `STARTBR-USER-SEC-FILE` | `ListSupport.startBrowse` |
| `READNEXT-USER-SEC-FILE` | `ListSupport.readNext` |
| `READPREV-USER-SEC-FILE` | `ListSupport.readPrev` |
| `ENDBR-USER-SEC-FILE` | `ListSupport.processPageForward / processPageBackward` |

### COUSR01C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `Cousr01c.procedureDivision` |
| `PROCESS-ENTER-KEY` | `Cousr01c.processEnterKey` |
| `RETURN-TO-PREV-SCREEN` | `OnlineSupport.returnToPrevScreen` |
| `SEND-USRADD-SCREEN` | `OnlineSupport.sendMap` |
| `RECEIVE-USRADD-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `WRITE-USER-SEC-FILE` | `Cousr01c.writeUserSecFile` |
| `CLEAR-CURRENT-SCREEN` | `Cousr01c.procedureDivision` |
| `INITIALIZE-ALL-FIELDS` | `Cousr01c.initializeAllFields` |

### COUSR02C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `Cousr02c.procedureDivision` |
| `PROCESS-ENTER-KEY` | `Cousr02c.processEnterKey` |
| `UPDATE-USER-INFO` | `Cousr02c.updateUserInfo` |
| `RETURN-TO-PREV-SCREEN` | `OnlineSupport.returnToPrevScreen` |
| `SEND-USRUPD-SCREEN` | `OnlineSupport.sendMap` |
| `RECEIVE-USRUPD-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `READ-USER-SEC-FILE` | `Cousr02c.readUserSecFile` |
| `UPDATE-USER-SEC-FILE` | `Cousr02c.updateUserSecFile` |
| `CLEAR-CURRENT-SCREEN` | `Cousr02c.clearCurrentScreen` |
| `INITIALIZE-ALL-FIELDS` | `Cousr02c.clearCurrentScreen` |

### COUSR03C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `Cousr03c.procedureDivision` |
| `PROCESS-ENTER-KEY` | `Cousr03c.processEnterKey` |
| `DELETE-USER-INFO` | `Cousr03c.deleteUserInfo` |
| `RETURN-TO-PREV-SCREEN` | `OnlineSupport.returnToPrevScreen` |
| `SEND-USRDEL-SCREEN` | `OnlineSupport.sendMap` |
| `RECEIVE-USRDEL-SCREEN` | `OnlineSupport.receiveMap` |
| `POPULATE-HEADER-INFO` | `OnlineSupport.populateHeaderInfo` |
| `READ-USER-SEC-FILE` | `Cousr03c.readUserSecFile` |
| `DELETE-USER-SEC-FILE` | `Cousr03c.deleteUserSecFile` |
| `CLEAR-CURRENT-SCREEN` | `Cousr03c.procedureDivision` |
| `INITIALIZE-ALL-FIELDS` | `Cousr03c.initializeAllFields` |

### CSUTLDTC

| Paragraph | Method |
|---|---|
| `A000-MAIN` | `Csutldtc.call` |

## Batch programs

### CBACT01C

| Paragraph | Method |
|---|---|
| `1000-ACCTFILE-GET-NEXT` | `Cbact01c.run` |
| `1100-DISPLAY-ACCT-RECORD` | `Cbact01c.displayAcctRecord` |
| `1300-POPUL-ACCT-RECORD` | `Cbact01c.populAcctRecord` |
| `1350-WRITE-ACCT-RECORD` | `Cbact01c.run` |
| `1400-POPUL-ARRAY-RECORD` | `Cbact01c.populArrayRecord` |
| `1450-WRITE-ARRY-RECORD` | `Cbact01c.run` |
| `1500-POPUL-VBRC-RECORD` | `Cbact01c.populVbrcRecord` |
| `1550-WRITE-VB1-RECORD` | `Cbact01c.populVbrcRecord` |
| `1575-WRITE-VB2-RECORD` | `Cbact01c.populVbrcRecord` |
| `0000-ACCTFILE-OPEN` | `Cbact01c.run` |
| `2000-OUTFILE-OPEN` | `Cbact01c.run` |
| `3000-ARRFILE-OPEN` | `Cbact01c.run` |
| `4000-VBRFILE-OPEN` | `Cbact01c.run` |
| `9000-ACCTFILE-CLOSE` | `BatchEnvironment.flush` |
| `9999-ABEND-PROGRAM` | `BatchSupport.abend` |
| `9910-DISPLAY-IO-STATUS` | `BatchSupport.displayIoStatus` |

### CBACT02C

| Paragraph | Method |
|---|---|
| `1000-CARDFILE-GET-NEXT` | `Cbact02c.run` |
| `0000-CARDFILE-OPEN` | `Cbact02c.run` |
| `9000-CARDFILE-CLOSE` | `BatchEnvironment.flush` |
| `9999-ABEND-PROGRAM` | `BatchSupport.abend` |
| `9910-DISPLAY-IO-STATUS` | `BatchSupport.displayIoStatus` |

### CBACT03C

| Paragraph | Method |
|---|---|
| `1000-XREFFILE-GET-NEXT` | `Cbact03c.run` |
| `0000-XREFFILE-OPEN` | `Cbact03c.run` |
| `9000-XREFFILE-CLOSE` | `BatchEnvironment.flush` |
| `9999-ABEND-PROGRAM` | `BatchSupport.abend` |
| `9910-DISPLAY-IO-STATUS` | `BatchSupport.displayIoStatus` |

### CBACT04C

| Paragraph | Method |
|---|---|
| `0000-TCATBALF-OPEN` | `Cbact04c.Run.procedureDivision` |
| `0100-XREFFILE-OPEN` | `Cbact04c.Run.procedureDivision` |
| `0200-DISCGRP-OPEN` | `Cbact04c.Run.procedureDivision` |
| `0300-ACCTFILE-OPEN` | `Cbact04c.Run.procedureDivision` |
| `0400-TRANFILE-OPEN` | `Cbact04c.Run.procedureDivision` |
| `1000-TCATBALF-GET-NEXT` | `Cbact04c.Run.tcatbalGetNext` |
| `1050-UPDATE-ACCOUNT` | `Cbact04c.Run.updateAccount` |
| `1100-GET-ACCT-DATA` | `Cbact04c.Run.getAcctData` |
| `1110-GET-XREF-DATA` | `Cbact04c.Run.getXrefData` |
| `1200-GET-INTEREST-RATE` | `Cbact04c.Run.getInterestRate` |
| `1200-A-GET-DEFAULT-INT-RATE` | `Cbact04c.Run.getInterestRate` |
| `1300-COMPUTE-INTEREST` | `Cbact04c.Run.computeInterest` |
| `1300-B-WRITE-TX` | `Cbact04c.Run.writeTx` |
| `1400-COMPUTE-FEES` | `Cbact04c.Run.computeFees` |
| `9000-TCATBALF-CLOSE` | `BatchEnvironment.flush` |
| `9100-XREFFILE-CLOSE` | `BatchEnvironment.flush` |
| `9200-DISCGRP-CLOSE` | `BatchEnvironment.flush` |
| `9300-ACCTFILE-CLOSE` | `BatchEnvironment.flush` |
| `9400-TRANFILE-CLOSE` | `BatchEnvironment.flush` |
| `Z-GET-DB2-FORMAT-TIMESTAMP` | `CobolClock.db2Timestamp` |
| `9999-ABEND-PROGRAM` | `BatchSupport.abend` |
| `9910-DISPLAY-IO-STATUS` | `BatchSupport.displayIoStatus` |

### CBCUS01C

| Paragraph | Method |
|---|---|
| `1000-CUSTFILE-GET-NEXT` | `Cbcus01c.run` |
| `0000-CUSTFILE-OPEN` | `Cbcus01c.run` |
| `9000-CUSTFILE-CLOSE` | `BatchEnvironment.flush` |
| `Z-ABEND-PROGRAM` | `BatchSupport.abend` |
| `Z-DISPLAY-IO-STATUS` | `BatchSupport.displayIoStatus` |

### CBEXPORT

| Paragraph | Method |
|---|---|
| `0000-MAIN-PROCESSING` | `Cbexport.run` |
| `1000-INITIALIZE` | `Cbexport.run` |
| `1050-GENERATE-TIMESTAMP` | `Cbexport.run` |
| `1100-OPEN-FILES` | `Cbexport.run` |
| `2000-EXPORT-CUSTOMERS` | `Cbexport.run` |
| `2100-READ-CUSTOMER-RECORD` | `Cbexport.export` |
| `2200-CREATE-CUSTOMER-EXP-REC` | `Cbexport.createExportRecord` |
| `3000-EXPORT-ACCOUNTS` | `Cbexport.run` |
| `3100-READ-ACCOUNT-RECORD` | `Cbexport.export` |
| `3200-CREATE-ACCOUNT-EXP-REC` | `Cbexport.createExportRecord` |
| `4000-EXPORT-XREFS` | `Cbexport.run` |
| `4100-READ-XREF-RECORD` | `Cbexport.export` |
| `4200-CREATE-XREF-EXPORT-RECORD` | `Cbexport.createExportRecord` |
| `5000-EXPORT-TRANSACTIONS` | `Cbexport.run` |
| `5100-READ-TRANSACTION-RECORD` | `Cbexport.export` |
| `5200-CREATE-TRAN-EXP-REC` | `Cbexport.createExportRecord` |
| `5500-EXPORT-CARDS` | `Cbexport.run` |
| `5600-READ-CARD-RECORD` | `Cbexport.export` |
| `5700-CREATE-CARD-EXPORT-RECORD` | `Cbexport.createExportRecord` |
| `6000-FINALIZE` | `Cbexport.run` |
| `9999-ABEND-PROGRAM` | `BatchSupport.abend` |

### CBIMPORT

| Paragraph | Method |
|---|---|
| `0000-MAIN-PROCESSING` | `Cbimport.run` |
| `1000-INITIALIZE` | `Cbimport.run` |
| `1100-OPEN-FILES` | `Cbimport.run` |
| `2000-PROCESS-EXPORT-FILE` | `Cbimport.run` |
| `2100-READ-EXPORT-RECORD` | `Cbimport.run` |
| `2200-PROCESS-RECORD-BY-TYPE` | `Cbimport.run` |
| `2300-PROCESS-CUSTOMER-RECORD` | `Cbimport.restore` |
| `2400-PROCESS-ACCOUNT-RECORD` | `Cbimport.restore` |
| `2500-PROCESS-XREF-RECORD` | `Cbimport.restore` |
| `2600-PROCESS-TRAN-RECORD` | `Cbimport.restore` |
| `2650-PROCESS-CARD-RECORD` | `Cbimport.restore` |
| `2700-PROCESS-UNKNOWN-RECORD` | `Cbimport.unknownRecord` |
| `2750-WRITE-ERROR` | `Cbimport.unknownRecord` |
| `3000-VALIDATE-IMPORT` | `Cbimport.run` |
| `4000-FINALIZE` | `Cbimport.run` |
| `9999-ABEND-PROGRAM` | `BatchSupport.abend` |

### CBSTM03A

| Paragraph | Method |
|---|---|
| `0000-START` | `Cbstm03a.run` |
| `1000-MAINLINE` | `Cbstm03a.run` |
| `9999-GOBACK` | `Cbstm03a.run` |
| `1000-XREFFILE-GET-NEXT` | `Cbstm03a.run` |
| `2000-CUSTFILE-GET` | `Cbstm03a.run` |
| `3000-ACCTFILE-GET` | `Cbstm03a.run` |
| `4000-TRNXFILE-GET` | `Cbstm03a.trnxfileGet` |
| `5000-CREATE-STATEMENT` | `Cbstm03a.createStatement` |
| `5100-WRITE-HTML-HEADER` | `Cbstm03a.writeHtmlHeader` |
| `5200-WRITE-HTML-NMADBS` | `Cbstm03a.writeHtmlNmadbs` |
| `6000-WRITE-TRANS` | `Cbstm03a.writeTrans` |
| `8100-FILE-OPEN` | `Cbstm03a.run` |
| `8100-TRNXFILE-OPEN` | `Cbstm03a.readTrnx` |
| `8200-XREFFILE-OPEN` | `Cbstm03a.run` |
| `8300-CUSTFILE-OPEN` | `Cbstm03a.run` |
| `8400-ACCTFILE-OPEN` | `Cbstm03a.run` |
| `8500-READTRNX-READ` | `Cbstm03a.readTrnx` |
| `9100-TRNXFILE-CLOSE` | `BatchEnvironment.flush` |
| `9200-XREFFILE-CLOSE` | `BatchEnvironment.flush` |
| `9300-CUSTFILE-CLOSE` | `BatchEnvironment.flush` |
| `9400-ACCTFILE-CLOSE` | `BatchEnvironment.flush` |
| `9999-ABEND-PROGRAM` | `Cbstm03a.error` |

### CBSTM03B

| Paragraph | Method |
|---|---|
| `0000-START` | `BatchEnvironment.openInput, IndexedFile.read (called by Cbstm03a)` |
| `9999-GOBACK` | `BatchEnvironment.openInput, IndexedFile.read (called by Cbstm03a)` |
| `1000-TRNXFILE-PROC` | `BatchEnvironment.openInput, IndexedFile.read (called by Cbstm03a)` |
| `2000-XREFFILE-PROC` | `BatchEnvironment.openInput, IndexedFile.read (called by Cbstm03a)` |
| `3000-CUSTFILE-PROC` | `BatchEnvironment.openInput, IndexedFile.read (called by Cbstm03a)` |
| `4000-ACCTFILE-PROC` | `BatchEnvironment.openInput, IndexedFile.read (called by Cbstm03a)` |

### CBTRN01C

| Paragraph | Method |
|---|---|
| `MAIN-PARA` | `Cbtrn01c.run` |
| `1000-DALYTRAN-GET-NEXT` | `Cbtrn01c.run` |
| `2000-LOOKUP-XREF` | `Cbtrn01c.verify` |
| `3000-READ-ACCOUNT` | `Cbtrn01c.verify` |
| `0000-DALYTRAN-OPEN` | `Cbtrn01c.run` |
| `0100-CUSTFILE-OPEN` | `Cbtrn01c.run` |
| `0200-XREFFILE-OPEN` | `Cbtrn01c.run` |
| `0300-CARDFILE-OPEN` | `Cbtrn01c.run` |
| `0400-ACCTFILE-OPEN` | `Cbtrn01c.run` |
| `0500-TRANFILE-OPEN` | `Cbtrn01c.run` |
| `9000-DALYTRAN-CLOSE` | `BatchEnvironment.flush` |
| `9100-CUSTFILE-CLOSE` | `BatchEnvironment.flush` |
| `9200-XREFFILE-CLOSE` | `BatchEnvironment.flush` |
| `9300-CARDFILE-CLOSE` | `BatchEnvironment.flush` |
| `9400-ACCTFILE-CLOSE` | `BatchEnvironment.flush` |
| `9500-TRANFILE-CLOSE` | `BatchEnvironment.flush` |
| `Z-ABEND-PROGRAM` | `BatchSupport.abend` |
| `Z-DISPLAY-IO-STATUS` | `BatchSupport.displayIoStatus` |

### CBTRN02C

| Paragraph | Method |
|---|---|
| `0000-DALYTRAN-OPEN` | `Cbtrn02c.Run.procedureDivision` |
| `0100-TRANFILE-OPEN` | `Cbtrn02c.Run.procedureDivision` |
| `0200-XREFFILE-OPEN` | `Cbtrn02c.Run.procedureDivision` |
| `0300-DALYREJS-OPEN` | `Cbtrn02c.Run.procedureDivision` |
| `0400-ACCTFILE-OPEN` | `Cbtrn02c.Run.procedureDivision` |
| `0500-TCATBALF-OPEN` | `Cbtrn02c.Run.procedureDivision` |
| `1000-DALYTRAN-GET-NEXT` | `Cbtrn02c.Run.dalytranGetNext` |
| `1500-VALIDATE-TRAN` | `Cbtrn02c.Run.validateTran` |
| `1500-A-LOOKUP-XREF` | `Cbtrn02c.Run.lookupXref` |
| `1500-B-LOOKUP-ACCT` | `Cbtrn02c.Run.lookupAcct` |
| `2000-POST-TRANSACTION` | `Cbtrn02c.Run.postTransaction` |
| `2500-WRITE-REJECT-REC` | `Cbtrn02c.Run.writeRejectRec` |
| `2700-UPDATE-TCATBAL` | `Cbtrn02c.Run.updateTcatbal` |
| `2700-A-CREATE-TCATBAL-REC` | `Cbtrn02c.Run.createTcatbalRec` |
| `2700-B-UPDATE-TCATBAL-REC` | `Cbtrn02c.Run.updateTcatbalRec` |
| `2800-UPDATE-ACCOUNT-REC` | `Cbtrn02c.Run.updateAccountRec` |
| `2900-WRITE-TRANSACTION-FILE` | `Cbtrn02c.Run.writeTransactionFile` |
| `9000-DALYTRAN-CLOSE` | `BatchEnvironment.flush` |
| `9100-TRANFILE-CLOSE` | `BatchEnvironment.flush` |
| `9200-XREFFILE-CLOSE` | `BatchEnvironment.flush` |
| `9300-DALYREJS-CLOSE` | `BatchEnvironment.flush` |
| `9400-ACCTFILE-CLOSE` | `BatchEnvironment.flush` |
| `9500-TCATBALF-CLOSE` | `BatchEnvironment.flush` |
| `Z-GET-DB2-FORMAT-TIMESTAMP` | `CobolClock.db2Timestamp` |
| `9999-ABEND-PROGRAM` | `BatchSupport.abend` |
| `9910-DISPLAY-IO-STATUS` | `BatchSupport.displayIoStatus` |

### CBTRN03C

| Paragraph | Method |
|---|---|
| `0550-DATEPARM-READ` | `Cbtrn03c.run` |
| `1000-TRANFILE-GET-NEXT` | `Cbtrn03c.report` |
| `1100-WRITE-TRANSACTION-REPORT` | `Cbtrn03c.writeTransactionReport` |
| `1110-WRITE-PAGE-TOTALS` | `Cbtrn03c.writePageTotals` |
| `1120-WRITE-ACCOUNT-TOTALS` | `Cbtrn03c.writeAccountTotals` |
| `1110-WRITE-GRAND-TOTALS` | `Cbtrn03c.report` |
| `1120-WRITE-HEADERS` | `Cbtrn03c.writeHeaders` |
| `1111-WRITE-REPORT-REC` | `Cbtrn03c.write` |
| `1120-WRITE-DETAIL` | `Cbtrn03c.writeDetail` |
| `0000-TRANFILE-OPEN` | `Cbtrn03c.run` |
| `0100-REPTFILE-OPEN` | `Cbtrn03c.run` |
| `0200-CARDXREF-OPEN` | `Cbtrn03c.run` |
| `0300-TRANTYPE-OPEN` | `Cbtrn03c.run` |
| `0400-TRANCATG-OPEN` | `Cbtrn03c.run` |
| `0500-DATEPARM-OPEN` | `Cbtrn03c.run` |
| `1500-A-LOOKUP-XREF` | `Cbtrn03c.report` |
| `1500-B-LOOKUP-TRANTYPE` | `Cbtrn03c.report` |
| `1500-C-LOOKUP-TRANCATG` | `Cbtrn03c.report` |
| `9000-TRANFILE-CLOSE` | `BatchEnvironment.flush` |
| `9100-REPTFILE-CLOSE` | `BatchEnvironment.flush` |
| `9200-CARDXREF-CLOSE` | `BatchEnvironment.flush` |
| `9300-TRANTYPE-CLOSE` | `BatchEnvironment.flush` |
| `9400-TRANCATG-CLOSE` | `BatchEnvironment.flush` |
| `9500-DATEPARM-CLOSE` | `BatchEnvironment.flush` |
| `9999-ABEND-PROGRAM` | `BatchSupport.abend` |
| `9910-DISPLAY-IO-STATUS` | `BatchSupport.displayIoStatus` |

### COBSWAIT

| Paragraph | Method |
|---|---|
| `(no paragraphs)` | `Cobswait.run` |

## Copybooks with paragraphs

| Copybook | Paragraph | Method |
|---|---|---|
| `CSUTLDPY` | `EDIT-DATE-CCYYMMDD` | `AccountEdits.editDateCcyymmdd` |
| `CSUTLDPY` | `EDIT-YEAR-CCYY` | `AccountEdits.editYearCcyy` |
| `CSUTLDPY` | `EDIT-MONTH`, `EDIT-DAY`, `EDIT-DAY-MONTH-YEAR` | `AccountEdits.editDateCcyymmdd` |
| `CSUTLDPY` | `EDIT-DATE-LE` | `AccountEdits.editDateLe` |
| `CSUTLDPY` | `EDIT-DATE-OF-BIRTH` | `AccountEdits.editDateOfBirth` |
| `CSSTRPFY` | `YYYY-STORE-PFKEY` | `Aid.folded` |
