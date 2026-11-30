/** Texte comparable pour une recherche : minuscules, sans accents (« Éducation » trouve « education »). */
export function normaliser(texte: string | null | undefined): string {
  return (texte ?? '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().trim();
}

/** Vrai si tous les mots de la recherche apparaissent dans l'un des textes. */
export function correspond(recherche: string, ...textes: (string | null | undefined)[]): boolean {
  const mots = normaliser(recherche).split(/\s+/).filter(Boolean);
  const cible = normaliser(textes.join(' '));
  return mots.every((mot) => cible.includes(mot));
}

/** « 1 article », « 3 articles ». */
export function pluriel(n: number, singulier: string, plurielForme = singulier + 's'): string {
  return `${n} ${n > 1 ? plurielForme : singulier}`;
}
