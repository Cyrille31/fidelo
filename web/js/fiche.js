/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/** Fiche d'une carte : le code à présenter en caisse, puis commentaire, favori, lieux. */
import * as base from './base.js';
import { etat, surEtat, positionConnue } from './etat.js';
import { dessiner } from './codes.js';
import { FORMATS, FORMAT_PHOTO, numeroLisible } from './formats.js';
import { relever, localite, distance, lienCarte } from './geo.js';
import { choisirLogo } from './choixlogo.js';
import { h, remplir, icone, boutonIcone, menu, message, fenetre, confirmer, demanderTexte, urlImage, distanceLisible } from './ui.js';

/** Garde l'écran allumé tant que la fiche est affichée (si le navigateur le permet). */
function garderEcranAllume() {
  let verrou = null;
  const demander = async () => { try { verrou = await navigator.wakeLock?.request('screen'); } catch { /* refusé */ } };
  const visible = () => { if (document.visibilityState === 'visible') demander(); };
  demander();
  document.addEventListener('visibilitychange', visible);
  return () => { document.removeEventListener('visibilitychange', visible); verrou?.release().catch(() => {}); };
}

async function zoneCode(carte) {
  const zone = h('section', { class: 'zone-code' });
  if (carte.format === FORMAT_PHOTO) {
    const url = await urlImage(base, carte.photoCode);
    zone.append(
      url ? h('img', { src: url, alt: 'Photo du code-barres', class: 'photo-code' }) : null,
      h('p', { class: 'avertissement' }, 'Photo du code, faute de lecture : la caisse pourrait ne pas la lire. Essayez « Modifier le code-barres ».'));
    return zone;
  }
  const f = FORMATS[carte.format];
  const dessin = h('div', { class: `dessin ${f?.carre ? 'carre' : 'lineaire'}` });
  try {
    dessin.innerHTML = await dessiner(carte.valeur, carte.format, carte.reglages);
  } catch {
    dessin.append(h('p', { class: 'avertissement' }, 'Ce numéro ne peut pas être dessiné dans ce format. Corrigez-le avec « Modifier le code-barres ».'));
  }
  zone.append(dessin);
  if (carte.valeur.length <= 40) {
    const lisible = numeroLisible(carte.valeur);
    zone.append(h('p', { class: `numero${lisible.length > 20 ? ' long' : ''}` }, lisible));
  } else {
    zone.append(h('button', { class: 'texte', onclick: () => fenetre('Contenu du code', h('pre', { class: 'contenu-code' }, carte.valeur)) }, `Afficher le contenu (${carte.valeur.length} caractères)`));
  }
  zone.append(h('p', { class: 'aide luminosite' }, 'En caisse, montez la luminosité au maximum.'));
  return zone;
}

async function associerLieu(carte, lieux) {
  message('Recherche de votre position…', 2500);
  let p;
  try {
    p = await relever(true);
  } catch (e) {
    message(e.message, 5000);
    return;
  }
  positionConnue(p);
  if (p.precision > 150 && !(await confirmer('Position imprécise', `Votre position n'est connue qu'à ${Math.round(p.precision)} m près. Associer ce lieu quand même ?`, 'Associer'))) return;
  const proche = lieux.find((l) => distance(l.latitude, l.longitude, p.latitude, p.longitude) < 100);
  if (proche && !(await confirmer('Lieu déjà associé', `Un lieu de cette carte${proche.libelle ? ` (« ${proche.libelle} »)` : ''} est déjà à moins de 100 m. En ajouter un autre ?`, 'Ajouter'))) return;
  const commune = await localite(p.latitude, p.longitude);
  const nom = await demanderTexte('Nom du lieu', commune || '', { aide: 'Par exemple « Galerie Carrefour Labège ». Facultatif.' });
  if (nom === null) return;
  await base.ajouterLieu({ carteId: carte.id, latitude: p.latitude, longitude: p.longitude, rayon: 150, libelle: nom || null });
  message(`Lieu associé (précision ${Math.round(p.precision)} m).`);
}

