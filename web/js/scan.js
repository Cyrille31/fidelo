/*
 * CGExcel — Fidélo (version web)
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

/**
 * Scan en continu par la caméra. Plutôt qu'une seule photo, on analyse
 * plusieurs images par seconde : un reflet qui gêne sur l'une disparaît
 * souvent sur la suivante. La même valeur doit être lue deux fois de suite.
 */
import { lire } from './codes.js';

/**
 * Démarre la caméra dans `video` et appelle `onLu(resultat)` une seule fois.
 * @returns {Promise<{arreter: () => void, lampe: ((allumee: boolean) => Promise<void>)|null}>}
 */
export async function demarrerScan(video, onLu) {
  const flux = await navigator.mediaDevices.getUserMedia({
    audio: false,
    video: { facingMode: { ideal: 'environment' }, width: { ideal: 1920 }, height: { ideal: 1080 } },
  });
  video.srcObject = flux;
  video.setAttribute('playsinline', '');
  video.muted = true;
  await video.play();

  const piste = flux.getVideoTracks()[0];
  const capacites = piste.getCapabilities?.() || {};
  const toile = document.createElement('canvas');
  const g = toile.getContext('2d', { willReadFrequently: true });
  let actif = true;
  let precedente = null;

  async function boucle() {
    while (actif) {
      if (video.readyState >= 2 && video.videoWidth) {
        // On analyse la bande centrale, là où se trouve le cadre de visée.
        const l = video.videoWidth;
        const hImg = video.videoHeight;
        const bande = Math.round(hImg * 0.6);
        const echelle = Math.min(1, 1280 / l);
        toile.width = Math.round(l * echelle);
        toile.height = Math.round(bande * echelle);
        g.drawImage(video, 0, (hImg - bande) / 2, l, bande, 0, 0, toile.width, toile.height);
        try {
          const r = await lire(g.getImageData(0, 0, toile.width, toile.height), true);
          if (r) {
            const cle = `${r.format}|${r.valeur}`;
            if (cle === precedente && actif) { actif = false; arreter(); onLu(r); return; }
            precedente = cle;
          }
        } catch { /* image illisible : on passe à la suivante */ }
      }
      await new Promise((ok) => setTimeout(ok, 60));
    }
  }

  function arreter() {
    actif = false;
    flux.getTracks().forEach((t) => t.stop());
    video.srcObject = null;
  }

  boucle();
  return {
    arreter,
    lampe: capacites.torch ? (allumee) => piste.applyConstraints({ advanced: [{ torch: allumee }] }) : null,
  };
}
