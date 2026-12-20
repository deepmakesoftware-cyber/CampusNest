package com.campusnest.moderation;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Checks a text with {@link LanguageFilter} and records refusals through {@link LanguageBlockLog} when available. */
public class CleanLanguageValidator implements ConstraintValidator<CleanLanguage, String> {

    private final LanguageFilter filter = LanguageFilter.standard();
    private LanguageBlockLog log;
    private String area;

    /** Spring injects this; plain Bean Validation (e.g. in unit tests) runs without it. */
    @Autowired(required = false)
    void setLog(LanguageBlockLog log) {
        this.log = log;
    }

    @Override
    public void initialize(CleanLanguage annotation) {
        this.area = annotation.area();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        Optional<String> hit = filter.firstBlocked(value);
        if (hit.isEmpty()) {
            return true;
        }
        if (log != null) {
            log.recordForCurrentUser(area, hit.get());
        }
        context.disableDefaultConstraintViolation();
        // The masked term has only letters and '*', so it is safe inside a message template.
        context.buildConstraintViolationWithTemplate("Please remove abusive language (\u201c" + LanguageFilter.mask(hit.get())
                + "\u201d). Repeated attempts are shown to CampusNest administrators.")
                .addConstraintViolation();
        return false;
    }
}
