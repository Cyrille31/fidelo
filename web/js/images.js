/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/** Images : réduction, logo posé sur une carte blanche, recadrage. */

/** Proportions d'une carte bancaire (85,6 × 54 mm). */
export const RATIO_CARTE = 85.6 / 54;
const LARGEUR_MAX = 1200;

/** Ouvre une image (fichier, Blob) en la remettant à l'endroit. */
export async function ouvrir(blob) {
  return createImageBitmap(blob, { imageOrientation: 'from-image' });
}

function toile(l, h) {
  const c = document.createElement('canvas');
  c.width = Math.max(1, Math.round(l));
  c.height = Math.max(1, Math.round(h));
  return c;
}

const versBlob = (c, type = 'image/jpeg') => new Promise((ok) => c.toBlob(ok, type, 0.9));

/** Réduit une image à 1 200 pixels de large au plus, en JPEG. */
export async function reduire(blob, largeurMax = LARGEUR_MAX) {
  const img = await ouvrir(blob);
  const k = Math.min(1, largeurMax / img.width);
  const c = toile(img.width * k, img.height * k);
  c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
  return versBlob(c);
}

/** Pose un logo au centre d'une carte blanche aux proportions d'une carte bancaire. */
export async function logoSurCarte(blob) {
  const img = await ouvrir(blob);
  const c = toile(1200, 1200 / RATIO_CARTE);
  const g = c.getContext('2d');
  g.fillStyle = '#fff';
  g.fillRect(0, 0, c.width, c.height);
  const k = Math.min((c.width * 0.8) / img.width, (c.height * 0.7) / img.height);
  const l = img.width * k;
  const h = img.height * k;
  g.imageSmoothingQuality = 'high';
  g.drawImage(img, (c.width - l) / 2, (c.height - h) / 2, l, h);
  return versBlob(c);
}

/**
 * Applique rotation (quarts de tour) puis recadrage.
 * @param cadre { x, y, l, h } en fractions (0 à 1) de l'image déjà tournée
 */
export async function transformer(blob, quarts, cadre) {
  const img = await ouvrir(blob);
  const q = ((quarts % 4) + 4) % 4;
  const tl = q % 2 ? img.height : img.width;
  const th = q % 2 ? img.width : img.height;
  const tournee = toile(tl, th);
  const g = tournee.getContext('2d');
  g.translate(tl / 2, th / 2);
  g.rotate((q * Math.PI) / 2);
  g.drawImage(img, -img.width / 2, -img.height / 2);
  const sx = cadre.x * tl;
  const sy = cadre.y * th;
  const sl = cadre.l * tl;
  const sh = cadre.h * th;
  const k = Math.min(1, LARGEUR_MAX / sl);
  const sortie = toile(sl * k, sh * k);
  sortie.getContext('2d').drawImage(tournee, sx, sy, sl, sh, 0, 0, sortie.width, sortie.height);
  return versBlob(sortie);
}
