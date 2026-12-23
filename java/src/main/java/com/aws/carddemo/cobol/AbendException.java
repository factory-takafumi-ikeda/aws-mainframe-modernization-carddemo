package com.aws.carddemo.cobol;

/**
 * The program ended abnormally, as CEE3ABD or a program check would end the COBOL program.
 * Updates already made to indexed files stay, like VSAM updates written before an abend.
 */
public class AbendException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String abendCode;

    public AbendException(String abendCode, String message) {
        super(message);
        this.abendCode = abendCode;
    }

    public String abendCode() {
        return abendCode;
    }
}
