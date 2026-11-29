import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from '../services/auth.service';

/**
 * Pour chaque appel à l'API :
 * - withCredentials : le navigateur joint le cookie de session HttpOnly (le code ne voit jamais le jeton) ;
 * - X-Requested-With : en-tête exigé par l'API pour accepter le cookie sur une requête qui modifie
 *   des données (un formulaire d'un autre site ne peut pas l'ajouter : protection CSRF).
 * Si l'API répond 401 alors qu'on se croyait connecté, la session n'est plus valable (expirée,
 * compte supprimé...) : déconnexion et retour au login.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(environment.apiUrl)) {
    return next(req); // jamais de cookie de session vers un autre serveur
  }

  const authService = inject(AuthService);
  const router = inject(Router);
  const etaitConnecte = authService.isLoggedIn();

  req = req.clone({
    withCredentials: true,
    setHeaders: { 'X-Requested-With': 'XMLHttpRequest' }
  });

  return next(req).pipe(
    catchError((err: unknown) => {
      // Un 401 sur /auth/login = mauvais identifiants : c'est au formulaire de l'afficher
      const routeDeSession = req.url.endsWith('/auth/login') || req.url.endsWith('/auth/logout');
      if (err instanceof HttpErrorResponse && err.status === 401 && etaitConnecte && !routeDeSession) {
        authService.logout();
        router.navigate(['/login'], { queryParams: { session: 'expiree' } });
      }
      return throwError(() => err);
    })
  );
};
