package com.campusnest.agreement;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.campusnest.agreement.AgreementText.ClauseText;

/** B19: the signed text and its fingerprint. */
class AgreementTextTest {

    @Test
    void sha256MatchesTheStandardTestVector() {
        // FIPS 180-2 example: SHA-256("abc").
        assertThat(AgreementText.sha256("abc")).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void canonicalTextIsStableAndCoversEveryWord() {
        List<ClauseText> clauses = List.of(new ClauseText(1, "Quiet hours", "Quiet from 22:00.\r\n"), new ClauseText(2, "Guests", "At most 2 evenings."));
        String text = AgreementText.canonical("Our flat ", List.of("Priya Nair", "Asha Kulkarni"), 3, clauses);
        assertThat(text).isEqualTo("""
                Our flat
                Between: Asha Kulkarni; Priya Nair
                Version: 3

                1. Quiet hours
                Quiet from 22:00.

                2. Guests
                At most 2 evenings.
                """);
        // Party order does not matter; any change of words or version does.
        String same = AgreementText.canonical("Our flat", List.of("Asha Kulkarni", "Priya Nair"), 3, clauses);
        assertThat(AgreementText.sha256(same)).isEqualTo(AgreementText.sha256(text));
        String otherVersion = AgreementText.canonical("Our flat", List.of("Asha Kulkarni", "Priya Nair"), 4, clauses);
        assertThat(AgreementText.sha256(otherVersion)).isNotEqualTo(AgreementText.sha256(text));
        String otherWords = AgreementText.canonical("Our flat", List.of("Asha Kulkarni", "Priya Nair"), 3,
                List.of(clauses.get(0), new ClauseText(2, "Guests", "At most 3 evenings.")));
        assertThat(AgreementText.sha256(otherWords)).isNotEqualTo(AgreementText.sha256(text));
    }

    @Test
    void typedNamesIgnoreCaseAndExtraSpacesOnly() {
        assertThat(AgreementText.sameName("  asha   KULKARNI ", "Asha Kulkarni")).isTrue();
        assertThat(AgreementText.sameName("Asha K", "Asha Kulkarni")).isFalse();
        assertThat(AgreementText.sameName(null, "Asha Kulkarni")).isFalse();
    }
}
