-- Each VSAM file is a table. "record" holds the fixed-length record exactly as the programs read
-- and write it, one byte per character, including X'00' that a text column cannot store. All other
-- columns are computed from it, so they can be queried but never disagree with the record.

-- The EBCDIC (code page 037) bytes of a key, so that keys sort as in a KSDS.
CREATE OR REPLACE FUNCTION ebcdic(b bytea) RETURNS bytea LANGUAGE plpgsql IMMUTABLE STRICT PARALLEL SAFE AS $$
DECLARE
    codes CONSTANT bytea := '\x00010203372d2e2f1605250b0c0d0e0f101112133c3d322618193f271c1d1e1f405a7f7b5b6c507d4d5d5c4e6b604b61f0f1f2f3f4f5f6f7f8f97a5e4c7e6e6f7cc1c2c3c4c5c6c7c8c9d1d2d3d4d5d6d7d8d9e2e3e4e5e6e7e8e9bae0bbb06d79818283848586878889919293949596979899a2a3a4a5a6a7a8a9c04fd0a107202122232415061728292a2b2c090a1b30311a333435360838393a3b04143eff41aa4ab19fb26ab5bdb49a8a5fcaafbc908feafabea0b6b39dda9b8bb7b8b9ab6465626663679e687471727378757677ac69edeeebefecbf80fdfefbfcadae594445424643479c4854515253585556578c49cdcecbcfcce170dddedbdc8d8edf';
BEGIN
    FOR i IN 0 .. octet_length(b) - 1 LOOP
        b := set_byte(b, i, get_byte(codes, get_byte(b, i)));
    END LOOP;
    RETURN b;
END $$;

-- A PIC X item, or a PIC 9 item without decimals, as text: X'00' as a space, no trailing spaces.
CREATE OR REPLACE FUNCTION pic_x(b bytea) RETURNS text LANGUAGE plpgsql IMMUTABLE STRICT PARALLEL SAFE AS $$
DECLARE
    p int := position('\x00'::bytea IN b);
BEGIN
    WHILE p > 0 LOOP
        b := set_byte(b, p - 1, 32);
        p := position('\x00'::bytea IN b);
    END LOOP;
    RETURN rtrim(convert_from(b, 'LATIN1'));
END $$;

-- A PIC S9(n)V9(scale) item: the last digit carries the sign. NULL when the item is not numeric.
CREATE OR REPLACE FUNCTION pic_s9(b bytea, scale int) RETURNS numeric LANGUAGE plpgsql IMMUTABLE STRICT PARALLEL SAFE AS $$
DECLARE
    t text := pic_x(b);
    digit int := strpos('{ABCDEFGHI}JKLMNOPQR0123456789', right(t, 1)) - 1;
    v numeric;
BEGIN
    IF length(t) < octet_length(b) OR digit < 0 OR left(t, -1) !~ '^[0-9]*$' THEN
        RETURN NULL;
    END IF;
    v := (left(t, -1) || digit % 10)::numeric / 10::numeric ^ scale;
    RETURN CASE WHEN digit BETWEEN 10 AND 19 THEN -v ELSE v END;
END $$;
-- CVACT01Y ACCOUNT-RECORD: ACCTDATA.VSAM.KSDS
CREATE TABLE IF NOT EXISTS account (
    record bytea NOT NULL CHECK (octet_length(record) = 300),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 11))) STORED,
    acct_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 11))) STORED,
    acct_active_status text GENERATED ALWAYS AS (pic_x(substring(record FROM 12 FOR 1))) STORED,
    acct_curr_bal numeric(12, 2) GENERATED ALWAYS AS (pic_s9(substring(record FROM 13 FOR 12), 2)) STORED,
    acct_credit_limit numeric(12, 2) GENERATED ALWAYS AS (pic_s9(substring(record FROM 25 FOR 12), 2)) STORED,
    acct_cash_credit_limit numeric(12, 2) GENERATED ALWAYS AS (pic_s9(substring(record FROM 37 FOR 12), 2)) STORED,
    acct_open_date text GENERATED ALWAYS AS (pic_x(substring(record FROM 49 FOR 10))) STORED,
    acct_expiraion_date text GENERATED ALWAYS AS (pic_x(substring(record FROM 59 FOR 10))) STORED,
    acct_reissue_date text GENERATED ALWAYS AS (pic_x(substring(record FROM 69 FOR 10))) STORED,
    acct_curr_cyc_credit numeric(12, 2) GENERATED ALWAYS AS (pic_s9(substring(record FROM 79 FOR 12), 2)) STORED,
    acct_curr_cyc_debit numeric(12, 2) GENERATED ALWAYS AS (pic_s9(substring(record FROM 91 FOR 12), 2)) STORED,
    acct_addr_zip text GENERATED ALWAYS AS (pic_x(substring(record FROM 103 FOR 10))) STORED,
    acct_group_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 113 FOR 10))) STORED
);

