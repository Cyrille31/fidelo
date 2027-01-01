/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Sauvegarde .zip, au même format que l'application Android : une sauvegarde
 * faite sur l'un se restaure sur l'autre.
 *
 *   fidelo.json          toutes les cartes et leurs lieux (texte lisible)
 *   images/recto_….jpg   les images référencées par le JSON
 */
import * as base from './base.js';
import { FORMAT_PHOTO } from './formats.js';
import { distance } from './geo.js';
import { VERSION } from './version.js';

const { zipSync, unzipSync, strToU8, strFromU8 } = globalThis.fflate;
const FORMAT = 1;
const TAILLE_MAX = 30 * 1024 * 1024;

export class ErreurSauvegarde extends Error {}

const deuxChiffres = (n) => String(n).padStart(2, '0');
function horodatage(d = new Date()) {
  return `${d.getFullYear()}-${deuxChiffres(d.getMonth() + 1)}-${deuxChiffres(d.getDate())}T${deuxChiffres(d.getHours())}:${deuxChiffres(d.getMinutes())}:${deuxChiffres(d.getSeconds())}`;
}

export const nomParDefaut = () => `fidelo-sauvegarde-${horodatage().slice(0, 10)}.zip`;

/** Fabrique la sauvegarde. @returns {Promise<{fichier: File, cartes: number, images: number}>} */
export async function exporter() {
  const donnees = await base.tout();
  const fichiers = {};
  let images = 0;
  for (const { carte } of donnees) {
    for (const chemin of [carte.recto, carte.photoCode]) {
      if (!chemin || fichiers[chemin]) continue;
      const blob = await base.image(chemin);
      if (blob) { fichiers[chemin] = [new Uint8Array(await blob.arrayBuffer()), { level: 0 }]; images++; }
    }
  }
  const racine = {
    application: 'Fidélo',
    format: FORMAT,
    version: `web-${VERSION}`,
    date: horodatage(),
    cartes: donnees.map(({ carte: c, lieux }) => ({
      nom: c.nom,
      valeur: c.valeur,
      format: c.format,
      recto: c.recto && fichiers[c.recto] ? c.recto : null,
      photoCode: c.photoCode && fichiers[c.photoCode] ? c.photoCode : null,
      commentaire: c.commentaire || null,
      favori: !!c.favori,
      dateCreation: c.dateCreation,
      ...(c.reglages ? { reglages: c.reglages } : {}),
      lieux: lieux.map((l) => ({ latitude: l.latitude, longitude: l.longitude, rayon: l.rayon, libelle: l.libelle || null })),
    })),
  };
  const zip = zipSync({ 'fidelo.json': strToU8(JSON.stringify(racine, null, 2)), ...fichiers });
  return { fichier: new File([zip], nomParDefaut(), { type: 'application/zip' }), cartes: donnees.length, images };
}

const nomSur = (n) => /^[A-Za-z0-9._-]+$/.test(n) && n !== '.' && n !== '..';

/** Lit et vérifie une sauvegarde sans rien modifier. @returns {Promise<Array<{carte, lieux, images}>>} */
export async function lire(fichier) {
  let contenu;
  try {
    contenu = unzipSync(new Uint8Array(await fichier.arrayBuffer()), {
      filter: (f) => {
        if (f.originalSize > TAILLE_MAX) throw new ErreurSauvegarde('Sauvegarde refusée : un élément est anormalement gros.');
        return f.name === 'fidelo.json' || (f.name.startsWith('images/') && nomSur(f.name.slice(7)));
      },
    });
  } catch (e) {
    if (e instanceof ErreurSauvegarde) throw e;
    throw new ErreurSauvegarde("Ce fichier n'est pas une sauvegarde Fidélo (zip illisible).");
  }
  if (!contenu['fidelo.json']) throw new ErreurSauvegarde("Ce fichier n'est pas une sauvegarde Fidélo (fidelo.json absent).");
  let racine;
  try { racine = JSON.parse(strFromU8(contenu['fidelo.json'])); } catch { throw new ErreurSauvegarde('Sauvegarde abîmée : fidelo.json illisible.'); }
  if ((racine.format || 0) > FORMAT) throw new ErreurSauvegarde("Cette sauvegarde vient d'une version plus récente de Fidélo : mettez l'application à jour.");

  const type = (chemin) => (chemin.toLowerCase().endsWith('.png') ? 'image/png' : 'image/jpeg');
  let n = 0;
  // Chaque image reçoit un nouveau nom, pour ne jamais écraser une image existante.
  const reprendre = (chemin, prefixe, images) => {
    const octets = chemin && contenu[`images/${chemin.split('/').pop()}`];
    if (!octets) return null;
    const nouveau = `images/${prefixe}_${Date.now()}_${n++}.${type(chemin) === 'image/png' ? 'png' : 'jpg'}`;
    images[nouveau] = new Blob([octets], { type: type(chemin) });
    return nouveau;
  };
  const texte = (v) => (typeof v === 'string' && v ? v : null);
  return (racine.cartes || []).map((o) => {
    const images = {};
    return {
      images,
      carte: {
        nom: String(o.nom ?? ''),
        valeur: String(o.valeur ?? ''),
        format: texte(o.format) || FORMAT_PHOTO,
        recto: reprendre(texte(o.recto), 'recto', images),
        photoCode: reprendre(texte(o.photoCode), 'code', images),
        commentaire: texte(o.commentaire),
        favori: !!o.favori,
        dateCreation: Number(o.dateCreation) || Date.now(),
        ...(texte(o.reglages) ? { reglages: o.reglages } : {}),
      },
      lieux: (o.lieux || []).filter((l) => Number.isFinite(l.latitude) && Number.isFinite(l.longitude))
        .map((l) => ({ latitude: l.latitude, longitude: l.longitude, rayon: Number(l.rayon) || 150, libelle: texte(l.libelle) })),
    };
  });
}

const memeCarte = (a, b) => (a.format === FORMAT_PHOTO || b.format === FORMAT_PHOTO
  ? a.format === b.format && a.nom.trim().toLowerCase() === b.nom.trim().toLowerCase()
  : a.valeur === b.valeur && a.format === b.format);

/**
 * Applique une sauvegarde lue. Remplacer : tout est effacé puis remplacé.
 * Fusionner : une carte déjà présente (même numéro et format) est gardée ;
 * seuls ses lieux manquants sont ajoutés.
 * @returns {Promise<{ajoutees: number, dejaPresentes: number}>}
 */
export async function appliquer(liste, remplacer) {
  if (remplacer) {
    await base.remplacerTout(liste);
    return { ajoutees: liste.length, dejaPresentes: 0 };
  }
  const existantes = await base.tout();
  let ajoutees = 0;
  let dejaPresentes = 0;
  for (const e of liste) {
    const doublon = existantes.find((x) => memeCarte(x.carte, e.carte));
    if (doublon) {
      dejaPresentes++;
      for (const l of e.lieux) {
        if (!doublon.lieux.some((d) => distance(d.latitude, d.longitude, l.latitude, l.longitude) < 20)) {
          await base.ajouterLieu({ ...l, carteId: doublon.carte.id });
        }
      }
    } else {
      await base.ajouterImportee(e);
      existantes.push({ carte: e.carte, lieux: e.lieux });
      ajoutees++;
    }
  }
  return { ajoutees, dejaPresentes };
}
