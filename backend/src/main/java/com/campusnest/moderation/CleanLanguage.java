package com.campusnest.moderation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * The text must not contain abusive language (B13, see {@link LanguageFilter}). Null and blank pass, so it combines
 * with @NotBlank / @Size as usual. A refusal is recorded for administrators under {@link #area()}.
 */
@Documented
@Constraint(validatedBy = CleanLanguageValidator.class)
@Target({ FIELD, PARAMETER, RECORD_COMPONENT, TYPE_USE })
@Retention(RUNTIME)
public @interface CleanLanguage {

    /** Where the text was typed, shown to administrators: "message", "review", "listing"… */
    String area();

    String message() default "Please remove abusive language.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
