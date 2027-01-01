/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Magasins proches des enseignes dont on a une carte, d'après OpenStreetMap
 * (service public Overpass). Sont envoyés : la position arrondie à 100 m
 * environ et les noms des enseignes. Rien d'autre.
 */
import { distance } from './geo.js';

export const RAYON = 1000;

/** Minuscules, sans accents ni ponctuation : « Leroy-Merlin » → « leroymerlin ». */
export function simplifier(t) {
  return t.normalize('NFD').toLowerCase().replace(/[^a-z0-9]/g, '');
}

/** Expression tolérante : accents indifférents, séparateurs facultatifs entre les lettres. */
function motifSouple(cle) {
  const acc = { a: '(a|à|â|ä)', e: '(e|é|è|ê|ë|É)', i: '(i|î|ï)', o: '(o|ô|ö)', u: '(u|ù|û|ü)', c: '(c|ç)' };
  return [...cle].map((c) => acc[c] || c).join("[ .'-]?");
}

function adresse(e) {
  const t = (k) => (e[k] || '').trim() || null;
  const rue = [t('addr:housenumber'), t('addr:street')].filter(Boolean).join(' ');
  const ville = [t('addr:postcode'), t('addr:city')].filter(Boolean).join(' ');
  return [rue, ville].filter(Boolean).join(', ') || null;
}

/**
 * @returns {Promise<Map<number, Array<{nom, latitude, longitude, distance, adresse}>>>}
 *   pour chaque carte, ses magasins du plus proche au plus lointain
 */
export async function chercher(cartes, latitude, longitude) {
  const enseignes = cartes.map((c) => [c, simplifier(c.nom)]).filter(([, k]) => k.length >= 3);
  if (!enseignes.length) return new Map();
  const motif = [...new Set(enseignes.map(([, k]) => k))].map(motifSouple).join('|');
  const autour = `(around:${RAYON},${latitude.toFixed(3)},${longitude.toFixed(3)})`;
  const requete = `[out:json][timeout:20];
(
  nwr${autour}["shop"]["name"~"${motif}",i];
  nwr${autour}["amenity"]["name"~"${motif}",i];
  nwr${autour}["brand"~"${motif}",i];
);
out center tags;`;
  const r = await fetch('https://overpass-api.de/api/interpreter', {
    method: 'POST',
    body: new URLSearchParams({ data: requete }),
    signal: AbortSignal.timeout(25000),
  });
  if (!r.ok) throw new Error(`Overpass : réponse ${r.status}`);
  const resultat = new Map();
  for (const e of (await r.json()).elements || []) {
    const la = e.center?.lat ?? e.lat;
    const lo = e.center?.lon ?? e.lon;
    const tags = e.tags;
    if (la == null || lo == null || !tags) continue;
    const noms = [tags.name, tags.brand].filter(Boolean).map(simplifier);
    const d = Math.round(distance(latitude, longitude, la, lo));
    for (const [c, cle] of enseignes) {
      if (noms.some((n) => n.includes(cle))) {
        if (!resultat.has(c.id)) resultat.set(c.id, []);
        resultat.get(c.id).push({ nom: tags.name || tags.brand || c.nom, latitude: la, longitude: lo, distance: d, adresse: adresse(tags) });
      }
    }
  }
  for (const liste of resultat.values()) liste.sort((a, b) => a.distance - b.distance);
  return resultat;
}
