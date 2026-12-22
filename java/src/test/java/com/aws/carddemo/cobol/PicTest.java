package com.aws.carddemo.cobol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PicTest {

    @Test
    void parsesPictures() {
        assertThat(Pic.of("S9(10)V99")).isEqualTo(new Pic(10, 2, true));
        assertThat(Pic.of("9(04)")).isEqualTo(new Pic(4, 0, false));
        assertThat(Pic.of("S9(04)V99")).isEqualTo(new Pic(4, 2, true));
        assertThat(Pic.of("999V9(2)")).isEqualTo(new Pic(3, 2, false));
        assertThatThrownBy(() -> Pic.of("X(10)")).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "{0} into {1} = {2}")
    @CsvSource({
        // decimal places are truncated toward zero, never rounded
        "1.259, S9(09)V99, 1.25",
        "-1.259, S9(09)V99, -1.25",
        "0.009, S9(09)V99, 0.00",
        "-0.009, S9(09)V99, 0.00",
        // high-order digits are dropped (TRUNC(STD), no ON SIZE ERROR)
        "1000000000.00, S9(09)V99, 0.00",
        "1234567890.12, S9(09)V99, 234567890.12",
        "-1234567890.12, S9(09)V99, -234567890.12",
        "10000000000.01, S9(10)V99, 0.01",
        "9999999999.99, S9(10)V99, 9999999999.99",
        "-9999999999.99, S9(10)V99, -9999999999.99",
        "1999999999.99, S9(09)V99, 999999999.99",
        // unsigned items keep the absolute value
        "-5, 9(04), 5",
        "12345, 9(04), 2345",
    })
    void storeTruncates(String value, String picture, String expected) {
        assertThat(Pic.of(picture).store(new BigDecimal(value))).isEqualByComparingTo(expected);
        assertThat(Pic.of(picture).store(new BigDecimal(value)).scale()).isEqualTo(Pic.of(picture).scale());
    }

    @ParameterizedTest(name = "ROUNDED {0} into {1} = {2}")
    @CsvSource({
        "1.255, S9(09)V99, 1.26",
        "-1.255, S9(09)V99, -1.26",
        "1.254, S9(09)V99, 1.25",
        "999999999.995, S9(09)V99, 0.00",
    })
    void storeRounded(String value, String picture, String expected) {
        assertThat(Pic.of(picture).storeRounded(new BigDecimal(value))).isEqualByComparingTo(expected);
    }

    @Test
    void sizeError() {
        Pic p = Pic.of("S9(09)V99");
        assertThat(p.sizeError(new BigDecimal("999999999.999"))).isFalse();
        assertThat(p.sizeError(new BigDecimal("1000000000.00"))).isTrue();
        assertThat(p.sizeError(new BigDecimal("-1000000000.00"))).isTrue();
        assertThat(p.sizeErrorRounded(new BigDecimal("999999999.995"))).isTrue();
        assertThat(p.max()).isEqualByComparingTo("999999999.99");
    }

    @Test
    void cobolDecimalArithmeticUsesTheReceivingPic() {
        CobolDecimal bal = CobolDecimal.of("S9(10)V99", "9999999999.99");
        assertThat(bal.add(new BigDecimal("0.01")).value()).isEqualByComparingTo("0.00");
        assertThat(bal.subtract(new BigDecimal("-0.02")).value()).isEqualByComparingTo("0.01");
        assertThat(CobolDecimal.of("S9(09)V99", "0.01").subtract(new BigDecimal("0.01")).signum()).isZero();
    }

    @Test
    void divisionTruncatesAndAbendsOnZero() {
        assertThat(Arith.divide(new BigDecimal("1500.1500"), new BigDecimal("1200"), 4)).isEqualByComparingTo("1.2501");
        assertThat(Arith.divide(new BigDecimal("-1500.1500"), new BigDecimal("1200"), 4)).isEqualByComparingTo("-1.2501");
        assertThatThrownBy(() -> Arith.divide(BigDecimal.ONE, BigDecimal.ZERO, 2))
                .isInstanceOfSatisfying(AbendException.class, e -> assertThat(e.abendCode()).isEqualTo("S0CB"));
    }
}
