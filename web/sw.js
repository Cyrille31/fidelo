/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Service worker : garde l'application entière dans le téléphone pour
 * qu'elle s'ouvre hors ligne. Changer VERSION publie une mise à jour.
 */
const VERSION = '0.1.0';
const CACHE = `fidelo-${VERSION}`;
const FICHIERS = [
  './', 'index.html', 'manifest.webmanifest', 'css/fidelo.css',
  'vendor/zxing-wasm/zxing-full.js', 'vendor/zxing-wasm/zxing_full.wasm', 'vendor/fflate/fflate.js',
  'icones/icone-192.png', 'icones/icone-512.png', 'icones/icone-masquable-512.png', 'icones/apple-touch-icon.png',
  ...['app', 'apropos', 'base', 'choixlogo', 'codes', 'creation', 'etapes', 'etat', 'fiche', 'formats', 'geo',
    'grille', 'image', 'images', 'logos', 'magasins', 'recadrage', 'sauvegarde', 'scan', 'tri', 'ui', 'version']
    .map((m) => `js/${m}.js`),
];

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(CACHE).then((c) => c.addAll(FICHIERS)));
});

self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys()
    .then((cles) => Promise.all(cles.filter((k) => k.startsWith('fidelo-') && k !== CACHE).map((k) => caches.delete(k))))
    .then(() => self.clients.claim()));
});

// L'utilisateur a touché « Mettre à jour » : la nouvelle version prend la main.
self.addEventListener('message', (e) => { if (e.data === 'activer') self.skipWaiting(); });

self.addEventListener('fetch', (e) => {
  const url = new URL(e.request.url);
  // Seuls les fichiers de l'application sont servis depuis le téléphone ;
  // les recherches (logos, magasins) vont sur Internet.
  if (e.request.method !== 'GET' || url.origin !== location.origin) return;
  e.respondWith(caches.match(e.request, { ignoreSearch: true }).then((r) => r || fetch(e.request)));
});
