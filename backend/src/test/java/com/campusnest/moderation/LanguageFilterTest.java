package com.campusnest.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** B13: the abusive-language filter catches common disguises without blocking ordinary words, names or places. */
class LanguageFilterTest {

    private final LanguageFilter filter = LanguageFilter.standard();

    @ParameterizedTest
    @ValueSource(strings = {
            "you are a fuck", "FUCK", "f.u.c.k off", "f u c k you", "fuuuuck", "fück this", "motherfucker",
            "this is shit!", "sh!t", "5hit", "what an @ss", "a55", "asssss", "you bitch", "b1tch",
            "chutiya", "Chutiye log", "ch00tiya", "chutya", "benchod", "BSDK", "bhenchod", "teri maa ki... madarchod", "gaandu",
            "मादरचोद", "तू चूतिया है", "zhavadya", "wtf is this", "stfu",
            "rent is fine, ass.", "(bastard)", "\"slut\""
    })
    void blocksAbuseAndCommonDisguises(String text) {
        assertThat(filter.firstBlocked(text)).as(text).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Is a double room free from June? Rent ₹9,000 is fine.",
            "My name is Rohan Shitole, I study at VJTI.",
            "Contact Mrs Randive or Mr Chodankar.",
            "Bhosale Niwas near Gandhi Market, Matunga.",
            "I am in an MCA class, passing out in 2027.",
            "Please assess the room before I visit. Assam, Scunthorpe, Dickson Road.",
            "I'll bcc my parents. MCC hostel is far.",
            "1BHK at 5000? Hello!!! Ok.",
            "Classic! Grass, mass, bass.",
            "Hot water 6-9 am only; geyser in the bathroom.",
            "Can we discuss the cleaning schedule (2x a week)?",
            "Shiitake mushrooms in the mess menu"
    })
    void allowsOrdinaryTextNamesAndPlaces(String text) {
        assertThat(filter.firstBlocked(text)).as(text).isEmpty();
    }

    @Test
    void emptyAndNullAreFine() {
        assertThat(filter.firstBlocked(null)).isEmpty();
        assertThat(filter.firstBlocked("   ")).isEmpty();
    }

    @Test
    void reportsTheListedTermAndMasksIt() {
        assertThat(filter.firstBlocked("f.u.c.k")).contains("fuck");
        assertThat(LanguageFilter.mask("fuck")).isEqualTo("f***");
        assertThat(LanguageFilter.mask("bc")).isEqualTo("b*");
    }

    @Test
    void listFormatIsChecked() {
        LanguageFilter custom = LanguageFilter.parse(List.of("# comment", "", "word darn", "part heck"));
        assertThat(custom.firstBlocked("darn it")).contains("darn");
        assertThat(custom.firstBlocked("darnation")).isEmpty();
        assertThat(custom.firstBlocked("whatthehecking")).contains("heck");
    }
}
