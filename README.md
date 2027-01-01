# Fidélo

Application de cartes de fidélité : sobre, sans compte, sans publicité. Elle propose d'emblée la carte du magasin où vous vous trouvez.
Elle existe en application Android (APK) et en **version web installable**
pour iPhone (voir plus bas).

Marque **CGExcel** — auteur **Cyrille Gindre** — © 2026.

## Récupérer et installer l'APK

### Première installation

1. Depuis le téléphone, ouvrez la page
   [Releases du dépôt](https://github.com/Cyrille31/fidelo/releases/latest)
   (aucun compte GitHub nécessaire).
2. Touchez le fichier `fidelo-<version>-debug.apk` pour le télécharger.
3. Ouvrez-le : Android demande d'autoriser l'installation d'applications de
   cette source (le navigateur). Acceptez pour cette fois.

L'APK est aussi disponible comme artefact dans l'onglet **Actions** du dépôt
(il faut alors être connecté à GitHub, et le fichier est dans un `.zip`).

### Mises à jour

Fidélo vérifie au plus une fois par jour, à l'ouverture, si une nouvelle version
est publiée (ou à la demande : menu ⋮ → « Rechercher une mise à jour »). Il
affiche alors les nouveautés et propose **Installer** : l'APK est téléchargé
puis confié à l'installateur d'Android. La première fois, Android demande
d'autoriser Fidélo à « installer des applications inconnues » ; un bouton mène
au bon réglage.

Les mises à jour s'installent **par-dessus** la version précédente sans perdre
vos cartes : tous les APK sont signés avec la même clé (`app/debug.keystore`).

### Publication (pour le développeur)

À chaque envoi sur `main`, le workflow GitHub Actions compile l'APK et le publie
comme Release `v<version>`, avec la liste des commits depuis la version
précédente. Pour qu'une modification soit proposée aux téléphones, il faut donc
augmenter `versionName` (et `versionCode`) dans `app/build.gradle.kts`.

## Ce que fait l'application (version 0.9.1)

- Grille des cartes avec l'image du recto, sur 2, 3 ou 4 colonnes au choix
  (menu ⋮), une de plus en paysage. À chaque ouverture, Fidélo relève une fois la position et classe :
  1. **à proximité** : les cartes dont un lieu associé contient la position
     (plusieurs dans une galerie marchande), puis celles dont un **magasin de
     l'enseigne** est à moins d'un kilomètre d'après OpenStreetMap (« magasin à
     450 m »), de la plus proche à la plus lointaine ;
  2. **favoris** ;
  3. toutes les autres, par **ordre alphabétique**.
  Sans position (refusée ou indisponible), on passe directement aux favoris.
  Une carte d'un magasin proche figure aussi dans son groupe, encadrée de
  rouge avec sa distance, et un bref message en haut de l'écran signale les
  magasins trouvés.
- Fiche d'une carte : le code-barres est **régénéré** (jamais une photo), en
  noir sur blanc pur, luminosité au maximum et rotation de l'écran bloquée
  pendant l'affichage. Dessous : le
  commentaire (à afficher, modifier, supprimer), le bouton favori, et
  **« Associer ce lieu »**, qui enregistre la position courante (rayon 150 m)
  et prévient si un lieu très proche existe déjà ; son nom est aussitôt
  proposé, pré-rempli avec la localité (ville, village). Les lieux associés sont
  listés, nommables et supprimables. Au-dessus, **« Magasins proches »** liste
  les magasins de l'enseigne trouvés autour de vous (OpenStreetMap) avec leur
  adresse et leur distance : toucher l'un d'eux l'ouvre dans l'application de
  cartes, « + » l'enregistre comme lieu associé. Un code au contenu long
  (QR Code…) peut afficher ce contenu pour le comparer à la carte. Le menu ⋮ permet de chercher le logo de
  l'enseigne après coup.
- Création d'une carte en quatre temps :
  1. **code-barres** : scan par la caméra, depuis la carte ou depuis l'écran
     d'un autre téléphone, ou lecture dans une **image** (bouton « Image… » :
     au choix Google Photos, Galerie…). Le code lu est régénéré puis relu pour s'assurer
     qu'il est identique ; à défaut, saisie manuelle du numéro et du format, et
     en dernier recours photo du code (qualité moindre, signalée) ;
  2. **recto** : photo cadrée de la carte, ou image choisie dans la galerie
     ou Google Photos (bouton « Galerie… ») pour les cartes sans support physique ;
  3. **nom** de l'enseigne ; sans photo du recto, Fidélo propose alors le
     **logos** de l'enseigne trouvés sur Internet (Wikidata et Wikimedia
     Commons, jusqu'à huit propositions) ; si aucun ne convient, « Chercher sur
     Google Images » ouvre le navigateur : appui long sur le logo, « Télécharger
     l'image », puis « Choisir l'image téléchargée » dans Fidélo ;
  4. **commentaire** facultatif, sous un **aperçu de la carte** : « Recadrer… »
     (enregistre puis ouvre la retouche), « Changer d'image » ou « Chercher un
     logo sur Internet ».