export async function ecranFiche(id) {
  const main = h('main', { class: 'fiche' });
  const titre = h('h1', {});
  const boutonMenu = boutonIcone('menu', 'Menu', () => {});
  const element = h('div', { class: 'ecran' },
    h('header', { class: 'barre' }, boutonIcone('retour', 'Retour', () => { location.hash = '#/'; }), titre, boutonMenu),
    main);
  let commentaireVisible = false;

  async function dessinerFiche() {
    const carte = await base.carte(id);
    if (!carte) { location.hash = '#/'; return; }
    const lieux = await base.lieuxDe(id);
    titre.textContent = carte.nom;
    boutonMenu.onclick = () => menu(boutonMenu, [
      { texte: 'Modifier l\'image', action: () => { location.hash = `#/carte/${id}/image`; } },
      { texte: 'Modifier le code-barres', action: () => { location.hash = `#/carte/${id}/code`; } },
      { texte: 'Renommer la carte', action: async () => { const n = await demanderTexte('Nom de la carte', carte.nom); if (n) base.modifierCarte(id, { nom: n }); } },
      { texte: 'Chercher le logo', action: async () => {
        const blob = await choisirLogo(carte.nom);
        if (!blob) return;
        const chemin = await base.enregistrerImage('recto', blob);
        await base.supprimerImage(carte.recto);
        await base.modifierCarte(id, { recto: chemin });
      } },
      { texte: 'Supprimer la carte', danger: true, action: async () => {
        if (await confirmer('Supprimer la carte ?', `« ${carte.nom} », ses images et ses lieux seront effacés.`, 'Supprimer', true)) {
          await base.supprimerCarte(id);
          location.hash = '#/';
        }
      } },
    ]);

    // Commentaire
    const commentaire = h('section', { class: 'bloc' });
    if (carte.commentaire) {
      commentaire.append(h('button', { class: 'texte', onclick: () => { commentaireVisible = !commentaireVisible; dessinerFiche(); } }, commentaireVisible ? 'Masquer le commentaire' : 'Afficher le commentaire'));
      if (commentaireVisible) {
        commentaire.append(h('p', { class: 'commentaire' }, carte.commentaire), h('div', { class: 'rangee' },
          h('button', { class: 'texte', onclick: async () => { const t = await demanderTexte('Commentaire', carte.commentaire, { multiligne: true }); if (t !== null) base.modifierCarte(id, { commentaire: t || null }); } }, 'Modifier'),
          h('button', { class: 'texte danger', onclick: async () => { if (await confirmer('Supprimer le commentaire ?', 'Le commentaire de cette carte sera effacé.', 'Supprimer', true)) base.modifierCarte(id, { commentaire: null }); } }, 'Supprimer')));
      }
    } else {
      commentaire.append(h('button', { class: 'texte', onclick: async () => { const t = await demanderTexte('Commentaire', '', { multiligne: true }); if (t) { commentaireVisible = true; base.modifierCarte(id, { commentaire: t }); } } }, 'Ajouter un commentaire'));
    }

    const favori = h('button', { class: 'tonal', onclick: () => base.modifierCarte(id, { favori: !carte.favori }) },
      icone(carte.favori ? 'coeur' : 'coeurVide', 20), carte.favori ? 'Retirer des favoris' : 'Ajouter aux favoris');
    const associer = h('button', { class: 'tonal', onclick: () => associerLieu(carte, lieux) }, icone('lieu', 20), 'Associer ce lieu');

    // Magasins proches (hors ceux déjà associés comme lieux)
    const magasins = (etat.magasins.get(id) || [])
      .filter((m) => !lieux.some((l) => distance(l.latitude, l.longitude, m.latitude, m.longitude) < 100)).slice(0, 5);
    const blocMagasins = magasins.length ? h('section', { class: 'bloc' }, h('h2', {}, 'Magasins proches'), h('ul', { class: 'liste' },
      magasins.map((m) => h('li', {},
        h('a', { class: 'ligne', href: lienCarte(m.latitude, m.longitude, m.nom), target: '_blank', rel: 'noopener' },
          icone('caddie', 20),
          h('span', { class: 'texte-ligne' }, h('strong', {}, m.nom), h('small', {}, m.adresse || 'Adresse inconnue')),
          h('span', { class: 'distance' }, distanceLisible(m.distance))),
        boutonIcone('plus', 'Enregistrer comme lieu associé', async () => {
          await base.ajouterLieu({ carteId: id, latitude: m.latitude, longitude: m.longitude, rayon: 150, libelle: m.nom });
          message(`« ${m.nom} » ajouté aux lieux associés.`);
        }))))) : null;

    const blocLieux = lieux.length ? h('section', { class: 'bloc' }, h('h2', {}, 'Lieux associés'), h('ul', { class: 'liste' },
      lieux.map((l) => h('li', {},
        h('button', { class: 'ligne', onclick: async () => { const n = await demanderTexte('Nom du lieu', l.libelle || ''); if (n !== null) base.modifierLieu(l.id, { libelle: n || null }); } },
          icone('lieu', 20),
          h('span', { class: 'texte-ligne' }, h('strong', {}, l.libelle || 'Lieu sans nom'), h('small', {}, `${l.latitude.toFixed(4)}, ${l.longitude.toFixed(4)} — rayon ${l.rayon} m`))),
        boutonIcone('corbeille', 'Supprimer ce lieu', async () => { if (await confirmer('Supprimer ce lieu ?', l.libelle || 'Ce lieu ne fera plus remonter la carte.', 'Supprimer', true)) base.supprimerLieu(l.id); }))))) : null;

    remplir(main, await zoneCode(carte), h('div', { class: 'rangee actions-fiche' }, favori, associer), commentaire, blocMagasins, blocLieux);
  }

  await dessinerFiche();
  const arretLumiere = garderEcranAllume();
  const d1 = base.surChangement(dessinerFiche);
  const d2 = surEtat(dessinerFiche);
  return { element, nettoyer: () => { arretLumiere(); d1(); d2(); } };
}
