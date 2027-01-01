/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Ordre de la grille, comme sur Android :
 * 1. « À proximité » : les cartes dont un lieu associé contient la position,
 *    puis celles dont un magasin de l'enseigne est à moins d'un kilomètre ;
 * 2. « Favoris » ; 3. « Ordre alphabétique ». Une carte d'un magasin proche
 *    figure aussi dans son groupe, encadrée, avec sa distance.
 */
import { distance } from './geo.js';

const alphabetique = new Intl.Collator('fr', { sensitivity: 'accent' });

/**
 * @param magasins Map carteId → distance du magasin le plus proche, en mètres
 * @returns [{ titre, cartes, distances: Map, magasins: Set, encadrees: Set }]
 */
export function trier(cartes, lieux, position, magasins = new Map()) {
  const distances = new Map();
  if (position) {
    for (const l of lieux) {
      const d = distance(position.latitude, position.longitude, l.latitude, l.longitude);
      if (d <= l.rayon) distances.set(l.carteId, Math.min(d, distances.get(l.carteId) ?? d));
    }
  }
  const parMagasin = new Map(position ? [...magasins].filter(([id]) => !distances.has(id)) : []);
  const toutes = new Map([...[...distances].map(([k, v]) => [k, Math.round(v)]), ...parMagasin]);
  const proches = cartes.filter((c) => toutes.has(c.id))
    .sort((a, b) => (parMagasin.has(a.id) - parMagasin.has(b.id)) || (toutes.get(a.id) - toutes.get(b.id)));
  const reste = cartes.filter((c) => !distances.has(c.id)).sort((a, b) => alphabetique.compare(a.nom, b.nom));
  const encadrees = new Set(parMagasin.keys());
  return [
    { titre: 'À proximité', cartes: proches, distances: toutes, magasins: encadrees, encadrees: new Set() },
    { titre: 'Favoris', cartes: reste.filter((c) => c.favori), distances: parMagasin, magasins: encadrees, encadrees },
    { titre: 'Ordre alphabétique', cartes: reste.filter((c) => !c.favori), distances: parMagasin, magasins: encadrees, encadrees },
  ].filter((s) => s.cartes.length);
}