- Formats : EAN-13, EAN-8, UPC-A, UPC-E, Code 128, Code 39, ITF, QR Code,
  Data Matrix, PDF417, Aztec.
  Un UPC-A scanné est rangé en EAN-13 (le même code, précédé d'un 0), comme
  il est imprimé en Europe. Le numéro affiché sous le code est découpé par
  groupes de 3 chiffres pour se lire facilement.
- **Saisie manuelle** : le format est choisi automatiquement d'après le numéro
  tapé (13 chiffres → EAN-13 ; 12 ou 8 chiffres avec une clé de contrôle juste
  → UPC-A ou EAN-8 ; autre numéro → Code 128). Le menu « Format » permet
  d'en imposer un autre, ou de revenir à « Automatique ».

- **Recherche** par nom (loupe de l'écran principal), sans tenir compte des
  accents ni des majuscules.
- **Image d'une carte** (menu ⋮ de la fiche → « Modifier l'image ») :
  pivoter d'un quart de tour, redresser (± 20°), recadrer au doigt (au format
  carte ou libre). Pour effacer une partie, utiliser un tampon ou ajouter du
  texte : « Ouvrir dans un éditeur » confie l'image à un éditeur du téléphone
  (Galerie, Google Photos, Snapseed…) ; s'il enregistre une copie, « Remplacer
  par une image… » la récupère. L'image peut aussi être retirée.
- **Renommer** une carte (menu ⋮ de la fiche).
- **Modifier le code-barres** d'une carte (menu ⋮ de la fiche) : corriger le
  numéro ou le format (pré-remplis), scanner à nouveau, ou en dernier recours
  garder une photo du code.
- Écran **« À propos »** (menu ⋮ de l'écran principal) : version, licence,
  confidentialité, sources, recherche de mise à jour.
- **Sauvegarde** (menu ⋮ de l'écran principal) :
  - « Exporter une sauvegarde » écrit un fichier `fidelo-sauvegarde-AAAA-MM-JJ.zip`
    à l'endroit de votre choix (téléphone, Google Drive…). Il contient
    `fidelo.json` (cartes, commentaires, favoris, lieux, en texte lisible) et
    le dossier `images/` ;
  - « Importer une sauvegarde » relit un tel fichier et propose :
    **Fusionner** (les cartes s'ajoutent ; une carte déjà présente, même
    numéro et même format, est gardée telle quelle et reçoit seulement ses
    lieux manquants) ou **Remplacer** (tout est effacé puis restauré, après
    confirmation).


### Conseils de scan

- Sur l'écran d'un autre téléphone, des reflets ou des rayures (moiré) peuvent
  gêner : baissez un peu la luminosité de cet écran, inclinez-le légèrement,
  reculez ou rapprochez-vous. La lecture est continue, il suffit de bouger.
- Bouton « Lampe » pour les cartes physiques dans la pénombre.

## Version web pour iPhone (version 0.1.0)

Adresse : **https://cyrille31.github.io/fidelo/**

### Installer sur l'iPhone

1. Ouvrez l'adresse dans **Safari**.
2. Touchez **Partager**, puis **« Sur l'écran d'accueil »**.
3. Fidélo apparaît avec son icône et s'ouvre comme une application, hors ligne.

Pour passer vos cartes d'Android à l'iPhone : exportez une sauvegarde dans
l'application Android, envoyez le `.zip` sur l'iPhone (iCloud Drive, mail…),
puis menu ⋮ › « Importer une sauvegarde ». Le format est le même dans les deux sens.

### Ce qu'elle fait

Comme l'application Android : grille (« À proximité », favoris, ordre
alphabétique, 2 à 4 colonnes), recherche, fiche avec le code redessiné noir sur
blanc et le numéro par groupes de 3, scan par la caméra (contrôle par
régénération), lecture dans une image, saisie avec format automatique, photo du
code en dernier recours, recto (photo ou photothèque) avec recadrage, logos
(Wikidata, Commons, Google Images), commentaire, favoris, lieux avec nom de
commune proposé, magasins proches (OpenStreetMap), sauvegarde `.zip`.

En plus : un **QR code scanné est redessiné à l'identique** (même niveau de
correction, même taille de grille, même masque), car le lecteur web donne ces
réglages. Ils sont gardés dans la sauvegarde (champ `reglages`, ignoré par Android).

