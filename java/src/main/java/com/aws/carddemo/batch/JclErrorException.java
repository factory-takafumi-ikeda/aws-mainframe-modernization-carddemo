package com.aws.carddemo.batch;

/** A data set of the job does not exist, so the job ends with a JCL error before any of its steps runs. */
public final class JclErrorException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public JclErrorException(String message) {
        super(message);
    }
}
