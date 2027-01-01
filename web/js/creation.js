/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Création d'une carte en quelques temps : code-barres, recto, nom, (logo),
 * commentaire avec aperçu. Et modification du code d'une carte existante.
 */
import * as base from './base.js';
import { chercherMagasins } from './etat.js';
import { FORMAT_PHOTO } from './formats.js';
import { etapeScan, etapeSaisie } from './etapes.js';
import { recadrage } from './recadrage.js';
import { choisirLogo } from './choixlogo.js';
import { h, boutonIcone, choisirImage, couleurDe, initiales, message } from './ui.js';

const TITRES = {
  scan: 'Scanner le code-barres',
  saisie: 'Saisir le numéro',
  recto: 'Image de la carte',
  recadrage: 'Recadrer l\'image',
  nom: 'Nom de l\'enseigne',
  commentaire: 'Dernière étape',
};

export async function ecranCreation() {
  const brouillon = { valeur: '', format: null, reglages: '', photoCode: null, recto: null, nom: '', commentaire: '' };
  const pile = [];
  let etape = null;
  let nettoyerEtape = null;
  let alerte = null;
  let imageARecadrer = null;
  const titre = h('h1', {});
  const main = h('main', { class: 'creation' });
  const element = h('div', { class: 'ecran' },
    h('header', { class: 'barre' }, boutonIcone('retour', 'Retour', retour), titre), main);

  function aller(nouvelle, empiler = true) {
    if (empiler && etape) pile.push(etape);
    etape = nouvelle;
    nettoyerEtape?.();
    nettoyerEtape = null;
    titre.textContent = TITRES[etape];
    const e = construire();
    main.replaceChildren(e.element);
    nettoyerEtape = e.nettoyer || null;
    scrollTo(0, 0);
  }

  function retour() {
    if (pile.length) aller(pile.pop(), false);
    else location.hash = '#/';
  }

  const codeTrouve = (code) => {
    Object.assign(brouillon, { valeur: code.valeur, format: code.format, reglages: code.reglages, photoCode: null });
    alerte = null;
    aller('recto');
  };
  const codeDouteux = (code, texte) => {
    if (code) Object.assign(brouillon, { valeur: code.valeur, format: code.format, reglages: code.reglages });
    alerte = texte;
    aller('saisie');
  };

  async function choisirRecto(camera) {
    const f = await choisirImage({ camera });
    if (!f) return;
    imageARecadrer = f;
    aller('recadrage');
  }

  function apercuTuile() {
    const visuel = h('div', { class: 'visuel', style: `background:${couleurDe(brouillon.nom || '?')}` }, h('span', {}, initiales(brouillon.nom || '?')));
    if (brouillon.recto) visuel.replaceChildren(h('img', { src: URL.createObjectURL(brouillon.recto), alt: '' }));
    return h('div', { class: 'tuile apercu-tuile' }, visuel, h('div', { class: 'legende' }, h('span', { class: 'nom' }, brouillon.nom)));
  }

  async function chercherLogo() {
    const blob = await choisirLogo(brouillon.nom);
    if (blob) { brouillon.recto = blob; aller('commentaire', false); }
  }

  async function enregistrer(recadrer) {
    const recto = brouillon.recto ? await base.enregistrerImage('recto', brouillon.recto) : null;
    const photoCode = brouillon.photoCode ? await base.enregistrerImage('code', brouillon.photoCode) : null;
    const id = await base.ajouterCarte({
      nom: brouillon.nom,
      valeur: brouillon.photoCode ? '' : brouillon.valeur,
      format: brouillon.photoCode ? FORMAT_PHOTO : brouillon.format,
      reglages: brouillon.reglages || null,
      recto,
      photoCode,
      commentaire: brouillon.commentaire.trim() || null,
    });
    chercherMagasins(true);
    location.replace(recadrer ? `#/carte/${id}/image` : `#/carte/${id}`);
  }

  function construire() {
    switch (etape) {
      case 'scan':
        return etapeScan({ onBon: codeTrouve, onDouteux: codeDouteux, onManuel: () => { alerte = null; aller('saisie'); } });
      case 'saisie':
        return etapeSaisie({
          valeur: brouillon.valeur,
          format: brouillon.format,
          alerte,
          onValider: (valeur, format) => {
            // Un numéro retapé perd les réglages de dessin du QR code lu.
            const reglages = valeur === brouillon.valeur && format === brouillon.format ? brouillon.reglages : '';
            Object.assign(brouillon, { valeur, format, reglages, photoCode: null });
            aller('recto');
          },
          onPhoto: (blob) => { Object.assign(brouillon, { photoCode: blob, valeur: '', format: FORMAT_PHOTO }); message('Photo du code gardée.'); aller('recto'); },
        });
      case 'recto':
        if (brouillon.recto) {
          return { element: h('div', { class: 'recto' }, apercuTuile(), h('div', { class: 'rangee' },
            h('button', { class: 'texte', onclick: () => { brouillon.recto = null; aller('recto', false); } }, 'Reprendre'),
            h('button', { class: 'principal', onclick: () => aller('nom') }, 'Continuer'))) };
        }
        return { element: h('div', { class: 'recto' },
          h('p', {}, 'Photographiez le recto de la carte, ou choisissez une image (logo, capture d\'écran). Sans image, Fidélo vous proposera le logo de l\'enseigne.'),
          h('button', { class: 'principal', onclick: () => choisirRecto(true) }, 'Prendre une photo'),
          h('button', { class: 'tonal', onclick: () => choisirRecto(false) }, 'Photothèque…'),
          h('button', { class: 'texte', onclick: () => aller('nom') }, 'Passer')) };
      case 'recadrage':
        return { element: recadrage(imageARecadrer, (blob) => {
          if (blob) brouillon.recto = blob;
          aller(pile.pop() || 'recto', false);
        }) };
      case 'nom': {
        const champ = h('input', { type: 'text', value: brouillon.nom, placeholder: 'Carrefour, Leroy Merlin…', autocomplete: 'off', enterkeyhint: 'next' });
        const suivant = async () => {
          const nom = champ.value.trim();
          if (!nom) { champ.focus(); return; }
          brouillon.nom = nom;
          if (!brouillon.recto) {
            const blob = await choisirLogo(nom);
            if (blob) brouillon.recto = blob;
          }
          aller('commentaire');
        };
        champ.addEventListener('keydown', (e) => { if (e.key === 'Enter') suivant(); });
        setTimeout(() => champ.focus(), 100);
        return { element: h('div', { class: 'nom-etape' }, h('label', {}, 'Nom de l\'enseigne', champ), h('button', { class: 'principal', onclick: suivant }, 'Continuer')) };
      }
      case 'commentaire': {
        const zone = h('textarea', { rows: 4, placeholder: 'Facultatif : identifiant, date d\'expiration, avantages…' }, brouillon.commentaire);
        zone.addEventListener('input', () => { brouillon.commentaire = zone.value; });
        return { element: h('div', { class: 'commentaire-etape' },
          h('p', { class: 'aide' }, 'Aperçu dans la grille :'),
          apercuTuile(),
          h('div', { class: 'rangee' },
            brouillon.recto ? h('button', { class: 'texte', onclick: () => enregistrer(true) }, 'Recadrer…') : null,
            h('button', { class: 'texte', onclick: () => { brouillon.recto = null; aller('recto'); } }, brouillon.recto ? 'Changer d\'image' : 'Ajouter une image'),
            h('button', { class: 'texte', onclick: chercherLogo }, 'Chercher un logo sur Internet')),
          h('label', {}, 'Commentaire', zone),
          h('button', { class: 'principal', onclick: () => enregistrer(false) }, 'Enregistrer la carte')) };
      }
      default:
        return { element: h('div') };
    }
  }

  aller('scan');
  return { element, nettoyer: () => nettoyerEtape?.() };
}

