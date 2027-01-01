/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Modifier l'image d'une carte : recadrer, tourner, remplacer, logo, retirer.
 * Pour les retouches poussées (effacer, tampon, texte), l'image peut être
 * envoyée dans Photos, retouchée avec l'éditeur d'iOS, puis reprise ici.
 */
import * as base from './base.js';
import { recadrage } from './recadrage.js';
import { choisirLogo } from './choixlogo.js';
import { h, remplir, boutonIcone, choisirImage, confirmer, message, urlImage } from './ui.js';

export async function ecranImage(id) {
  const main = h('main', { class: 'edition-image' });
  const element = h('div', { class: 'ecran' },
    h('header', { class: 'barre' }, boutonIcone('retour', 'Retour', () => { location.hash = `#/carte/${id}`; }), h('h1', {}, 'Image de la carte')), main);

  async function remplacer(blob) {
    const carte = await base.carte(id);
    const chemin = blob ? await base.enregistrerImage('recto', blob) : null;
    await base.supprimerImage(carte.recto);
    await base.modifierCarte(id, { recto: chemin });
    message(blob ? 'Image enregistrée.' : 'Image retirée.');
    location.hash = `#/carte/${id}`;
  }

  function recadrer(blob) {
    main.replaceChildren(recadrage(blob, (nouvelle) => { if (nouvelle) remplacer(nouvelle); else dessiner(); }));
  }

  async function dessiner() {
    const carte = await base.carte(id);
    if (!carte) { location.hash = '#/'; return; }
    const blob = carte.recto ? await base.image(carte.recto) : null;
    const url = await urlImage(base, carte.recto);
    const nouvelle = async (camera) => { const f = await choisirImage({ camera }); if (f) recadrer(f); };
    remplir(main,
      url ? h('img', { src: url, alt: 'Image actuelle', class: 'image-actuelle' }) : h('p', { class: 'aide' }, 'Cette carte n\'a pas d\'image.'),
      blob ? h('button', { class: 'principal', onclick: () => recadrer(blob) }, 'Recadrer ou tourner') : null,
      h('button', { class: 'tonal', onclick: () => nouvelle(true) }, 'Prendre une photo'),
      h('button', { class: 'tonal', onclick: () => nouvelle(false) }, 'Remplacer par une image…'),
      h('button', { class: 'tonal', onclick: async () => { const b = await choisirLogo(carte.nom); if (b) remplacer(b); } }, 'Chercher le logo'),
      blob && navigator.canShare?.({ files: [new File([blob], 'carte.jpg', { type: blob.type })] })
        ? h('div', { class: 'bloc' },
          h('p', { class: 'aide' }, 'Pour effacer une partie, utiliser un tampon ou ajouter du texte : envoyez l\'image dans Photos (« Enregistrer l\'image »), retouchez-la avec l\'éditeur de Photos, puis revenez choisir « Remplacer par une image… ».'),
          h('button', { class: 'texte', onclick: () => navigator.share({ files: [new File([blob], `${carte.nom}.jpg`, { type: blob.type })] }).catch(() => {}) }, 'Envoyer l\'image dans Photos…'))
        : null,
      blob ? h('button', { class: 'texte danger', onclick: async () => { if (await confirmer('Retirer l\'image ?', 'La tuile affichera les initiales de l\'enseigne.', 'Retirer', true)) remplacer(null); } }, 'Retirer l\'image') : null);
  }

  await dessiner();
  return { element };
}
