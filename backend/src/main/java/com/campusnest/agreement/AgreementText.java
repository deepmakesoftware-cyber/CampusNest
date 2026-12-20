package com.campusnest.agreement;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * B19: the exact text that is signed, and its fingerprint. Pure, no Spring.
 *
 * The canonical text is plain UTF-8 with "\n" line ends: title, the parties (sorted), the version, then every clause
 * as "N. Heading" and its text, separated by blank lines. The fingerprint is the SHA-256 of that text in lowercase
 * hex. The page shows the same text and recomputes the hash in the browser, so anyone can check that what they read
 * is what was signed.
 */
public final class AgreementText {

    public record ClauseText(int position, String title, String text) {
    }

    private AgreementText() {
    }

    public static String canonical(String title, List<String> partyNames, int revision, List<ClauseText> clauses) {
        StringBuilder b = new StringBuilder();
        b.append(clean(title)).append('\n');
        b.append("Between: ").append(String.join("; ", partyNames.stream().map(AgreementText::clean).sorted().toList())).append('\n');
        b.append("Version: ").append(revision).append('\n');
        for (ClauseText c : clauses) {
            b.append('\n').append(c.position()).append(". ").append(clean(c.title())).append('\n').append(clean(c.text())).append('\n');
        }
        return b.toString();
    }

    /** Line ends normalised to "\n" and trailing spaces removed, so the same words always give the same hash. */
    private static String clean(String s) {
        return s.replace("\r\n", "\n").replace('\r', '\n').strip();
    }

    public static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }

    /** Typed names match if they are the same apart from case, accents' composed form and extra spaces. */
    public static boolean sameName(String typed, String expected) {
        return normaliseName(typed).equals(normaliseName(expected));
    }

    private static String normaliseName(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFKC).strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
