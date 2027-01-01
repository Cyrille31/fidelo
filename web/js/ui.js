/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/** Petits outils d'interface : création d'éléments, fenêtres, messages. */

/**
 * Crée un élément : h('button', { class: 'x', onclick }, 'Texte', enfant…).
 * Les attributs « on… » deviennent des écouteurs ; null et false sont ignorés.
 */
export function h(nom, attributs = {}, ...enfants) {
  const e = document.createElement(nom);
  for (const [k, v] of Object.entries(attributs || {})) {
    if (v == null || v === false) continue;
    if (k.startsWith('on')) e.addEventListener(k.slice(2), v);
    else if (k === 'html') e.innerHTML = v;
    else e.setAttribute(k, v === true ? '' : v);
  }
  for (const c of enfants.flat()) if (c != null && c !== false) e.append(c instanceof Node ? c : String(c));
  return e;
}

/** Remplace le contenu d'un élément, en ignorant les enfants absents (null, false). */
export function remplir(e, ...enfants) {
  e.replaceChildren(...enfants.flat().filter((c) => c != null && c !== false));
}

/** Icônes en SVG (dessins Material, libres), pour ne dépendre d'aucune police. */
const CHEMINS = {
  plus: 'M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z',
  retour: 'M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z',
  menu: 'M12 8a2 2 0 1 0 0-4 2 2 0 0 0 0 4zm0 2a2 2 0 1 0 0 4 2 2 0 0 0 0-4zm0 6a2 2 0 1 0 0 4 2 2 0 0 0 0-4z',
  loupe: 'M15.5 14h-.79l-.28-.27A6.47 6.47 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z',
  fermer: 'M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z',
  coeur: 'M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z',
  coeurVide: 'M16.5 3c-1.74 0-3.41.81-4.5 2.09C10.91 3.81 9.24 3 7.5 3 4.42 3 2 5.42 2 8.5c0 3.78 3.4 6.86 8.55 11.54L12 21.35l1.45-1.32C18.6 15.36 22 12.28 22 8.5 22 5.42 19.58 3 16.5 3zm-4.4 15.55-.1.1-.1-.1C7.14 14.24 4 11.39 4 8.5 4 6.5 5.5 5 7.5 5c1.54 0 3.04.99 3.57 2.36h1.87C13.46 5.99 14.96 5 16.5 5c2 0 3.5 1.5 3.5 3.5 0 2.89-3.14 5.74-7.9 10.05z',
  lieu: 'M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5a2.5 2.5 0 0 1 0-5 2.5 2.5 0 0 1 0 5z',
  caddie: 'M7 18c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zM1 2v2h2l3.6 7.59-1.35 2.45c-.16.28-.25.61-.25.96 0 1.1.9 2 2 2h12v-2H7.42a.25.25 0 0 1-.25-.25l.03-.12.9-1.63h7.45c.75 0 1.41-.41 1.75-1.03l3.58-6.49A1 1 0 0 0 20 4H5.21l-.94-2H1zm16 16c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z',
  corbeille: 'M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z',
  check: 'M9 16.17 4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z',
};
export function icone(nom, taille = 24) {
  const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  s.setAttribute('viewBox', '0 0 24 24');
  s.setAttribute('width', taille);
  s.setAttribute('height', taille);
  s.setAttribute('aria-hidden', 'true');
  const p = document.createElementNS('http://www.w3.org/2000/svg', 'path');
  p.setAttribute('d', CHEMINS[nom]);
  p.setAttribute('fill', 'currentColor');
  s.append(p);
  return s;
}

export const boutonIcone = (nom, libelle, onclick) => h('button', { class: 'icone', 'aria-label': libelle, title: libelle, onclick }, icone(nom));

/** Message bref, en bas de l'écran (en haut avec `enHaut`, pour les magasins proches). */
export function message(texte, duree = 3500, enHaut = false) {
  document.querySelectorAll('.message').forEach((x) => x.remove());
  const m = h('div', { class: `message${enHaut ? ' en-haut' : ''}`, role: 'status' }, texte);
  document.body.append(m);
  requestAnimationFrame(() => m.classList.add('visible'));
  setTimeout(() => { m.classList.remove('visible'); setTimeout(() => m.remove(), 400); }, duree);
}

/**
 * Fenêtre modale. `boutons` : [{ texte, valeur, principal, danger }].
 * @returns {Promise<any>} la valeur du bouton choisi, ou null si on ferme
 */