-- CVACT02Y CARD-RECORD: CARDDATA.VSAM.KSDS, alternate index CARDDATA.VSAM.AIX by account
CREATE TABLE IF NOT EXISTS card (
    record bytea NOT NULL CHECK (octet_length(record) = 150),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 16))) STORED,
    card_num text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 16))) STORED,
    card_acct_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 17 FOR 11))) STORED,
    card_cvv_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 28 FOR 3))) STORED,
    card_embossed_name text GENERATED ALWAYS AS (pic_x(substring(record FROM 31 FOR 50))) STORED,
    card_expiraion_date text GENERATED ALWAYS AS (pic_x(substring(record FROM 81 FOR 10))) STORED,
    card_active_status text GENERATED ALWAYS AS (pic_x(substring(record FROM 91 FOR 1))) STORED
);
CREATE INDEX IF NOT EXISTS card_alternate_index ON card (substring(record FROM 17 FOR 11), vsam_key);

-- CVACT03Y CARD-XREF-RECORD: CARDXREF.VSAM.KSDS, alternate index CARDXREF.VSAM.AIX by account
CREATE TABLE IF NOT EXISTS card_xref (
    record bytea NOT NULL CHECK (octet_length(record) = 50),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 16))) STORED,
    xref_card_num text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 16))) STORED,
    xref_cust_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 17 FOR 9))) STORED,
    xref_acct_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 26 FOR 11))) STORED
);
CREATE INDEX IF NOT EXISTS card_xref_alternate_index ON card_xref (substring(record FROM 26 FOR 11), vsam_key);

-- CVCUS01Y CUSTOMER-RECORD: CUSTDATA.VSAM.KSDS
CREATE TABLE IF NOT EXISTS customer (
    record bytea NOT NULL CHECK (octet_length(record) = 500),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 9))) STORED,
    cust_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 9))) STORED,
    cust_first_name text GENERATED ALWAYS AS (pic_x(substring(record FROM 10 FOR 25))) STORED,
    cust_middle_name text GENERATED ALWAYS AS (pic_x(substring(record FROM 35 FOR 25))) STORED,
    cust_last_name text GENERATED ALWAYS AS (pic_x(substring(record FROM 60 FOR 25))) STORED,
    cust_addr_line_1 text GENERATED ALWAYS AS (pic_x(substring(record FROM 85 FOR 50))) STORED,
    cust_addr_line_2 text GENERATED ALWAYS AS (pic_x(substring(record FROM 135 FOR 50))) STORED,
    cust_addr_line_3 text GENERATED ALWAYS AS (pic_x(substring(record FROM 185 FOR 50))) STORED,
    cust_addr_state_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 235 FOR 2))) STORED,
    cust_addr_country_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 237 FOR 3))) STORED,
    cust_addr_zip text GENERATED ALWAYS AS (pic_x(substring(record FROM 240 FOR 10))) STORED,
    cust_phone_num_1 text GENERATED ALWAYS AS (pic_x(substring(record FROM 250 FOR 15))) STORED,
    cust_phone_num_2 text GENERATED ALWAYS AS (pic_x(substring(record FROM 265 FOR 15))) STORED,
    cust_ssn text GENERATED ALWAYS AS (pic_x(substring(record FROM 280 FOR 9))) STORED,
    cust_govt_issued_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 289 FOR 20))) STORED,
    cust_dob_yyyy_mm_dd text GENERATED ALWAYS AS (pic_x(substring(record FROM 309 FOR 10))) STORED,
    cust_eft_account_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 319 FOR 10))) STORED,
    cust_pri_card_holder_ind text GENERATED ALWAYS AS (pic_x(substring(record FROM 329 FOR 1))) STORED,
    cust_fico_credit_score text GENERATED ALWAYS AS (pic_x(substring(record FROM 330 FOR 3))) STORED
);

-- CVTRA05Y TRAN-RECORD: TRANSACT.VSAM.KSDS
CREATE TABLE IF NOT EXISTS card_transaction (
    record bytea NOT NULL CHECK (octet_length(record) = 350),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 16))) STORED,
    tran_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 16))) STORED,
    tran_type_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 17 FOR 2))) STORED,
    tran_cat_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 19 FOR 4))) STORED,
    tran_source text GENERATED ALWAYS AS (pic_x(substring(record FROM 23 FOR 10))) STORED,
    tran_desc text GENERATED ALWAYS AS (pic_x(substring(record FROM 33 FOR 100))) STORED,
    tran_amt numeric(11, 2) GENERATED ALWAYS AS (pic_s9(substring(record FROM 133 FOR 11), 2)) STORED,
    tran_merchant_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 144 FOR 9))) STORED,
    tran_merchant_name text GENERATED ALWAYS AS (pic_x(substring(record FROM 153 FOR 50))) STORED,
    tran_merchant_city text GENERATED ALWAYS AS (pic_x(substring(record FROM 203 FOR 50))) STORED,
    tran_merchant_zip text GENERATED ALWAYS AS (pic_x(substring(record FROM 253 FOR 10))) STORED,
    tran_card_num text GENERATED ALWAYS AS (pic_x(substring(record FROM 263 FOR 16))) STORED,
    tran_orig_ts text GENERATED ALWAYS AS (pic_x(substring(record FROM 279 FOR 26))) STORED,
    tran_proc_ts text GENERATED ALWAYS AS (pic_x(substring(record FROM 305 FOR 26))) STORED
);

