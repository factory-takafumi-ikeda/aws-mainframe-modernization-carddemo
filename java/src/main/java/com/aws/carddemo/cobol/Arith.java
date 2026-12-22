package com.aws.carddemo.cobol;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Intermediate results of arithmetic expressions (COMPUTE), following IBM Enterprise COBOL.
 *
 * <p>Addition, subtraction and multiplication are exact in {@link BigDecimal}, as they are in
 * the compiler as long as the intermediate fits in 31 digits (all expressions in CardDemo do).
 * Division is the only operation that loses precision: the compiler keeps a fixed number of
 * decimal places in the quotient and truncates the rest. The caller passes that number of
 * places, which each use site documents.
 */
public final class Arith {

    private Arith() {
    }

    /**
     * Quotient truncated (not rounded) to {@code scale} decimal places. Division by zero without
     * ON SIZE ERROR ends the program on z/OS (decimal-divide exception).
     */
    public static BigDecimal divide(BigDecimal dividend, BigDecimal divisor, int scale) {
        if (divisor.signum() == 0) {
            throw new AbendException("S0CB", "DECIMAL DIVIDE EXCEPTION");
        }
        return dividend.divide(divisor, scale, RoundingMode.DOWN);
    }
}
