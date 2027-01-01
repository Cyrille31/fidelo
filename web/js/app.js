/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Point d'entrée : navigation entre les écrans (d'après l'adresse #/…),
 * démarrage, mise à jour de l'application.
 */
import * as base from './base.js';
import { etat, surEtat, actualiserPosition } from './etat.js';
import { ecranGrille } from './grille.js';
import { ecranFiche } from './fiche.js';
import { ecranCreation, ecranCode } from './creation.js';
import { ecranImage } from './image.js';
import { ecranAPropos } from './apropos.js';
import { h, message } from './ui.js';

const racine = document.getElementById('app');
let nettoyage = null;

/** Écrans : #/ grille, #/carte/ID, #/carte/ID/code, #/carte/ID/image, #/nouvelle, #/apropos. */
async function afficher() {
  nettoyage?.();
  nettoyage = null;
  document.querySelector('.menu')?.remove();
  const chemin = location.hash.replace(/^#/, '') || '/';
  const m = chemin.match(/^\/carte\/(\d+)(?:\/(code|image))?$/);
  let ecran;
  if (m) {
    const id = Number(m[1]);
    ecran = m[2] === 'code' ? await ecranCode(id) : m[2] === 'image' ? await ecranImage(id) : await ecranFiche(id);
  } else if (chemin === '/nouvelle') ecran = await ecranCreation();
  else if (chemin === '/apropos') ecran = ecranAPropos();
  else ecran = await ecranGrille();
  racine.replaceChildren(ecran.element);
  nettoyage = ecran.nettoyer || null;
  scrollTo(0, 0);
}

addEventListener('hashchange', afficher);

// --- Démarrage ----------------------------------------------------------------

afficher();
base.demanderPersistance();
actualiserPosition();
document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') actualiserPosition(); });

// --- Mise à jour : le service worker garde l'application hors ligne ; à la
// publication d'une nouvelle version, on propose de recharger.
if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('sw.js').then((r) => {
    const proposer = (sw) => {
      const bandeau = h('div', { class: 'bandeau-maj' },
        h('span', {}, 'Nouvelle version de Fidélo disponible.'),
        h('button', { onclick: () => sw.postMessage('activer') }, 'Mettre à jour'));
      document.body.append(bandeau);
    };
    if (r.waiting && navigator.serviceWorker.controller) proposer(r.waiting);
    r.addEventListener('updatefound', () => {
      const sw = r.installing;
      sw?.addEventListener('statechange', () => {
        if (sw.state === 'installed' && navigator.serviceWorker.controller) proposer(sw);
      });
    });
  }).catch(() => {});
  // Rechargement seulement lors d'une mise à jour, pas à la toute première installation.
  let recharge = !navigator.serviceWorker.controller;
  navigator.serviceWorker.addEventListener('controllerchange', () => { if (!recharge) { recharge = true; location.reload(); } });
}

export { etat, surEtat, message };
