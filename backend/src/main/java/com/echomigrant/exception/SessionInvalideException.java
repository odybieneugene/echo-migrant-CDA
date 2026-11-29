package com.echomigrant.exception;

/**
 * Jeton de rafraîchissement absent, inconnu, expiré ou révoqué : la session est terminée.
 * Réponse 401, et les cookies de session sont effacés (GlobalExceptionHandler).
 */
public class SessionInvalideException extends RuntimeException {

    public SessionInvalideException() {
        super("Session expirée. Veuillez vous reconnecter.");
    }
}
