package com.aws.carddemo.cobol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ZonedTest {

    @ParameterizedTest(name = "{0} as {1} = {2}")
    @CsvSource({
        "00000001940{, S9(10)V99, 194.00",
        "0000005047G, S9(09)V99, 504.77",
        "0000000081}, S9(09)V99, -8.10",
        "0000000081J, S9(09)V99, -8.11",
        "9999999999R, S9(09)V99, -999999999.99",
        "0000000000{, S9(09)V99, 0.00",
        "00000000001, 9(11), 1",
        "0000000081p, S9(09)V99, -8.10",
    })
    void decodesOverpunch(String text, String picture, String expected) {
        assertThat(Zoned.decode(text, Pic.of(picture))).isEqualByComparingTo(expected);
    }

    @ParameterizedTest(name = "{0} as {1} = {2}")
    @CsvSource({
        "194.00, S9(10)V99, 00000001940{",
        "-8.11, S9(09)V99, 0000000081J",
        "-999999999.99, S9(09)V99, 9999999999R",
        "999999999.99, S9(09)V99, 9999999999I",
        "0, S9(09)V99, 0000000000{",
        "-0.00, S9(09)V99, 0000000000{",
        "42, 9(04), 0042",
        "-1000000000.00, S9(09)V99, 0000000000{",
    })
    void encodes(String value, String picture, String expected) {
        assertThat(Zoned.encode(new BigDecimal(value), Pic.of(picture))).isEqualTo(expected);
    }

    @Test
    void nonNumericIsADataException() {
        assertThatThrownBy(() -> Zoned.decode("00000 00000", Pic.of("S9(09)V99")))
                .isInstanceOfSatisfying(AbendException.class, e -> assertThat(e.abendCode()).isEqualTo("S0C7"));
        assertThat(Zoned.isNumeric("0000000000{", Pic.of("S9(09)V99"))).isTrue();
        assertThat(Zoned.isNumeric("000000000A", Pic.of("9(10)"))).isFalse();
    }

    @Test
    void ebcdicOrdersLettersBeforeDigitsAndSpaceFirst() {
        assertThat(Ebcdic.compare("A", "1")).isNegative();
        assertThat(Ebcdic.compare("a", "A")).isNegative();
        assertThat(Ebcdic.compare(" ", "-")).isNegative();
        assertThat(Ebcdic.compare("-", "0")).isNegative();
        assertThat(Ebcdic.compare("2025-01-01", "2025-01-01 ")).isZero();
        assertThat(Ebcdic.compare("2024-12-31", "2025-01-01")).isNegative();
    }
}
