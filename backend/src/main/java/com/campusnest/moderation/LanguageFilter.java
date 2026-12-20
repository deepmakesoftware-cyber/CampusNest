package com.campusnest.moderation;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Finds abusive words in free text (B13). Pure and thread-safe: no Spring, no database.
 *
 * How a text is checked:
 * 1. Unicode-normalise (NFKC), lower-case, drop accents on Latin letters ("fück" → "fuck").
 * 2. Split into words on spaces and punctuation that separates words.
 * 3. In each word, undo look-alike characters (0→o, 1→i, 3→e, 4→a, 5→s, 7→t, 8→b, @→a, $→s, !→i) and drop the
 *    dots, dashes and stars people put inside words ("f.u.c.k", "sh!t", "@ss").
 * 4. Try each word as written, with stretched letters shortened to two ("assss" → "ass") and to one
 *    ("fuuuck" → "fuck").
 * 5. A "word" entry must equal the whole word; a "part" entry may appear anywhere inside it.
 * 6. Three or more single letters in a row are joined and checked too ("f u c k").
 *
 * The list is in src/main/resources/moderation/blocked-terms.txt so it can be reviewed without touching code.
 */
public final class LanguageFilter {

    private static final String RESOURCE = "/moderation/blocked-terms.txt";

    /** Characters that separate words. '@', '$' and '!' are not here because they are used as look-alike letters. */
    private static final Pattern SEPARATORS = Pattern.compile("[\\s,;:?()\\[\\]{}\"'“”‘’/\\\\<>=+&#%^~`|]+");
    private static final Pattern LATIN_ACCENTS = Pattern.compile("(?<=\\p{IsLatin})\\p{M}+");
    private static final Pattern RUN_OF_3 = Pattern.compile("(.)\\1{2,}");
    private static final Pattern RUN_OF_2 = Pattern.compile("(.)\\1+");
    private static final Pattern EDGE_BANGS = Pattern.compile("^[!|.*_-]+|[!|.*_-]+$");

    private static final LanguageFilter DEFAULT = load();

    private final Set<String> words;
    private final List<String> parts;

    LanguageFilter(Set<String> words, List<String> parts) {
        this.words = Set.copyOf(words);
        this.parts = List.copyOf(parts);
    }

    /** The filter built from the bundled list. */
    public static LanguageFilter standard() {
        return DEFAULT;
    }

    /** The first blocked term found, as written in the list, or empty when the text is acceptable. */
    public Optional<String> firstBlocked(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        List<String> tokens = tokens(text);
        StringBuilder singles = new StringBuilder();
        int singleCount = 0;
        for (String token : tokens) {
            Optional<String> hit = check(token);
            if (hit.isPresent()) {
                return hit;
            }
            if (token.codePointCount(0, token.length()) == 1) {
                singles.append(token);
                singleCount++;
            } else {
                Optional<String> joined = checkSingles(singles, singleCount);
                if (joined.isPresent()) {
                    return joined;
                }
                singles.setLength(0);
                singleCount = 0;
            }
        }
        return checkSingles(singles, singleCount);
    }

    /** "f***" style, so the term can be named back to the writer without repeating it in full. */
    public static String mask(String term) {
        int first = term.offsetByCodePoints(0, 1);
        int count = term.codePointCount(first, term.length());
        return term.substring(0, first) + "*".repeat(Math.max(count, 1));
    }

    // ---------------- matching ----------------

    private Optional<String> checkSingles(StringBuilder singles, int count) {
        return count >= 3 ? check(singles.toString()) : Optional.empty();
    }

    private Optional<String> check(String token) {
        if (token.isEmpty()) {
            return Optional.empty();
        }
        for (String candidate : variants(token)) {
            if (words.contains(candidate)) {
                return Optional.of(candidate);
            }
            for (String part : parts) {
                if (candidate.contains(part)) {
                    return Optional.of(part);
                }
            }
        }
        return Optional.empty();
    }

    private static Set<String> variants(String token) {
        Set<String> out = new LinkedHashSet<>();
        out.add(token);
        // Only shorten letters that were clearly stretched (3+), so "bcc" or "MCC" never turn into "bc" / "mc".
        if (RUN_OF_3.matcher(token).find()) {
            out.add(RUN_OF_3.matcher(token).replaceAll("$1$1"));
            out.add(RUN_OF_2.matcher(token).replaceAll("$1"));
        }
        return out;
    }

    // ---------------- normalising ----------------

    static List<String> tokens(String text) {
        String s = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        s = Normalizer.normalize(s, Normalizer.Form.NFD);
        s = LATIN_ACCENTS.matcher(s).replaceAll("");
        s = Normalizer.normalize(s, Normalizer.Form.NFC);
        List<String> out = new ArrayList<>();
        for (String raw : SEPARATORS.split(s)) {
            String word = cleanWord(raw);
            if (!word.isEmpty()) {
                out.add(word);
            }
        }
        return out;
    }

    /**
     * Undo look-alikes and drop in-word punctuation; a token with no letters at all (a price, a date) is dropped.
     * '!' and '|' at the start or end are punctuation ("shit!"), inside a word they stand for i ("sh!t").
     */
    private static String cleanWord(String raw) {
        raw = EDGE_BANGS.matcher(raw).replaceAll("");
        if (raw.codePoints().noneMatch(Character::isLetter)) {
            return "";
        }
        StringBuilder b = new StringBuilder(raw.length());
        raw.codePoints().forEach(cp -> {
            int mapped = switch (cp) {
                case '0' -> 'o';
                case '1', '!', '|' -> 'i';
                case '3' -> 'e';
                case '4', '@' -> 'a';
                case '5', '$' -> 's';
                case '7' -> 't';
                case '8' -> 'b';
                default -> cp;
            };
            int type = Character.getType(mapped);
            if (Character.isLetter(mapped) || type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK) {
                b.appendCodePoint(mapped);
            }
        });
        return b.toString();
    }

    // ---------------- loading ----------------

    private static LanguageFilter load() {
        try (InputStream in = LanguageFilter.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + RESOURCE);
            }
            return parse(new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Builds a filter from list lines ("word x" / "part y" / "# comment"). Terms are normalised like the text is. */
    static LanguageFilter parse(List<String> lines) {
        Set<String> words = new HashSet<>();
        List<String> parts = new ArrayList<>();
        for (String line : lines) {
            String l = line.strip();
            if (l.isEmpty() || l.startsWith("#")) {
                continue;
            }
            String[] kv = l.split("\\s+", 2);
            if (kv.length != 2) {
                throw new IllegalStateException("Bad line in blocked-terms list: " + line);
            }
            List<String> normalised = tokens(kv[1]);
            if (normalised.size() != 1) {
                throw new IllegalStateException("A blocked term must be one word: " + line);
            }
            switch (kv[0]) {
                case "word" -> words.add(normalised.get(0));
                case "part" -> parts.add(normalised.get(0));
                default -> throw new IllegalStateException("Expected 'word' or 'part': " + line);
            }
        }
        return new LanguageFilter(words, parts);
    }
}
