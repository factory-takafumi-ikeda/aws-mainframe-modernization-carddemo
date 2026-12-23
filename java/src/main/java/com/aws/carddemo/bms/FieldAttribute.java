package com.aws.carddemo.bms;

/** The 3270 field attribute byte: ATTRB of DFHMDF, or a value moved to the xxxxA item of a symbolic map. */
public record FieldAttribute(boolean isProtected, boolean numeric, boolean autoSkip, boolean bright, boolean dark, boolean modified) {

    /** DFHBMPRF: protected, modified data tag on. */
    public static final FieldAttribute DFHBMPRF = new FieldAttribute(true, false, false, false, false, true);
    /** DFHBMPRO: protected. */
    public static final FieldAttribute DFHBMPRO = new FieldAttribute(true, false, false, false, false, false);
    /** DFHBMFSE: unprotected, modified data tag on. */
    public static final FieldAttribute DFHBMFSE = new FieldAttribute(false, false, false, false, false, true);
    /** DFHBMASB: autoskip, bright. */
    public static final FieldAttribute DFHBMASB = new FieldAttribute(true, true, true, true, false, false);
    /** DFHBMDAR: unprotected, nondisplay. */
    public static final FieldAttribute DFHBMDAR = new FieldAttribute(false, false, false, false, true, false);
    /** DFHBMBRY: unprotected, bright. */
    public static final FieldAttribute DFHBMBRY = new FieldAttribute(false, false, false, true, false, false);

    /** Attributes named in {@code ATTRB=(...)}; the BMS default without ATTRB is ASKIP,NORM. */
    static FieldAttribute parse(java.util.Collection<String> names) {
        if (names.isEmpty()) {
            return new FieldAttribute(true, true, true, false, false, false);
        }
        boolean askip = names.contains("ASKIP");
        boolean prot = askip || names.contains("PROT");
        return new FieldAttribute(prot || !names.contains("UNPROT") && !names.contains("NUM") && !names.contains("IC") && !names.contains("FSET"),
                names.contains("NUM"), askip, names.contains("BRT"), names.contains("DRK"), names.contains("FSET"));
    }
}
