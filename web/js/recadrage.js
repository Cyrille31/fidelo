/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Recadrage d'une image aux proportions d'une carte bancaire : on fait
 * glisser le cadre, on règle sa taille, on tourne d'un quart de tour.
 */
import { ouvrir, transformer, RATIO_CARTE } from './images.js';
import { h } from './ui.js';

/**
 * @param blob l'image à recadrer
 * @param onFini appelé avec la nouvelle image (Blob), ou null si on annule
 * @returns l'élément à afficher
 */
export function recadrage(blob, onFini) {
  const toile = h('canvas', { class: 'apercu' });
  const cadre = h('div', { class: 'cadre' });
  const scene = h('div', { class: 'scene' }, toile, cadre);
  const taille = h('input', { type: 'range', min: 20, max: 100, value: 90, 'aria-label': 'Taille du cadre' });
  let img = null;
  let quarts = 0;
  let pos = { x: 0.5, y: 0.5 }; // centre du cadre, en fractions de l'image affichée

  function dimensions() {
    const l = toile.clientWidth;
    const hh = toile.clientHeight;
    // Le plus grand cadre au ratio carte qui tient dans l'image, réduit par le curseur.
    let cl = l;
    let ch = cl / RATIO_CARTE;
    if (ch > hh) { ch = hh; cl = ch * RATIO_CARTE; }
    const k = Number(taille.value) / 100;
    return { l, hh, cl: cl * k, ch: ch * k };
  }

  function placer() {
    const { l, hh, cl, ch } = dimensions();
    pos.x = Math.min(1 - cl / l / 2, Math.max(cl / l / 2, pos.x));
    pos.y = Math.min(1 - ch / hh / 2, Math.max(ch / hh / 2, pos.y));
    Object.assign(cadre.style, { width: `${cl}px`, height: `${ch}px`, left: `${pos.x * l - cl / 2}px`, top: `${pos.y * hh - ch / 2}px` });
  }

  function peindre() {
    const q = quarts % 4;
    const tl = q % 2 ? img.height : img.width;
    const th = q % 2 ? img.width : img.height;
    const maxL = Math.min(scene.clientWidth || innerWidth - 32, 640);
    const maxH = innerHeight * 0.55;
    const k = Math.min(maxL / tl, maxH / th);
    toile.width = Math.round(tl * k);
    toile.height = Math.round(th * k);
    const g = toile.getContext('2d');
    g.translate(toile.width / 2, toile.height / 2);
    g.rotate((q * Math.PI) / 2);
    g.drawImage(img, (-img.width * k) / 2, (-img.height * k) / 2, img.width * k, img.height * k);
    toile.style.width = `${toile.width}px`;
    toile.style.height = `${toile.height}px`;
    placer();
  }

  // Glisser le cadre
  let depart = null;
  cadre.addEventListener('pointerdown', (e) => { depart = { x: e.clientX, y: e.clientY, pos: { ...pos } }; cadre.setPointerCapture(e.pointerId); });
  cadre.addEventListener('pointermove', (e) => {
    if (!depart) return;
    pos = { x: depart.pos.x + (e.clientX - depart.x) / toile.clientWidth, y: depart.pos.y + (e.clientY - depart.y) / toile.clientHeight };
    placer();
  });
  cadre.addEventListener('pointerup', () => { depart = null; });
  taille.addEventListener('input', placer);

  async function valider(entiere) {
    const { l, hh, cl, ch } = dimensions();
    const zone = entiere ? { x: 0, y: 0, l: 1, h: 1 } : { x: pos.x - cl / l / 2, y: pos.y - ch / hh / 2, l: cl / l, h: ch / hh };
    onFini(await transformer(blob, quarts, zone));
  }

  const element = h('div', { class: 'recadrage' },
    h('p', { class: 'aide' }, 'Faites glisser le cadre sur la carte, réglez sa taille, puis validez.'),
    scene,
    h('label', { class: 'curseur' }, 'Taille', taille),
    h('div', { class: 'rangee' },
      h('button', { class: 'tonal', onclick: () => { quarts = (quarts + 3) % 4; peindre(); }, 'aria-label': 'Tourner à gauche' }, '⟲'),
      h('button', { class: 'tonal', onclick: () => { quarts = (quarts + 1) % 4; peindre(); }, 'aria-label': 'Tourner à droite' }, '⟳'),
      h('button', { class: 'texte', onclick: () => valider(true) }, 'Image entière')),
    h('div', { class: 'rangee' },
      h('button', { class: 'texte', onclick: () => onFini(null) }, 'Annuler'),
      h('button', { class: 'principal', onclick: () => valider(false) }, 'Valider')));

  ouvrir(blob).then((i) => { img = i; requestAnimationFrame(peindre); });
  return element;
}
