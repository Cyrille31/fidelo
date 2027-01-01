/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/** Fenêtre de choix d'un logo : propositions Wikidata / Commons, Google Images, image téléchargée. */
import { chercherLogos, lienGoogleImages } from './logos.js';
import { logoSurCarte } from './images.js';
import { h, fenetre, choisirImage, message } from './ui.js';

/**
 * Affiche les logos trouvés pour `nom`.
 * @returns {Promise<Blob|null>} l'image de carte prête à enregistrer, ou null
 */
export function choisirLogo(nom) {
  const liste = h('div', { class: 'logos' }, h('p', { class: 'aide' }, 'Recherche des logos…'));
  let resoudre;
  const choisi = new Promise((ok) => { resoudre = ok; });

  async function prendre(source) {
    try {
      const blob = source instanceof Blob ? source : await (await fetch(source, { signal: AbortSignal.timeout(15000) })).blob();
      resoudre(await logoSurCarte(blob));
    } catch {
      message('Image illisible. Essayez-en une autre.');
    }
  }

  chercherLogos(nom).then((logos) => {
    if (!logos.length) { liste.replaceChildren(h('p', { class: 'aide' }, `Aucun logo trouvé pour « ${nom} ».`)); return; }
    liste.replaceChildren(...logos.map((l) => h('button', { class: 'logo', onclick: () => prendre(l.url) },
      h('img', { src: l.url, alt: '', loading: 'lazy' }),
      h('span', { class: 'libelle' }, l.libelle),
      l.description ? h('span', { class: 'description' }, l.description) : null)));
  }).catch(() => {
    liste.replaceChildren(h('p', { class: 'aide' }, 'Pas de connexion : impossible de chercher le logo.'));
  });

  const autres = h('div', { class: 'autres-sources' },
    h('p', { class: 'aide' }, 'Pas le bon ? Cherchez sur Google Images : appui long sur le logo, « Ajouter à Photos », puis revenez ici.'),
    h('a', { class: 'bouton tonal', href: lienGoogleImages(nom), target: '_blank', rel: 'noopener' }, 'Chercher sur Google Images'),
    h('button', { class: 'tonal', onclick: async () => { const f = await choisirImage(); if (f) prendre(f); } }, 'Choisir l\'image téléchargée'));

  const d = fenetre(`Logo « ${nom} »`, [liste, autres], [{ texte: 'Annuler', valeur: null }]);
  d.then((v) => resoudre(v));
  choisi.then(() => document.querySelector('dialog.fenetre')?.close());
  return choisi.then((v) => { document.querySelector('dialog.fenetre')?.remove(); return v; });
}
