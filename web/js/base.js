/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Base de données locale (IndexedDB, intégrée au navigateur). Rien ne quitte
 * le téléphone. Trois tables :
 * - cartes : { id, nom, valeur, format, recto, photoCode, commentaire, favori, dateCreation, reglages }
 * - lieux  : { id, carteId, latitude, longitude, rayon, libelle }
 * - images : les images elles-mêmes, rangées sous leur chemin (« images/recto_….jpg »)
 * Les noms des champs sont ceux des sauvegardes .zip de l'application Android.
 */

const NOM = 'fidelo';
const VERSION_BASE = 1;

let ouverture = null;

function base() {
  ouverture ??= new Promise((ok, echec) => {
    const r = indexedDB.open(NOM, VERSION_BASE);
    r.onupgradeneeded = () => {
      const db = r.result;
      db.createObjectStore('cartes', { keyPath: 'id', autoIncrement: true });
      db.createObjectStore('lieux', { keyPath: 'id', autoIncrement: true }).createIndex('carteId', 'carteId');
      db.createObjectStore('images');
    };
    r.onsuccess = () => ok(r.result);
    r.onerror = () => echec(r.error);
  });
  return ouverture;
}

/** Exécute `travail(tables)` dans une transaction ; tout ou rien. */
async function transaction(noms, mode, travail) {
  const db = await base();
  return new Promise((ok, echec) => {
    const t = db.transaction(noms, mode);
    const tables = Object.fromEntries(noms.map((n) => [n, t.objectStore(n)]));
    let resultat;
    Promise.resolve(travail(tables)).then((v) => { resultat = v; }, (e) => { t.abort(); echec(e); });
    t.oncomplete = () => ok(resultat);
    t.onerror = () => echec(t.error);
    t.onabort = () => echec(t.error || new Error('Transaction annulée'));
  });
}

const attendre = (r) => new Promise((ok, echec) => { r.onsuccess = () => ok(r.result); r.onerror = () => echec(r.error); });

// --- Écoute des changements : les écrans se redessinent quand la base change.
const ecouteurs = new Set();
export function surChangement(f) { ecouteurs.add(f); return () => ecouteurs.delete(f); }
function changement() { ecouteurs.forEach((f) => f()); }

// --- Cartes ----------------------------------------------------------------

export const cartes = () => transaction(['cartes'], 'readonly', ({ cartes: c }) => attendre(c.getAll()));
export const carte = (id) => transaction(['cartes'], 'readonly', ({ cartes: c }) => attendre(c.get(id)));

export async function ajouterCarte(c, lieux = []) {
  const id = await transaction(['cartes', 'lieux'], 'readwrite', async (t) => {
    const nouvel = await attendre(t.cartes.add({ favori: false, dateCreation: Date.now(), ...c }));
    for (const l of lieux) await attendre(t.lieux.add({ rayon: 150, libelle: null, ...l, carteId: nouvel }));
    return nouvel;
  });
  changement();
  return id;
}

export async function modifierCarte(id, changements) {
  await transaction(['cartes'], 'readwrite', async ({ cartes: c }) => {
    const actuelle = await attendre(c.get(id));
    if (actuelle) await attendre(c.put({ ...actuelle, ...changements, id }));
  });
  changement();
}

/** Supprime la carte, ses lieux et ses images. */
export async function supprimerCarte(id) {
  await transaction(['cartes', 'lieux', 'images'], 'readwrite', async (t) => {
    const c = await attendre(t.cartes.get(id));
    if (!c) return;
    for (const chemin of [c.recto, c.photoCode]) if (chemin) await attendre(t.images.delete(chemin));
    const ids = await attendre(t.lieux.index('carteId').getAllKeys(id));
    for (const l of ids) await attendre(t.lieux.delete(l));
    await attendre(t.cartes.delete(id));
  });
  changement();
}

// --- Lieux -----------------------------------------------------------------

export const lieux = () => transaction(['lieux'], 'readonly', ({ lieux: l }) => attendre(l.getAll()));
export const lieuxDe = (carteId) => transaction(['lieux'], 'readonly', ({ lieux: l }) => attendre(l.index('carteId').getAll(carteId)));

export async function ajouterLieu(lieu) {
  const id = await transaction(['lieux'], 'readwrite', ({ lieux: l }) => attendre(l.add({ rayon: 150, libelle: null, ...lieu })));
  changement();
  return id;
}

export async function modifierLieu(id, changements) {
  await transaction(['lieux'], 'readwrite', async ({ lieux: l }) => {
    const actuel = await attendre(l.get(id));
    if (actuel) await attendre(l.put({ ...actuel, ...changements, id }));
  });
  changement();
}

export async function supprimerLieu(id) {
  await transaction(['lieux'], 'readwrite', ({ lieux: l }) => attendre(l.delete(id)));
  changement();
}

// --- Images ----------------------------------------------------------------

export const image = (chemin) => transaction(['images'], 'readonly', ({ images: i }) => attendre(i.get(chemin)));

/** Range une image et renvoie son chemin, par exemple « images/recto_1767268800000.jpg ». */
export async function enregistrerImage(prefixe, blob) {
  const extension = blob.type === 'image/png' ? 'png' : 'jpg';
  const chemin = `images/${prefixe}_${Date.now()}_${Math.floor(Math.random() * 1000)}.${extension}`;
  await transaction(['images'], 'readwrite', ({ images: i }) => attendre(i.put(blob, chemin)));
  return chemin;
}

export async function supprimerImage(chemin) {
  if (!chemin) return;
  await transaction(['images'], 'readwrite', ({ images: i }) => attendre(i.delete(chemin)));
}

// --- Sauvegardes -----------------------------------------------------------

/** Toutes les cartes avec leurs lieux, pour l'export. */
export async function tout() {
  const [c, l] = await Promise.all([cartes(), lieux()]);
  return c.map((carte) => ({ carte, lieux: l.filter((x) => x.carteId === carte.id) }));
}

/**
 * Remplace tout le contenu, en une seule transaction : si quelque chose
 * échoue, les cartes actuelles restent intactes.
 * @param liste [{ carte, lieux, images: { chemin: Blob } }]
 */
export async function remplacerTout(liste) {
  await transaction(['cartes', 'lieux', 'images'], 'readwrite', async (t) => {
    await attendre(t.cartes.clear());
    await attendre(t.lieux.clear());
    await attendre(t.images.clear());
    for (const e of liste) {
      for (const [chemin, blob] of Object.entries(e.images)) await attendre(t.images.put(blob, chemin));
      const { id, ...sansId } = e.carte;
      const nouvel = await attendre(t.cartes.add(sansId));
      for (const { id: _, ...l } of e.lieux) await attendre(t.lieux.add({ ...l, carteId: nouvel }));
    }
  });
  changement();
}

/** Ajoute une carte importée avec ses images. */
export async function ajouterImportee(e) {
  await transaction(['cartes', 'lieux', 'images'], 'readwrite', async (t) => {
    for (const [chemin, blob] of Object.entries(e.images)) await attendre(t.images.put(blob, chemin));
    const { id, ...sansId } = e.carte;
    const nouvel = await attendre(t.cartes.add(sansId));
    for (const { id: _, ...l } of e.lieux) await attendre(t.lieux.add({ ...l, carteId: nouvel }));
  });
  changement();
}

/** Demande au navigateur de ne jamais effacer ces données de lui-même. */
export async function demanderPersistance() {
  try { return (await navigator.storage?.persist?.()) ?? false; } catch { return false; }
}
