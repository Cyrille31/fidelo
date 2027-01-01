/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/** Étapes réutilisables : scan par la caméra et saisie du numéro. */
import { demarrerScan } from './scan.js';
import { lire, dessiner, verifierAllerRetour } from './codes.js';
import { FORMATS, deviner, verifier, normaliser, canonique } from './formats.js';
import { reduire } from './images.js';
import { h, choisirImage, message } from './ui.js';

const ALERTE_RELECTURE = 'Le code lu ne se régénère pas à l\'identique : vérifiez le numéro et le format avant de continuer.';

/**
 * Contrôle un code lu (caméra ou image) : régénéré puis relu, il doit
 * redonner la même valeur. Appelle onBon(code) ou onDouteux(code, alerte).
 */
async function controler(code, onBon, onDouteux) {
  if (await verifierAllerRetour(code.valeur, code.format, code.reglages)) onBon(code);
  else onDouteux(code, ALERTE_RELECTURE);
}

/** Lit le code dans une image choisie (photothèque, capture d'écran…). */
async function depuisImage(onBon, onDouteux) {
  const f = await choisirImage();
  if (!f) return;
  message('Lecture de l\'image…', 2000);
  let code = null;
  try { code = await lire(await reduire(f, 2400)); } catch { code = null; }
  if (code) controler(code, onBon, onDouteux);
  else onDouteux(null, 'Aucun code-barres reconnu dans cette image. Saisissez le numéro, ou essayez une image plus nette.');
}

/**
 * Étape « scan » : caméra en continu, avec lampe, image et saisie manuelle.
 * @returns {{ element, nettoyer }}
 */
export function etapeScan({ onBon, onDouteux, onManuel }) {
  const video = h('video', { class: 'video', playsinline: true, muted: true, autoplay: true });
  const patience = h('p', { class: 'patience', hidden: true }, 'La lecture ne vient pas ? Rapprochez-vous, bougez doucement, choisissez une image ou saisissez le numéro.');
  const boutons = h('div', { class: 'rangee' });
  const element = h('div', { class: 'scan' },
    video,
    h('div', { class: 'visee' }),
    h('div', { class: 'consigne' },
      h('strong', {}, 'Visez le code-barres.'),
      h('span', {}, 'Sur l\'écran d\'un autre téléphone : baissez un peu sa luminosité, inclinez-le ou reculez si des reflets ou des rayures apparaissent.')),
    h('div', { class: 'actions-scan' }, patience, boutons));
  let scan = null;
  let fini = false;
  const minuteur = setTimeout(() => { patience.hidden = false; }, 12000);
  const image = h('button', { class: 'tonal', onclick: () => depuisImage(onBon, onDouteux) }, 'Image…');
  const manuel = h('button', { class: 'principal', onclick: onManuel }, 'Saisie manuelle');
  boutons.append(image, manuel);

  demarrerScan(video, (code) => { fini = true; controler(code, onBon, onDouteux); }).then((s) => {
    scan = s;
    if (fini) return;
    if (s.lampe) {
      let allumee = false;
      const lampe = h('button', { class: 'tonal', onclick: async () => { allumee = !allumee; await s.lampe(allumee).catch(() => {}); lampe.textContent = allumee ? 'Éteindre' : 'Lampe'; } }, 'Lampe');
      boutons.prepend(lampe);
    }
  }).catch((e) => {
    element.classList.add('sans-camera');
    element.replaceChildren(h('div', { class: 'sans-camera' },
      h('p', {}, e.name === 'NotAllowedError'
        ? 'Fidélo n\'a pas accès à la caméra. Autorisez-la dans Réglages › Safari › Caméra (ou Réglages › Fidélo), ou continuez sans.'
        : 'Caméra indisponible sur cet appareil.'),
      h('div', { class: 'rangee' }, image, manuel)));
  });

  return { element, nettoyer: () => { clearTimeout(minuteur); scan?.arreter(); } };
}

/**
 * Étape « saisie » : numéro, format deviné au fil de la frappe (ou imposé),
 * aperçu en direct, et en dernier recours photo du code.
 */
export function etapeSaisie({ valeur = '', format = null, alerte = null, bouton = 'Continuer', onValider, onPhoto }) {
  let auto = !format;
  let formatChoisi = format;
  const champ = h('input', { type: 'text', value: valeur, autocomplete: 'off', autocapitalize: 'characters', spellcheck: 'false', placeholder: 'Numéro de la carte' });
  const choix = h('select', { 'aria-label': 'Format' },
    h('option', { value: '' }, 'Automatique (d\'après le numéro)'),
    Object.entries(FORMATS).map(([k, f]) => h('option', { value: k }, f.libelle)));
  choix.value = auto ? '' : format;
  const info = h('p', { class: 'aide' });
  const erreur = h('p', { class: 'erreur', role: 'alert' });
  const apercu = h('div', { class: 'apercu-code' });
  const valider = h('button', { class: 'principal' }, bouton);
  let jeton = 0;

  function formatCourant() {
    return auto ? deviner(champ.value) : formatChoisi;
  }

  async function actualiser() {
    const f = formatCourant();
    const v = normaliser(champ.value);
    champ.inputMode = !auto && FORMATS[f]?.numerique ? 'numeric' : 'text';
    info.textContent = f
      ? `${auto ? 'Format proposé' : 'Format'} : ${FORMATS[f].libelle}${f === 'UPC_A' && v.length === 12 ? ' (rangé en EAN-13 avec un 0 devant)' : ''} — ${FORMATS[f].aide}.`
      : 'Tapez le numéro tel qu\'il est imprimé ; les espaces sont retirés.';
    const probleme = v ? verifier(v, f) : null;
    erreur.textContent = probleme || '';
    valider.disabled = !v || !!probleme;
    const n = ++jeton;
    if (!v || probleme) { apercu.replaceChildren(); return; }
    try {
      const svg = await dessiner(v, f);
      if (n === jeton) { apercu.innerHTML = svg; apercu.className = `apercu-code ${FORMATS[f].carre ? 'carre' : 'lineaire'}`; }
    } catch {
      if (n === jeton) { apercu.replaceChildren(); erreur.textContent = `Numéro incompatible avec le format ${FORMATS[f].libelle}.`; valider.disabled = true; }
    }
  }

  champ.addEventListener('input', actualiser);
  choix.addEventListener('change', () => { auto = !choix.value; formatChoisi = choix.value || null; actualiser(); });
  valider.addEventListener('click', () => {
    const [v, f] = canonique(normaliser(champ.value), formatCourant());
    onValider(v, f);
  });

  const element = h('div', { class: 'saisie' },
    alerte ? h('p', { class: 'alerte' }, alerte) : null,
    h('label', {}, 'Numéro', champ),
    h('label', {}, 'Format', choix),
    info, erreur, apercu,
    valider,
    onPhoto ? h('button', { class: 'texte', onclick: async () => { const f = await choisirImage({ camera: true }); if (f) onPhoto(await reduire(f)); } }, 'Garder une photo du code-barres (dernier recours)') : null);
  actualiser();
  setTimeout(() => champ.focus(), 100);
  return { element };
}
