package com.aws.carddemo.cobol;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NumvalTest {

    @ParameterizedTest(name = "NUMVAL-C [{0}] = {1}")
    @CsvSource(delimiter = '|', ignoreLeadingAndTrailingWhitespace = false, value = {
        "-12345678.99|-12345678.99",
        "+00000001.00|1.00",
        "   1,234.56  |1234.56",
        "$1,234.56|1234.56",
        "1234.56-|-1234.56",
        "1234.56CR|-1234.56",
        "1234.56 db|-1234.56",
        "- $ 12.5|-12.5",
        ".5|0.5",
        "7.|7",
    })
    void parsesValidArguments(String arg, String expected) {
        assertThat(Numval.testNumvalC(arg)).isZero();
        assertThat(Numval.numvalC(arg)).isEqualByComparingTo(expected);
    }

    @ParameterizedTest(name = "TEST-NUMVAL-C [{0}] = {1}")
    @CsvSource(delimiter = '|', ignoreLeadingAndTrailingWhitespace = false, value = {
        "12a4|3",
        "1 2|3",
        "'     '|6",
        "--1|2",
        "-1-|3",
        "1.2.3|4",
        "+1CR|3",
        "'1,'|2",
        "'1,,000'|2",
        "'1,.5'|2",
        "',1'|1",
        "'1, '|2",
        "'1.2,3'|4",
    })
    void reportsFirstInvalidPosition(String arg, int position) {
        assertThat(Numval.testNumvalC(arg)).isEqualTo(position);
    }
}
