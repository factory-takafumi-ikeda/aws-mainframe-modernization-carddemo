package com.aws.carddemo.online;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The sign-on users that app/jcl/DUSRSECJ.jcl loads into USRSEC: the instream data of its SYSUT1. */
public final class InitialUsers {

    private InitialUsers() {
    }

    public static List<String> records() {
        try (InputStream in = InitialUsers.class.getResourceAsStream("/jcl/DUSRSECJ.jcl")) {
            List<String> lines = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).lines().toList();
            int start = 0;
            while (!lines.get(start).startsWith("//SYSUT1 ")) {
                start++;
            }
            return lines.stream().skip(start + 1L).takeWhile(l -> !l.startsWith("/*"))
                    .map(l -> l + " ".repeat(80 - l.length())).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
