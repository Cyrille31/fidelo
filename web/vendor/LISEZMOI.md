# Bibliothèques embarquées dans la version web

Recopiées telles quelles depuis npm, sans outil de compilation. Chacune est
servie par l'application elle-même (jamais par un site tiers) et gardée hors ligne.

| Bibliothèque | Version | Licence | Fichiers | Pourquoi |
|---|---|---|---|---|
| [zxing-wasm](https://github.com/Sec-ant/zxing-wasm) (zxing-cpp + zint) | 3.1.9 | MIT (zxing-cpp : Apache 2.0, zint : BSD) | `zxing-wasm/zxing-full.js`, `zxing-wasm/zxing_full.wasm` | lire et dessiner les onze formats de codes ; Safari ne sait pas lire les codes-barres par lui-même |
| [fflate](https://github.com/101arrowz/fflate) | 0.8.2 | MIT | `fflate/fflate.js` | lire et écrire les sauvegardes `.zip`, compatibles avec Android |

Mise à jour : `npm pack zxing-wasm@<version>` puis recopier `dist/iife/full/index.js`
(renommé `zxing-full.js`) et `dist/full/zxing_full.wasm` ; `npm pack fflate@<version>`
puis recopier `umd/index.js` (renommé `fflate.js`).
