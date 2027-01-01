/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/** Écran principal : la grille des cartes, la recherche et le menu. */
import * as base from './base.js';
import { etat, surEtat, colonnes, choisirColonnes } from './etat.js';
import { trier } from './tri.js';
import * as sauvegarde from './sauvegarde.js';
import { h, remplir, icone, boutonIcone, menu, message, fenetre, confirmer, urlImage, couleurDe, initiales, distanceLisible } from './ui.js';

const simple = (t) => t.normalize('NFD').replace(/\p{Mn}+/gu, '').toLowerCase();

function tuile(carte, section) {
  const d = section.distances.get(carte.id);
  const magasin = section.magasins.has(carte.id);
  const visuel = h('div', { class: 'visuel', style: `background:${couleurDe(carte.nom)}` }, h('span', {}, initiales(carte.nom)));
  urlImage(base, carte.recto).then((url) => {
    if (url) visuel.replaceChildren(h('img', { src: url, alt: '', loading: 'lazy' }));
  });
  return h('a', { class: `tuile${section.encadrees.has(carte.id) ? ' encadree' : ''}`, href: `#/carte/${carte.id}` },
    visuel,
    h('div', { class: 'legende' },
      carte.favori ? icone('coeur', 14) : null,
      h('span', { class: 'nom' }, carte.nom)),
    d != null ? h('div', { class: 'distance' }, `${magasin ? 'magasin à ' : 'à '}${distanceLisible(d)}`) : null);
}

/** Bandeau d'installation, sur iPhone dans Safari tant que Fidélo n'est pas sur l'écran d'accueil. */
function bandeauInstallation() {
  const ios = /iPhone|iPad/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
  const installee = matchMedia('(display-mode: standalone)').matches || navigator.standalone;
  if (!ios || installee || localStorage.getItem('installationVue')) return null;
  const b = h('div', { class: 'installation' },
    h('p', {}, 'Pour installer Fidélo : touchez Partager ', h('span', { class: 'partager' }, '⎋'), ' puis « Sur l\'écran d\'accueil ».'),
    h('button', { class: 'texte', onclick: () => { localStorage.setItem('installationVue', '1'); b.remove(); } }, 'Compris'));
  return b;
}

async function exporter() {
  try {
    const { fichier, cartes, images } = await sauvegarde.exporter();
    // Sur iPhone, la feuille de partage permet « Enregistrer dans Fichiers », iCloud Drive…
    if (navigator.canShare?.({ files: [fichier] })) {
      try {
        await navigator.share({ files: [fichier], title: fichier.name });
      } catch (e) {
        if (e.name === 'AbortError') return;
        throw e;
      }
    } else {
      const a = h('a', { href: URL.createObjectURL(fichier), download: fichier.name });
      document.body.append(a);
      a.click();
      a.remove();
    }
    message(`Sauvegarde : ${cartes} carte(s), ${images} image(s).`);
  } catch (e) {
    message(`Export impossible : ${e.message}`);
  }
}

async function importer() {
  const champ = h('input', { type: 'file', accept: '.zip,application/zip', style: 'display:none' });
  champ.addEventListener('change', async () => {
    const f = champ.files[0];
    champ.remove();
    if (!f) return;
    let liste;
    try {
      liste = await sauvegarde.lire(f);
    } catch (e) {
      message(e instanceof sauvegarde.ErreurSauvegarde ? e.message : `Import impossible : ${e.message}`, 5000);
      return;
    }
    const choix = await fenetre('Importer une sauvegarde', h('p', {},
      `${liste.length} carte(s) dans ce fichier. Fusionner les ajoute à vos cartes (sans doublons) ; remplacer efface d'abord toutes vos cartes actuelles.`), [
      { texte: 'Annuler', valeur: null },
      { texte: 'Remplacer', valeur: 'remplacer', danger: true },
      { texte: 'Fusionner', valeur: 'fusionner', principal: true },
    ]);
    if (!choix) return;
    if (choix === 'remplacer' && !(await confirmer('Tout remplacer ?', 'Toutes vos cartes actuelles seront effacées et remplacées par celles de la sauvegarde.', 'Tout remplacer', true))) return;
    try {
      const b = await sauvegarde.appliquer(liste, choix === 'remplacer');
      message(choix === 'remplacer' ? `${b.ajoutees} carte(s) restaurée(s).` : `${b.ajoutees} carte(s) ajoutée(s), ${b.dejaPresentes} déjà présente(s).`, 5000);
    } catch (e) {
      message(`Import impossible : ${e.message}. Vos cartes n'ont pas été modifiées.`, 6000);
    }
  });
  document.body.append(champ);
  champ.click();
}