### Limites par rapport à Android

- **Luminosité** : Safari ne permet pas de la forcer ; montez-la à la main en
  caisse. L'écran reste allumé sur la fiche (iOS 16.4 et plus récents).
- **Rotation** : elle ne peut pas être bloquée sur la fiche.
- **Lampe** : proposée seulement si le navigateur la permet (pas sur iPhone).
- **Retouche poussée** : « Envoyer l'image dans Photos… », retouche avec
  l'éditeur de Photos, puis « Remplacer par une image… ».
- **Mises à jour** : automatiques ; un bandeau « Mettre à jour » apparaît
  quand une nouvelle version est publiée.
- **Sauvegardes** : les données restent dans Safari, sur le téléphone. Exportez
  une sauvegarde de temps en temps.

### Publication (pour le développeur)

Le workflow `.github/workflows/pages.yml` publie le dossier `web/` sur GitHub
Pages à chaque push sur `main` qui le modifie. Réglage à faire une seule fois :
**Settings › Pages › Source : « GitHub Actions »**. Le numéro de version est
dans `web/js/version.js` et `web/sw.js` (changer ce dernier déclenche la mise à
jour sur les téléphones).

## Confidentialité

Pas de compte, pas de publicité, pas de serveur. Internet ne sert qu'à deux
choses : chercher le logo d'une enseigne sur Wikidata et Wikimedia Commons (la base de
connaissances et la photothèque de Wikipédia), et vérifier sur GitHub s'il
existe une nouvelle version de Fidélo. Seul le nom de l'enseigne est envoyé
(le bouton « Chercher sur Google Images » ouvre votre navigateur, pas Fidélo) ; vos numéros de carte, photos et commentaires ne quittent jamais le
téléphone. La caméra n'est demandée qu'au moment du scan.

La position n'est demandée que « pendant l'utilisation de l'application » :
un seul relevé à l'ouverture, et un autre quand vous associez un lieu. Aucun
suivi en arrière-plan, aucun service, aucune notification. La position n'est
envoyée qu'à un seul moment : quand vous associez un lieu, ses coordonnées
sont transmises au service de géocodage du téléphone (celui de Google sur la
plupart des appareils) pour retrouver le nom de la localité.

Pour trouver les magasins proches de vos enseignes, Fidélo envoie à
OpenStreetMap (service public Overpass) la position arrondie à 100 m environ et
les noms de vos enseignes, à l'ouverture de l'application ; au plus une fois
toutes les 10 minutes, sauf déplacement de plus de 300 m.

Version web : mêmes envois, à une différence près. Le nom de la commune d'un
lieu est demandé à OpenStreetMap (service Nominatim) plutôt qu'à Google. Les
données restent dans le navigateur du téléphone (Safari), sans serveur.

## Organisation du code

| Dossier | Rôle |
|---|---|
| `app/src/main/java/com/cgexcel/fidelo/data` | base Room : tables `cartes` et `lieux` |
| `app/src/main/java/com/cgexcel/fidelo/barcode` | formats, génération (ZXing), lecture (ML Kit) |
| `app/src/main/java/com/cgexcel/fidelo/backup` | export et import de la sauvegarde `.zip` |
| `app/src/main/java/com/cgexcel/fidelo/location` | relevé ponctuel de la position |
| `app/src/main/java/com/cgexcel/fidelo/reseau` | recherche de logos (Wikidata, Commons), magasins proches (OpenStreetMap), mises à jour (GitHub) |
| `app/src/main/java/com/cgexcel/fidelo/ui` | écrans Compose : grille, fiche, création, caméra |
| `app/src/main/res` | icônes, couleurs, textes |
| `gradle/libs.versions.toml` | versions des bibliothèques, chacune justifiée |
| `.github/workflows/build.yml` | compilation automatique de l'APK |
| `fidelo-icones` | sources des icônes (SVG, image Play Store) |
| `web` | version web installable (iPhone) : `index.html`, `js/` (un module par sujet), `css/`, `sw.js` (hors ligne) |
| `web/vendor` | bibliothèques embarquées, voir `web/vendor/LISEZMOI.md` |
| `.github/workflows/pages.yml` | publication de la version web sur GitHub Pages |

## Licence

Licence MIT — © 2026 Cyrille Gindre — accompagnée de « BAL 1.0 — Bonne Action
License ». Voir le fichier [LICENSE](LICENSE).

En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
c'est vous qui voyez.
