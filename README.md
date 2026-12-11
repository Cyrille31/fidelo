# Fidélo

Application Android de cartes de fidélité : sobre, sans compte, sans publicité,
sans réseau. Elle propose d'emblée la carte du magasin où vous vous trouvez.

Marque **CGExcel** — auteur **Cyrille Gindre** — © 2026.

## Récupérer et installer l'APK

L'application est compilée automatiquement par GitHub Actions à chaque envoi sur
la branche `main` ; il n'y a rien à installer sur votre ordinateur.

1. Sur la page du dépôt, ouvrez l'onglet **Actions**.
2. Cliquez sur la dernière exécution réussie (coche verte) de
   « Compilation de l'APK ».
3. En bas de la page, section **Artifacts**, téléchargez
   `fidelo-<version>-debug` (il faut être connecté à GitHub). C'est un `.zip`
   qui contient le fichier `fidelo-<version>-debug.apk`.
4. Copiez l'APK sur le téléphone (câble, Google Drive, courriel…) et ouvrez-le
   avec l'application « Fichiers ». Android demande d'autoriser l'installation
   d'applications de cette source : acceptez pour cette fois.

Les mises à jour s'installent **par-dessus** la version précédente sans perdre
vos cartes : tous les APK sont signés avec la même clé (`app/debug.keystore`).

## Ce que fait l'application (version 0.2.0)

- Grille des cartes, 2 ou 3 colonnes selon la largeur de l'écran ; favorites
  en tête, puis ordre alphabétique.
- Fiche d'une carte : le code-barres est **régénéré** (jamais une photo), en
  noir sur blanc pur, luminosité au maximum pendant l'affichage.
- Saisie manuelle d'une carte : nom, format, numéro (vérifié), commentaire.
- Formats : EAN-13, EAN-8, UPC-A, UPC-E, Code 128, Code 39, ITF, QR Code,
  Data Matrix, PDF417, Aztec.

À venir : scan par la caméra, photo du recto, favoris, commentaires, lieux et
tri géographique, sauvegarde `.zip`, écran « À propos ».

## Confidentialité

Aucune permission Internet : les données ne quittent jamais le téléphone. La
compilation échoue d'ailleurs si une permission réseau apparaît dans l'APK.

## Organisation du code

| Dossier | Rôle |
|---|---|
| `app/src/main/java/com/cgexcel/fidelo/data` | base Room : tables `cartes` et `lieux` |
| `app/src/main/java/com/cgexcel/fidelo/barcode` | formats et génération des codes (ZXing) |
| `app/src/main/java/com/cgexcel/fidelo/ui` | écrans Compose : grille, fiche, saisie |
| `app/src/main/res` | icônes, couleurs, textes |
| `gradle/libs.versions.toml` | versions des bibliothèques, chacune justifiée |
| `.github/workflows/build.yml` | compilation automatique de l'APK |
| `fidelo-icones` | sources des icônes (SVG, image Play Store) |

## Licence

Licence MIT — © 2026 Cyrille Gindre — accompagnée de « BAL 1.0 — Bonne Action
License ». Voir le fichier [LICENSE](LICENSE).

En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
c'est vous qui voyez.
