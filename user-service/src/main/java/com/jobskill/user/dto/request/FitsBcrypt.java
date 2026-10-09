package com.jobskill.user.dto.request;

import com.jobskill.user.security.BcryptLimits;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Rejects a password that BCrypt cannot hash in full.
 *
 * <p>{@code @Size(max = 72)} alone is not enough: it counts characters, while the limit is in bytes,
 * so a 72-character password containing non-ASCII characters would pass validation and then fail
 * inside the encoder as an internal error.
 */
@Documented
@Constraint(validatedBy = FitsBcrypt.Validator.class)
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface FitsBcrypt {

    String message() default "must be at most " + BcryptLimits.MAX_PASSWORD_BYTES + " bytes when encoded as UTF-8";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<FitsBcrypt, CharSequence> {

        @Override
        public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
            // Absence is reported by @NotNull, as with the built-in constraints.
            return value == null || BcryptLimits.fits(value);
        }
    }
}
