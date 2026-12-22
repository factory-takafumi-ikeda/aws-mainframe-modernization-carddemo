package com.aws.carddemo.cobol;

import java.nio.charset.Charset;
import java.util.Comparator;

/**
 * Alphanumeric comparison in the EBCDIC (code page 037) collating sequence, as IBM COBOL
 * compares PIC X items, VSAM orders keys, and DFSORT sorts CH fields. In EBCDIC, space sorts
 * before letters, lower case before upper case, and letters before digits.
 */
public final class Ebcdic {

    private static final int[] WEIGHT = new int[65536];

    static {
        Charset cp037 = Charset.forName("IBM037");
        for (int c = 0; c < WEIGHT.length; c++) {
            WEIGHT[c] = 0x100 + c;
        }
        for (int b = 0; b < 256; b++) {
            String s = new String(new byte[] {(byte) b}, cp037);
            WEIGHT[s.charAt(0)] = b;
        }
        WEIGHT['\u0085'] = 0x15; // Java decodes both X'15' (next line) and X'25' (line feed) as '\n'
    }

    /** Orders strings of equal length byte by byte, as VSAM keys and SORT CH fields. */
    public static final Comparator<String> ORDER = Ebcdic::compare;

    private Ebcdic() {
    }

    /** The code page 037 byte of a character; '?' (X'6F') for a character outside the code page. */
    public static int byteOf(char c) {
        return WEIGHT[c] < 0x100 ? WEIGHT[c] : 0x6F;
    }

    /** COBOL alphanumeric comparison: the shorter operand is padded with spaces. */
    public static int compare(String a, String b) {
        int n = Math.max(a.length(), b.length());
        for (int i = 0; i < n; i++) {
            char ca = i < a.length() ? a.charAt(i) : ' ';
            char cb = i < b.length() ? b.charAt(i) : ' ';
            if (ca != cb) {
                return Integer.compare(WEIGHT[ca], WEIGHT[cb]);
            }
        }
        return 0;
    }
}
