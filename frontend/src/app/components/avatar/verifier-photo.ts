/** Mêmes limites que l'API (FileStorageService.storePhotoProfil) : prévenir tout de suite plutôt qu'après l'envoi. */
export const TYPES_PHOTO = ['image/jpeg', 'image/png', 'image/webp'];
export const TAILLE_MAX_PHOTO = 2 * 1024 * 1024;

/**
 * Message d'erreur si la photo choisie ne convient pas, sinon null.
 * Simple confort : le serveur revérifie le contenu réel du fichier.
 */
export function verifierPhoto(photo: File): string | null {
  if (!TYPES_PHOTO.includes(photo.type)) {
    return 'Format de photo non supporté. Formats acceptés : JPG, PNG, WebP';
  }
  if (photo.size > TAILLE_MAX_PHOTO) {
    return 'La photo dépasse la taille maximale autorisée (2 Mo)';
  }
  return null;
}
