/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Les onze formats de code acceptés, comme dans l'application Android.
 * La clé (EAN_13, QR_CODE…) est ce qui est enregistré et exporté : elle ne
 * doit jamais changer, sinon les sauvegardes ne seraient plus compatibles.
 */
export const FORMATS = {
  EAN_13: { libelle: 'EAN-13', zxing: 'EAN13', numerique: true, carre: false, aide: '12 ou 13 chiffres (le 13e est la clé de contrôle)' },
  EAN_8: { libelle: 'EAN-8', zxing: 'EAN8', numerique: true, carre: false, aide: '7 ou 8 chiffres (le 8e est la clé de contrôle)' },
  UPC_A: { libelle: 'UPC-A', zxing: 'UPCA', numerique: true, carre: false, aide: '11 ou 12 chiffres (le 12e est la clé de contrôle)' },
  UPC_E: { libelle: 'UPC-E', zxing: 'UPCE', numerique: true, carre: false, aide: '7 ou 8 chiffres, commençant par 0 ou 1' },
  CODE_128: { libelle: 'Code 128', zxing: 'Code128', numerique: false, carre: false, aide: 'lettres, chiffres et symboles courants, sans accents' },
  CODE_39: { libelle: 'Code 39', zxing: 'Code39', numerique: false, carre: false, aide: 'lettres sans accents, chiffres et - . $ / + % espace' },
  ITF: { libelle: 'ITF', zxing: 'ITF', numerique: true, carre: false, aide: 'un nombre pair de chiffres' },
  QR_CODE: { libelle: 'QR Code', zxing: 'QRCode', numerique: false, carre: true, aide: 'texte quelconque' },
  DATA_MATRIX: { libelle: 'Data Matrix', zxing: 'DataMatrix', numerique: false, carre: true, aide: 'texte quelconque' },
  PDF_417: { libelle: 'PDF417', zxing: 'PDF417', numerique: false, carre: false, aide: 'texte quelconque' },
  AZTEC: { libelle: 'Aztec', zxing: 'Aztec', numerique: false, carre: true, aide: 'texte quelconque' },
};

/** Format d'une carte dont seule la photo du code a pu être gardée. */
export const FORMAT_PHOTO = 'PHOTO';

/** Clé Fidélo d'un format rendu par le lecteur zxing (« EAN13 » → « EAN_13 »), ou null. */
export function depuisZxing(nom) {
  return Object.keys(FORMATS).find((k) => FORMATS[k].zxing === nom) ?? null;
}

const chiffres = (t) => /^[0-9]+$/.test(t);

/** Vrai si le dernier chiffre est la clé de contrôle EAN / UPC des précédents. */
export function cleValide(n) {
  let somme = 0;
  [...n.slice(0, -1)].reverse().forEach((c, i) => { somme += Number(c) * (i % 2 === 0 ? 3 : 1); });
  return (10 - (somme % 10)) % 10 === Number(n.at(-1));
}

/**
 * Devine le format le plus probable d'un numéro tapé à la main (mêmes règles
 * que sur Android) : 13 chiffres → EAN-13 ; 12 chiffres à clé juste → UPC-A ;
 * 8 chiffres à clé juste → EAN-8 ; autres numéros et textes courts → Code 128 ;
 * texte long ou accentué → QR Code.
 */
export function deviner(saisie) {
  const texte = saisie.trim();
  if (!texte) return null;
  const n = texte.replace(/\s+/g, '');
  if (chiffres(n)) {
    if (n.length === 13) return 'EAN_13';
    if (n.length === 12 && cleValide(n)) return 'UPC_A';
    if (n.length === 8 && cleValide(n)) return 'EAN_8';
    return 'CODE_128';
  }
  return texte.length <= 48 && /^[\x20-\x7e]*$/.test(texte) ? 'CODE_128' : 'QR_CODE';
}

/** Forme rangée : un UPC-A (12 chiffres) devient l'EAN-13 aux barres identiques, précédé d'un 0. */
export function canonique(valeur, format) {
  return format === 'UPC_A' && valeur.length === 12 ? ['0' + valeur, 'EAN_13'] : [valeur, format];
}

/** Retire les espaces d'un numéro tout en chiffres (« 913 572 » → « 913572 »). */
export function normaliser(saisie) {
  const t = saisie.trim();
  const sans = t.replace(/\s+/g, '');
  return chiffres(sans) ? sans : t;
}

/**
 * Vérifie qu'une valeur peut être codée dans un format.
 * @returns {string|null} null si tout va bien, sinon un message en français
 */
export function verifier(valeur, format) {
  const f = FORMATS[format];
  if (!valeur) return 'Le numéro est vide.';
  if (!f) return 'Format inconnu.';
  if (f.numerique && !chiffres(valeur)) return `Le format ${f.libelle} n'accepte que des chiffres.`;
  const faux = `Numéro incompatible avec le format ${f.libelle} : attendu ${f.aide}.`;
  const cle = (long) => valeur.length === long && !cleValide(valeur)
    ? `La clé de contrôle (dernier chiffre) est fausse : vérifiez le numéro.` : null;
  switch (format) {
    case 'EAN_13': return [12, 13].includes(valeur.length) ? cle(13) : faux;
    case 'EAN_8': return [7, 8].includes(valeur.length) ? cle(8) : faux;
    case 'UPC_A': return [11, 12].includes(valeur.length) ? cle(12) : faux;
    case 'UPC_E': return [7, 8].includes(valeur.length) && /^[01]/.test(valeur) ? null : faux;
    case 'ITF': return valeur.length % 2 === 0 ? null : faux;
    case 'CODE_128': return /^[\x20-\x7e]+$/.test(valeur) ? null : faux;
    case 'CODE_39': return /^[0-9A-Z\-. $/+%]+$/.test(valeur) ? null : faux;
    default: return null;
  }
}

/** Numéro regroupé par 3 chiffres en partant de la droite, pour la lecture (« 0 491 528 982 433 »). */
export function numeroLisible(valeur) {
  if (!chiffres(valeur) || valeur.length < 7) return valeur;
  return valeur.replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
}
