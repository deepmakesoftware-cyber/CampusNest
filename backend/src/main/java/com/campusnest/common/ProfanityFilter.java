package com.campusnest.common;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.common.error.ApiException;

/** The same rules are used for the browser's preflight and enforced on every write. */
@RestController
public class ProfanityFilter {
    // Lowercase words. Add variants here only. Use patterns valid in Java and JavaScript.
    private static final String WORDS =
            "fuck(?:ing|ed|er|ers|s|off)?|motherfuck(?:er|ers|ing)|shit(?:ty|s|head)?|bullshit|"
            + "bitch(?:es)?|assholes?|bastards?|dickheads?|cunts?|sluts?|whores?|idiots?|"
            + "chutiy[ae]|madarchod|behenchod|bhenchod|gandu|harami|bhosdike";
    private static final String RULE = "(?<![\\p{L}\\p{N}])(?:" + WORDS + ")(?![\\p{L}\\p{N}])";
    private static final Pattern BLOCKED = Pattern.compile(RULE);
    private static final String WARNING = "Please keep the chat respectful. Rephrase your message and try again.";

    public record Rules(String pattern, String warning) {}

    @GetMapping("/api/v1/message-rules")
    public Rules rules() {
        return new Rules(RULE, WARNING);
    }

    public static void check(String message) {
        if (message == null) return;
        String text = Normalizer.normalize(message, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replaceAll("\\p{Cf}", "").replace('0', 'o').replace('1', 'i').replace('3', 'e')
                .replace('4', 'a').replace('5', 's').replace('@', 'a').replace('$', 's');
        if (BLOCKED.matcher(text).find() || BLOCKED.matcher(text.replaceAll("[._*\\-]", "")).find()) {
            throw ApiException.badRequest("DISRESPECTFUL_MESSAGE", WARNING);
        }
    }
}