/** Modifier le code-barres d'une carte existante : saisie pré-remplie, nouveau scan ou photo. */
export async function ecranCode(id) {
  const carte = await base.carte(id);
  if (!carte) { location.hash = '#/'; return { element: h('div') }; }
  const main = h('main', { class: 'creation' });
  const titre = h('h1', {}, 'Modifier le code-barres');
  let nettoyerEtape = null;
  const element = h('div', { class: 'ecran' },
    h('header', { class: 'barre' }, boutonIcone('retour', 'Retour', () => { location.hash = `#/carte/${id}`; }), titre), main);

  async function enregistrer(valeur, format, reglages, photo) {
    const photoCode = photo ? await base.enregistrerImage('code', photo) : null;
    if (carte.photoCode) await base.supprimerImage(carte.photoCode);
    await base.modifierCarte(id, photo
      ? { valeur: '', format: FORMAT_PHOTO, reglages: null, photoCode }
      : { valeur, format, reglages: reglages || null, photoCode: null });
    message('Code-barres enregistré.');
    location.hash = `#/carte/${id}`;
  }

  function saisie(valeur, format, alerte, reglages = '') {
    nettoyerEtape?.();
    nettoyerEtape = null;
    const e = etapeSaisie({
      valeur,
      format: format === FORMAT_PHOTO ? null : format,
      alerte,
      bouton: 'Enregistrer le code',
      onValider: (v, f) => enregistrer(v, f, v === valeur && f === format ? reglages : ''),
      onPhoto: (blob) => enregistrer('', FORMAT_PHOTO, '', blob),
    });
    main.replaceChildren(e.element, h('button', { class: 'tonal', onclick: scanner }, 'Scanner à nouveau'));
  }

  function scanner() {
    const e = etapeScan({
      onBon: (code) => enregistrer(code.valeur, code.format, code.reglages),
      onDouteux: (code, texte) => saisie(code?.valeur ?? carte.valeur, code?.format ?? carte.format, texte, code?.reglages),
      onManuel: () => saisie(carte.valeur, carte.format, null, carte.reglages),
    });
    main.replaceChildren(e.element);
    nettoyerEtape = e.nettoyer;
  }

  saisie(carte.valeur, carte.format, null, carte.reglages);
  return { element, nettoyer: () => nettoyerEtape?.() };
}