export async function ecranGrille() {
  let recherche = null;
  const contenu = h('main', { class: 'grille-conteneur' });
  const zoneRecherche = h('div', { class: 'recherche', hidden: true });
  const champ = h('input', { type: 'search', placeholder: 'Rechercher une carte', autocomplete: 'off', oninput: () => { recherche = champ.value; dessiner(); } });
  zoneRecherche.append(champ, boutonIcone('fermer', 'Fermer la recherche', () => { recherche = null; champ.value = ''; zoneRecherche.hidden = true; dessiner(); }));

  const boutonMenu = boutonIcone('menu', 'Menu', () => menu(boutonMenu, [
    ...[2, 3, 4].map((n) => ({ texte: `${n} colonnes`, coche: colonnes() === n, action: () => choisirColonnes(n) })),
    { texte: 'Exporter une sauvegarde', action: exporter },
    { texte: 'Importer une sauvegarde', action: importer },
    { texte: 'À propos', action: () => { location.hash = '#/apropos'; } },
  ]));

  async function dessiner() {
    const [cartes, lieux] = await Promise.all([base.cartes(), base.lieux()]);
    const magasins = new Map([...etat.magasins].map(([id, l]) => [id, l[0].distance]));
    let sections = trier(cartes, lieux, etat.position, magasins);
    if (recherche?.trim()) {
      const cle = simple(recherche.trim());
      sections = sections.map((s) => ({ ...s, cartes: s.cartes.filter((c) => simple(c.nom).includes(cle)) })).filter((s) => s.cartes.length);
    }
    contenu.style.setProperty('--colonnes', colonnes());
    if (!cartes.length) {
      contenu.replaceChildren(h('p', { class: 'vide' }, 'Aucune carte pour l\'instant.', h('br'), 'Touchez + pour ajouter votre première carte.'));
      return;
    }
    if (!sections.length) {
      contenu.replaceChildren(h('p', { class: 'vide' }, `Aucune carte ne correspond à « ${recherche.trim()} ».`));
      return;
    }
    const titres = sections.length > 1;
    remplir(contenu, sections.flatMap((s) => [
      titres ? h('h2', { class: 'titre-section' }, s.titre) : null,
      h('div', { class: 'grille' }, s.cartes.map((c) => tuile(c, s))),
    ]));
  }

  /** Message bref en haut de l'écran quand de nouveaux magasins proches sont trouvés. */
  async function annoncer() {
    const ids = [...etat.magasins.keys()];
    if (!ids.length || ids.every((id) => etat.annonces.has(id))) return;
    ids.forEach((id) => etat.annonces.add(id));
    const noms = ids.map((id) => etat.magasins.get(id)[0].nom);
    message(noms.length === 1 ? `Magasin proche : ${noms[0]}` : `Magasins proches : ${noms.slice(0, 3).join(', ')}${noms.length > 3 ? '…' : ''}`, 4000, true);
  }

  const element = h('div', { class: 'ecran' },
    h('header', { class: 'barre' },
      h('img', { src: 'icones/icone-192.png', alt: '', class: 'marque', width: 28, height: 28 }),
      h('h1', {}, 'Fidélo'),
      boutonIcone('loupe', 'Rechercher', () => { zoneRecherche.hidden = false; champ.focus(); }),
      boutonMenu),
    zoneRecherche,
    bandeauInstallation(),
    contenu,
    h('a', { class: 'fab', href: '#/nouvelle', 'aria-label': 'Ajouter une carte' }, icone('plus', 28)));

  await dessiner();
  annoncer();
  const d1 = surEtat(() => { dessiner(); annoncer(); });
  const d2 = base.surChangement(dessiner);
  return { element, nettoyer: () => { d1(); d2(); } };
}
