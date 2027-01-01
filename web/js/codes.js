/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Génération et lecture des codes-barres avec zxing-wasm, la version
 * WebAssembly de zxing-cpp : le même moteur sur iPhone que sur ordinateur,
 * hors ligne. Safari ne sait pas lire les codes-barres par lui-même.
 */
import { FORMATS, depuisZxing, canonique } from './formats.js';

const Z = globalThis.ZXingWASM;
Z.prepareZXingModule({
  overrides: {
    // Le moteur (.wasm) est servi par l'application elle-même, jamais par un site tiers.
    locateFile: (chemin, prefixe) => (chemin.endsWith('.wasm') ? new URL(`../vendor/zxing-wasm/${chemin}`, import.meta.url).href : prefixe + chemin),
  },
});

const LECTURE = {
  formats: Object.values(FORMATS).map((f) => f.zxing),
  maxNumberOfSymbols: 1,
  tryHarder: true,
};

/**
 * Réglages de dessin d'un QR code lu (niveau de correction, taille, masque),
 * pour le redessiner à l'identique. Chaîne vide pour les autres formats.
 */
function reglages(resultat) {
  if (resultat.format !== 'QRCode') return '';
  try {
    const e = JSON.parse(resultat.extra || '{}');
    return [e.ECLevel && `ecLevel=${e.ECLevel}`, e.Version && `version=${e.Version}`, e.DataMask != null && `dataMask=${e.DataMask}`]
      .filter(Boolean).join(',');
  } catch {
    return '';
  }
}

/** Valeur d'un résultat : un UPC-E est rendu sur ses 8 chiffres, comme sur Android. */
function valeurDe(resultat) {
  if (resultat.format === 'UPCE') {
    try { return JSON.parse(resultat.extra).UPCE || resultat.text; } catch { return resultat.text; }
  }
  return resultat.text;
}

/**
 * Lit un code dans une image (Blob, fichier ou ImageData).
 * @returns {Promise<{valeur: string, format: string, reglages: string}|null>}
 */
export async function lire(source, rapide = false) {
  const resultats = await Z.readBarcodes(source, rapide ? { ...LECTURE, tryHarder: false } : LECTURE);
  const r = resultats.find((x) => x.isValid && depuisZxing(x.format));
  if (!r) return null;
  const [valeur, format] = canonique(valeurDe(r), depuisZxing(r.format));
  return { valeur, format, reglages: reglages(r) };
}

function options(format, regl) {
  if (format === 'QR_CODE') return regl || 'ecLevel=M';
  if (format === 'DATA_MATRIX') return 'forceSquare';
  return '';
}

/**
 * Dessine un code en SVG, noir sur blanc, à l'échelle de son conteneur.
 * Lève une erreur si la valeur ne peut pas être codée.
 */
export async function dessiner(valeur, format, regl = '') {
  const r = await Z.writeBarcode(valeur, { format: FORMATS[format].zxing, options: options(format, regl) });
  if (r.error) throw new Error(r.error);
  const doc = new DOMParser().parseFromString(r.svg, 'image/svg+xml').documentElement;
  const l = doc.getAttribute('width');
  const h = doc.getAttribute('height');
  doc.setAttribute('viewBox', `0 0 ${l} ${h}`);
  doc.setAttribute('width', '100%');
  doc.setAttribute('height', '100%');
  doc.setAttribute('shape-rendering', 'crispEdges');
  // Codes linéaires : les barres s'étirent en hauteur, seule la largeur compte.
  if (!FORMATS[format].carre) doc.setAttribute('preserveAspectRatio', 'none');
  doc.querySelector('desc')?.remove();
  return doc.outerHTML;
}

/**
 * Contrôle aller-retour : le code régénéré doit être relu à l'identique.
 * @returns {Promise<boolean>}
 */
export async function verifierAllerRetour(valeur, format, regl = '') {
  try {
    const r = await Z.writeBarcode(valeur, { format: FORMATS[format].zxing, options: options(format, regl) });
    if (r.error) return false;
    const relu = await lire(r.image);
    const [v, f] = canonique(valeur, format);
    return !!relu && relu.valeur === v && relu.format === f;
  } catch {
    return false;
  }
}
