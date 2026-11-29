package com.echomigrant.security;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

/**
 * Règle des mots de passe choisis par un utilisateur (inscription, changement) :
 * <ul>
 *   <li>au moins {@value #MIN} caractères : recommandation de la CNIL pour un mot de passe seul,
 *       sans autre facteur d'authentification ;</li>
 *   <li>au plus {@value #MAX_OCTETS} octets : BCrypt ignore tout ce qui dépasse, et Spring Security
 *       refuse alors de le hacher (l'erreur deviendrait un 500).</li>
 * </ul>
 * Un champ null ou vide est laissé à {@code @NotBlank}.
 */
@Documented
@Constraint(validatedBy = MotDePasseRobuste.Validateur.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface MotDePasseRobuste {

    int MIN = 12;
    int MAX_OCTETS = 72;

    String message() default "Le mot de passe doit contenir au moins 12 caractères";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validateur implements ConstraintValidator<MotDePasseRobuste, String> {
        @Override
        public boolean isValid(String valeur, ConstraintValidatorContext contexte) {
            if (valeur == null || valeur.isEmpty()) {
                return true;
            }
            if (valeur.codePointCount(0, valeur.length()) < MIN) {
                return false;
            }
            if (valeur.getBytes(StandardCharsets.UTF_8).length > MAX_OCTETS) {
                contexte.disableDefaultConstraintViolation();
                contexte.buildConstraintViolationWithTemplate("Le mot de passe est trop long (72 octets maximum)")
                    .addConstraintViolation();
                return false;
            }
            return true;
        }
    }
}