export function fenetre(titre, contenu, boutons = [{ texte: 'OK', valeur: true, principal: true }]) {
  return new Promise((ok) => {
    const d = h('dialog', { class: 'fenetre' });
    const fermer = (v) => { d.close(); d.remove(); ok(v); };
    d.append(
      titre ? h('h2', {}, titre) : null,
      h('div', { class: 'contenu' }, contenu),
      h('div', { class: 'actions' }, boutons.map((b) => h('button', {
        class: b.principal ? 'principal' : b.danger ? 'danger' : 'texte',
        onclick: () => fermer(typeof b.valeur === 'function' ? b.valeur() : b.valeur),
      }, b.texte))),
    );
    d.addEventListener('cancel', (e) => { e.preventDefault(); fermer(null); });
    d.addEventListener('click', (e) => { if (e.target === d) fermer(null); });
    document.body.append(d);
    d.showModal();
  });
}

export const confirmer = (titre, texte, oui = 'Confirmer', danger = false) => fenetre(titre, h('p', {}, texte), [
  { texte: 'Annuler', valeur: false },
  { texte: oui, valeur: true, principal: !danger, danger },
]);

/** Demande un texte. @returns {Promise<string|null>} */
export function demanderTexte(titre, valeur = '', { multiligne = false, aide = '', oui = 'Enregistrer' } = {}) {
  const champ = multiligne
    ? h('textarea', { rows: 5 }, valeur)
    : h('input', { type: 'text', value: valeur, autocomplete: 'off' });
  const p = fenetre(titre, [aide ? h('p', { class: 'aide' }, aide) : null, champ], [
    { texte: 'Annuler', valeur: null },
    { texte: oui, valeur: () => champ.value.trim(), principal: true },
  ]);
  setTimeout(() => champ.focus(), 50);
  return p;
}

/** Menu déroulant attaché à un bouton. `choix` : [{ texte, action, danger, coche }] */
export function menu(ancre, choix) {
  document.querySelector('.menu')?.remove();
  const m = h('div', { class: 'menu', role: 'menu' }, choix.filter(Boolean).map((c) => h('button', {
    role: 'menuitem',
    class: c.danger ? 'danger' : null,
    onclick: () => { m.remove(); c.action(); },
  }, c.coche ? icone('check', 18) : h('span', { class: 'sans-coche' }), c.texte)));
  document.body.append(m);
  const r = ancre.getBoundingClientRect();
  m.style.top = `${r.bottom + 4}px`;
  m.style.right = `${Math.max(8, innerWidth - r.right)}px`;
  setTimeout(() => document.addEventListener('click', function f(e) {
    if (!m.contains(e.target)) { m.remove(); document.removeEventListener('click', f); }
  }), 0);
}

/**
 * Fait choisir une image à l'utilisateur. Sur iPhone, iOS propose la
 * photothèque, l'appareil photo ou l'app Fichiers.
 * @returns {Promise<File|null>}
 */
export function choisirImage({ camera = false } = {}) {
  return new Promise((ok) => {
    const champ = h('input', { type: 'file', accept: 'image/*', capture: camera ? 'environment' : null, style: 'display:none' });
    champ.addEventListener('change', () => { ok(champ.files[0] || null); champ.remove(); });
    champ.addEventListener('cancel', () => { ok(null); champ.remove(); });
    document.body.append(champ);
    champ.click();
  });
}

/** Image d'une carte rangée dans la base, affichée via une adresse temporaire. */
const adresses = new Map();
export async function urlImage(base, chemin) {
  if (!chemin) return null;
  if (!adresses.has(chemin)) {
    const blob = await base.image(chemin);
    if (!blob) return null;
    adresses.set(chemin, URL.createObjectURL(blob));
  }
  return adresses.get(chemin);
}

/** Couleur stable tirée du nom, pour les cartes sans image (initiales). */
export function couleurDe(nom) {
  let x = 0;
  for (const c of nom) x = (x * 31 + c.codePointAt(0)) >>> 0;
  return `hsl(${x % 360} 55% 42%)`;
}

export const initiales = (nom) => nom.trim().split(/\s+/).slice(0, 2).map((m) => m[0]?.toUpperCase() ?? '').join('') || '?';

export const distanceLisible = (m) => (m < 1000 ? `${m} m` : `${(m / 1000).toFixed(1).replace('.', ',')} km`);
