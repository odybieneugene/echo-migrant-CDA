import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/** Pages d'administration réservées à l'admin (utilisateurs, newsletter, commentaires). L'API vérifie aussi. */
export const adminGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  if (authService.hasRole('admin')) {
    return true;
  }
  return inject(Router).createUrlTree(['/dashboard']);
};
