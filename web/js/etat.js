/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * État partagé par les écrans : position courante, magasins proches trouvés,
 * préférences. Les écrans s'abonnent pour se redessiner.
 */
import * as base from './base.js';
import { relever, distance } from './geo.js';
import { chercher } from './magasins.js';

export const etat = {
  position: null,
  /** Map carteId → magasins proches, du plus proche au plus lointain. */
  magasins: new Map(),
  /** Cartes dont les magasins proches ont déjà été annoncés par un message. */
  annonces: new Set(),
};

const ecouteurs = new Set();
export function surEtat(f) { ecouteurs.add(f); return () => ecouteurs.delete(f); }
const prevenir = () => ecouteurs.forEach((f) => f());

// --- Préférences (gardées dans le navigateur) -------------------------------

export const colonnes = () => Number(localStorage.getItem('colonnes')) || 2;
export const choisirColonnes = (n) => { localStorage.setItem('colonnes', String(n)); prevenir(); };

// --- Position et magasins ---------------------------------------------------

let derniereRecherche = null;

/** Relève la position (une fois à l'ouverture et au retour dans l'application). */
export async function actualiserPosition() {
  try {
    etat.position = await relever(false);
    prevenir();
    await chercherMagasins();
  } catch { /* pas de position : la grille reste dans l'ordre habituel */ }
}

/** Nouvelle position connue (par exemple en associant un lieu). */
export function positionConnue(p) {
  etat.position = p;
  prevenir();
  chercherMagasins();
}

/**
 * Cherche les magasins proches, au plus une fois tant qu'on ne s'est pas
 * déplacé de 300 m, que 10 minutes n'ont pas passé et que les cartes n'ont
 * pas changé.
 */
export async function chercherMagasins(forcer = false) {
  const p = etat.position;
  if (!p) return;
  const cartes = await base.cartes();
  const signature = cartes.map((c) => `${c.id}:${c.nom}`).sort().join('|');
  const d = derniereRecherche;
  if (!forcer && d && distance(d.p.latitude, d.p.longitude, p.latitude, p.longitude) < 300
    && Date.now() - d.t < 10 * 60000 && d.signature === signature) return;
  derniereRecherche = { p, t: Date.now(), signature };
  try {
    etat.magasins = await chercher(cartes, p.latitude, p.longitude);
  } catch {
    etat.magasins = new Map();
  }
  prevenir();
}

base.surChangement(() => chercherMagasins());