-- CSUSR01Y SEC-USER-DATA: USRSEC.VSAM.KSDS
CREATE TABLE IF NOT EXISTS app_user (
    record bytea NOT NULL CHECK (octet_length(record) = 80),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 8))) STORED,
    sec_usr_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 8))) STORED,
    sec_usr_fname text GENERATED ALWAYS AS (pic_x(substring(record FROM 9 FOR 20))) STORED,
    sec_usr_lname text GENERATED ALWAYS AS (pic_x(substring(record FROM 29 FOR 20))) STORED,
    sec_usr_type text GENERATED ALWAYS AS (pic_x(substring(record FROM 57 FOR 1))) STORED,
    sec_usr_filler text GENERATED ALWAYS AS (pic_x(substring(record FROM 58 FOR 23))) STORED
);

-- CVTRA01Y TRAN-CAT-BAL-RECORD: TCATBALF.VSAM.KSDS
CREATE TABLE IF NOT EXISTS tran_cat_balance (
    record bytea NOT NULL CHECK (octet_length(record) = 50),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 17))) STORED,
    trancat_acct_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 11))) STORED,
    trancat_type_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 12 FOR 2))) STORED,
    trancat_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 14 FOR 4))) STORED,
    tran_cat_bal numeric(11, 2) GENERATED ALWAYS AS (pic_s9(substring(record FROM 18 FOR 11), 2)) STORED
);

-- CVTRA02Y DIS-GROUP-RECORD: DISCGRP.VSAM.KSDS
CREATE TABLE IF NOT EXISTS disclosure_group (
    record bytea NOT NULL CHECK (octet_length(record) = 50),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 16))) STORED,
    dis_acct_group_id text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 10))) STORED,
    dis_tran_type_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 11 FOR 2))) STORED,
    dis_tran_cat_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 13 FOR 4))) STORED,
    dis_int_rate numeric(6, 2) GENERATED ALWAYS AS (pic_s9(substring(record FROM 17 FOR 6), 2)) STORED
);

-- CVTRA03Y TRAN-TYPE-RECORD: TRANTYPE.VSAM.KSDS
CREATE TABLE IF NOT EXISTS tran_type (
    record bytea NOT NULL CHECK (octet_length(record) = 60),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 2))) STORED,
    tran_type text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 2))) STORED,
    tran_type_desc text GENERATED ALWAYS AS (pic_x(substring(record FROM 3 FOR 50))) STORED
);

-- CVTRA04Y TRAN-CAT-RECORD: TRANCATG.VSAM.KSDS
CREATE TABLE IF NOT EXISTS tran_category (
    record bytea NOT NULL CHECK (octet_length(record) = 60),
    vsam_key bytea PRIMARY KEY GENERATED ALWAYS AS (ebcdic(substring(record FROM 1 FOR 6))) STORED,
    tran_type_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 1 FOR 2))) STORED,
    tran_cat_cd text GENERATED ALWAYS AS (pic_x(substring(record FROM 3 FOR 4))) STORED,
    tran_cat_type_desc text GENERATED ALWAYS AS (pic_x(substring(record FROM 7 FOR 50))) STORED
);

-- The sequential data sets and work files of the batch jobs. The latest generation of a generation data
-- group has the plain name (transact.bkup.txt), older ones have a number (transact.bkup.G0001V00.txt).
CREATE TABLE IF NOT EXISTS batch_data_set (
    file_name text PRIMARY KEY,
    written_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS batch_record (
    file_name text NOT NULL REFERENCES batch_data_set ON DELETE CASCADE,
    record_number int NOT NULL,
    record bytea NOT NULL,
    PRIMARY KEY (file_name, record_number)
);

-- Batch jobs, submitted from the report screen or run from the command line.
CREATE TABLE IF NOT EXISTS batch_job (
    job_number bigint PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    job_name text NOT NULL,
    parm text,
    submitted_at timestamptz NOT NULL DEFAULT now(),
    started_at timestamptz,
    ended_at timestamptz,
    result text,
    sysout text
);

-- One row once the initial data has been loaded.
CREATE TABLE IF NOT EXISTS initial_load (
    loaded_at timestamptz NOT NULL DEFAULT now()
);
