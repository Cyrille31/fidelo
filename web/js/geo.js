/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Position du téléphone (seulement quand l'application est ouverte), distances
 * et nom de la commune.
 */

/** Distance en mètres entre deux points (formule de haversine). */
export function distance(lat1, lon1, lat2, lon2) {
  const r = 6371000;
  const rad = Math.PI / 180;
  const dLat = (lat2 - lat1) * rad;
  const dLon = (lon2 - lon1) * rad;
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(lat1 * rad) * Math.cos(lat2 * rad) * Math.sin(dLon / 2) ** 2;
  return 2 * r * Math.asin(Math.sqrt(a));
}

/**
 * Relève la position une fois.
 * @param precise vrai pour associer un lieu (on attend une bonne précision)
 * @returns {Promise<{latitude, longitude, precision}>}
 */
export function relever(precise = false) {
  return new Promise((ok, echec) => {
    if (!navigator.geolocation) { echec(new Error('Localisation indisponible sur cet appareil.')); return; }
    navigator.geolocation.getCurrentPosition(
      (p) => ok({ latitude: p.coords.latitude, longitude: p.coords.longitude, precision: p.coords.accuracy }),
      (e) => echec(new Error(e.code === 1
        ? 'Accès à la position refusé. Autorisez-le dans Réglages › Confidentialité › Service de localisation.'
        : 'Position introuvable pour le moment.')),
      { enableHighAccuracy: precise, timeout: precise ? 15000 : 10000, maximumAge: precise ? 0 : 60000 },
    );
  });
}

/**
 * Nom de la commune autour d'un point, d'après OpenStreetMap (service
 * Nominatim). Envoie seulement les coordonnées ; null sans connexion.
 */
export async function localite(latitude, longitude) {
  try {
    const url = `https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=14&accept-language=fr&lat=${latitude.toFixed(4)}&lon=${longitude.toFixed(4)}`;
    const r = await fetch(url, { signal: AbortSignal.timeout(8000) });
    if (!r.ok) return null;
    const a = (await r.json()).address || {};
    return a.village || a.town || a.city || a.municipality || a.suburb || null;
  } catch {
    return null;
  }
}

/** Lien qui ouvre un point dans l'application de cartes (Plans sur iPhone). */
export function lienCarte(latitude, longitude, nom) {
  const apple = /iPhone|iPad|Macintosh/.test(navigator.userAgent);
  const q = encodeURIComponent(nom || '');
  return apple
    ? `https://maps.apple.com/?ll=${latitude},${longitude}&q=${q || 'Lieu'}`
    : `https://www.google.com/maps/search/?api=1&query=${latitude},${longitude}`;
}
