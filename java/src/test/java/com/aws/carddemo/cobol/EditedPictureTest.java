package com.aws.carddemo.cobol;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EditedPictureTest {

    @ParameterizedTest(name = "{0} <- {1} = [{2}]")
    @CsvSource(delimiter = '|', ignoreLeadingAndTrailingWhitespace = false, value = {
        "-ZZZ,ZZZ,ZZZ.ZZ|1234.5|       1,234.50",
        "-ZZZ,ZZZ,ZZZ.ZZ|-1234.5|-      1,234.50",
        "-ZZZ,ZZZ,ZZZ.ZZ|0|'               '",
        "-ZZZ,ZZZ,ZZZ.ZZ|0.05|            .05",
        "-ZZZ,ZZZ,ZZZ.ZZ|-999999999.99|-999,999,999.99",
        "-ZZZ,ZZZ,ZZZ.ZZ|1234567890.12| 234,567,890.12",
        "+ZZZ,ZZZ,ZZZ.ZZ|1234.5|+      1,234.50",
        "+ZZZ,ZZZ,ZZZ.ZZ|0|'               '",
        "+ZZZ,ZZZ,ZZZ.99|0|+           .00",
        "+ZZZ,ZZZ,ZZZ.99|9999999999.99|+999,999,999.99",
        "+ZZZ,ZZZ,ZZZ.99|-12.3|-         12.30",
        "+99999999.99|12.34|+00000012.34",
        "+99999999.99|-0.01|-00000000.01",
        "+9999999999.99|1234567890.12|+1234567890.12",
        "++++++++9.99|-12.5|      -12.50",
        "++++++++9.99|0|       +0.00",
        "$$$,$$9.99|1234.5| $1,234.50",
        "$$$,$$9.99|5|     $5.00",
        "ZZ9|0|  0",
        "Z(9)9.99-|-5|         5.00-",
        "**,**9.99|12|****12.00",
        "9(4)|12345|2345",
    })
    void formats(String picture, String value, String expected) {
        String actual = EditedPicture.of(picture).format(new BigDecimal(value.trim()));
        assertThat(actual).isEqualTo(expected);
        assertThat(actual).hasSize(EditedPicture.of(picture).length());
    }
}
