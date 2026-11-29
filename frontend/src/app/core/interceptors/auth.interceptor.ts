import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, of, switchMap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from '../services/auth.service';

/** Routes qui gèrent elles-mêmes la session : jamais de rafraîchissement automatique autour d'elles. */
const ROUTES_DE_SESSION = ['/auth/login', '/auth/register', '/auth/refresh', '/auth/logout'];

/**
 * Pour chaque appel à l'API :
 * - withCredentials : le navigateur joint les cookies de session HttpOnly (le code ne voit jamais les jetons) ;
 * - X-Requested-With : en-tête exigé par l'API pour accepter un cookie sur une requête qui modifie
 *   des données (un formulaire d'un autre site ne peut pas l'ajouter : protection CSRF).
 *
 * Le jeton d'accès ne dure que 15 minutes :
 * - s'il expire dans moins de 30 s, la session est rafraîchie AVANT d'envoyer la requête (sinon une
 *   route publique, comme la lecture d'un brouillon, répondrait comme à un visiteur anonyme) ;
 * - si l'API répond quand même 401, on rafraîchit une fois et on rejoue la requête ;
 * - si le rafraîchissement échoue, la session est terminée : déconnexion et retour au login.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(environment.apiUrl)) {
    return next(req); // jamais de cookie de session vers un autre serveur
  }

  const authService = inject(AuthService);
  const router = inject(Router);
  const preparer = (r: HttpRequest<unknown>) => r.clone({
    withCredentials: true,
    setHeaders: { 'X-Requested-With': 'XMLHttpRequest' }
  });

  if (ROUTES_DE_SESSION.some((route) => req.url.endsWith(route))) {
    return next(preparer(req));
  }

  const terminerSession = () => {
    authService.logout();
    router.navigate(['/login'], { queryParams: { session: 'expiree' } });
  };

  const envoyer = () => next(preparer(req)).pipe(
    catchError((err: unknown) => {
      if (!(err instanceof HttpErrorResponse) || err.status !== 401 || !authService.isLoggedIn()) {
        return throwError(() => err);
      }
      return authService.rafraichir().pipe(
        catchError(() => {
          terminerSession();
          return throwError(() => err);
        }),
        // Requête rejouée une seule fois : un nouveau 401 n'entraîne pas d'autre rafraîchissement
        switchMap(() => next(preparer(req)).pipe(
          catchError((erreur: unknown) => {
            if (erreur instanceof HttpErrorResponse && erreur.status === 401) {
              terminerSession();
            }
            return throwError(() => erreur);
          })
        ))
      );
    })
  );

  if (authService.isLoggedIn() && authService.accesBientotExpire()) {
    return authService.rafraichir().pipe(
      catchError(() => {
        terminerSession(); // session finie : la requête part quand même, en visiteur anonyme
        return of(null);
      }),
      switchMap(() => envoyer())
    );
  }
  return envoyer();
};
