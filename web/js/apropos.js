/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/** Écran « À propos » : version, licence, confidentialité. */
import { VERSION } from './version.js';
import { h, boutonIcone } from './ui.js';

export function ecranAPropos() {
  const p = (...t) => h('p', {}, ...t);
  const element = h('div', { class: 'ecran' },
    h('header', { class: 'barre' }, boutonIcone('retour', 'Retour', () => history.back()), h('h1', {}, 'À propos')),
    h('main', { class: 'apropos' },
      h('img', { src: 'icones/icone-192.png', alt: '', width: 96, height: 96, class: 'logo-appli' }),
      h('h2', {}, 'Fidélo'),
      p(`Version web ${VERSION} — CGExcel — Cyrille Gindre — © 2026`),
      p('Vos cartes de fidélité, sans publicité, sans compte, hors ligne.'),
      h('h3', {}, 'Installer sur iPhone'),
      p('Dans Safari : bouton Partager, puis « Sur l\'écran d\'accueil ». Fidélo s\'ouvre alors comme une application et fonctionne hors ligne.'),
      h('h3', {}, 'Licence'),
      p('MIT + BAL 1.0 — Bonne Action License. En échange, une seule chose vous est demandée, sur l\'honneur : faire une bonne action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier… c\'est vous qui voyez.'),
      h('h3', {}, 'Confidentialité'),
      p('Vos cartes, photos et commentaires restent dans ce téléphone : ni compte, ni serveur, ni publicité. Seuls partent sur Internet :'),
      h('ul', {},
        h('li', {}, 'le nom d\'une enseigne, quand vous cherchez son logo (Wikidata et Wikimedia Commons) ;'),
        h('li', {}, 'votre position arrondie à 100 m environ et les noms de vos enseignes, pour trouver les magasins proches (OpenStreetMap) ;'),
        h('li', {}, 'les coordonnées d\'un lieu que vous associez à une carte, pour proposer le nom de la commune (OpenStreetMap).')),
      p('Pensez à exporter une sauvegarde de temps en temps (menu ⋮ de l\'écran principal) : elle se restaure aussi dans l\'application Android.'),
      h('h3', {}, 'Bibliothèques'),
      p('zxing-wasm (MIT), zxing-cpp (Apache 2.0) et zint (BSD) pour les codes-barres ; fflate (MIT) pour les sauvegardes .zip.'),
      p(h('a', { href: 'https://github.com/Cyrille31/fidelo', target: '_blank', rel: 'noopener' }, 'Code source sur GitHub'))));
  return { element };
}
