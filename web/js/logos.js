/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Cherche le logo d'une enseigne sur Wikidata (logos officiels, anciens
 * compris) et Wikimedia Commons (fichiers « logo » au nom de l'enseigne).
 * Seul le nom de l'enseigne est envoyé.
 */
import { simplifier } from './magasins.js';

const WIKIDATA = 'https://www.wikidata.org/w/api.php?format=json&origin=*';
const COMMONS = 'https://commons.wikimedia.org/w/api.php?format=json&origin=*';
const EXTENSIONS = ['svg', 'png', 'jpg', 'jpeg', 'webp', 'gif'];

async function json(url) {
  const r = await fetch(url, { signal: AbortSignal.timeout(10000) });
  if (!r.ok) throw new Error(`Réponse ${r.status}`);
  return r.json();
}

const texte = (entite, champ) => (entite[champ]?.fr || entite[champ]?.en)?.value ?? null;

/** Fichiers de logo (P154) des entités Wikidata trouvées pour ce nom. */
async function pistesWikidata(nom) {
  const recherche = await json(`${WIKIDATA}&action=wbsearchentities&language=fr&uselang=fr&type=item&limit=6&search=${encodeURIComponent(nom)}`);
  const ids = (recherche.search || []).map((r) => r.id);
  if (!ids.length) return [];
  const { entities } = await json(`${WIKIDATA}&action=wbgetentities&props=claims|labels|descriptions&languages=fr|en&ids=${ids.join('|')}`);
  return ids.flatMap((id) => {
    const e = entities[id];
    const libelle = e && texte(e, 'labels');
    if (!libelle) return [];
    const fichiers = (e.claims?.P154 || []).map((c) => c.mainsnak?.datavalue?.value).filter(Boolean).slice(0, 3);
    return fichiers.map((f) => ({ fichier: f.replace(/_/g, ' '), libelle, description: texte(e, 'descriptions') }));
  });
}

/** Fichiers de Commons dont le nom contient « logo » et celui de l'enseigne. */
async function pistesCommons(nom) {
  const r = await json(`${COMMONS}&action=query&list=search&srnamespace=6&srlimit=20&srsearch=${encodeURIComponent(`${nom} logo`)}`);
  const cle = simplifier(nom);
  return (r.query?.search || [])
    .map((s) => s.title.replace(/^(File|Fichier):/, ''))
    .filter((t) => {
      const s = simplifier(t);
      return s.includes('logo') && s.includes(cle) && EXTENSIONS.includes(t.split('.').pop().toLowerCase());
    })
    .map((t) => ({ fichier: t, libelle: t.replace(/\.[^.]+$/, ''), description: 'Wikimedia Commons' }));
}

/** Adresses des vignettes de 600 pixels (les SVG sont convertis en PNG par Commons). */
async function vignettes(fichiers) {
  if (!fichiers.length) return {};
  const r = await json(`${COMMONS}&action=query&prop=imageinfo&iiprop=url&iiurlwidth=600&titles=${fichiers.map((f) => encodeURIComponent(`File:${f}`)).join('|')}`);
  const adresses = {};
  const normal = Object.fromEntries((r.query?.normalized || []).map((n) => [n.to, n.from]));
  for (const p of Object.values(r.query?.pages || {})) {
    const url = p.imageinfo?.[0]?.thumburl || p.imageinfo?.[0]?.url;
    if (url) adresses[(normal[p.title] || p.title).replace(/^File:/, '')] = url;
  }
  return adresses;
}

/**
 * Au plus `maximum` logos : [{ libelle, description, url }], du plus pertinent
 * au moins pertinent. Lève une erreur sans connexion.
 */
export async function chercherLogos(nom, maximum = 8) {
  const [wd, cm] = await Promise.allSettled([pistesWikidata(nom), pistesCommons(nom)]);
  if (wd.status === 'rejected' && cm.status === 'rejected') throw wd.reason;
  const vus = new Set();
  const pistes = [...(wd.value || []), ...(cm.value || [])]
    .filter((p) => !vus.has(p.fichier.toLowerCase()) && vus.add(p.fichier.toLowerCase()))
    .slice(0, maximum);
  const adresses = await vignettes(pistes.map((p) => p.fichier));
  return pistes.filter((p) => adresses[p.fichier]).map((p) => ({ ...p, url: adresses[p.fichier] }));
}

/** Lien de recherche Google Images « <enseigne> logo », ouvert dans le navigateur. */
export const lienGoogleImages = (nom) => `https://www.google.com/search?tbm=isch&q=${encodeURIComponent(`${nom} logo`)}`;
