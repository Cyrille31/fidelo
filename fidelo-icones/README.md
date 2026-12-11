# Fidélo — jeu d'icônes

Marque CGExcel — Cyrille Gindre — © 2026

## Couleurs

| Rôle | Valeur |
|---|---|
| Rouge Fidélo (fond) | `#BE123C` |
| Blanc (cœur) | `#FFFFFF` |

## Contenu

| Fichier | Usage |
|---|---|
| `fidelo-icon.svg` | dessin maître, 512 × 512, fond compris |
| `fidelo-mark.svg` | cœur seul, fond transparent (bandeaux, écran « À propos ») |
| `mipmap-*/ic_launcher.png` | icône classique |
| `mipmap-*/ic_launcher_round.png` | icône ronde |
| `mipmap-*/ic_launcher_foreground.png` | avant-plan de l'icône adaptative |
| `play-store-512.png` | fiche Play Store |

Les cinq dossiers `mipmap-*` se recopient tels quels dans `app/src/main/res/`.

## Icône adaptative

L'arrière-plan est une couleur unie, pas une image. Déclarer dans
`res/values/ic_launcher_background.xml` :

```xml
<color name="ic_launcher_background">#BE123C</color>
```

puis dans `res/mipmap-anydpi-v26/ic_launcher.xml` et `ic_launcher_round.xml` :

```xml
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
```

Le cœur occupe la zone de sécurité centrale de 66 dp : il reste entier quel que
soit le masque appliqué par le lanceur, rond, carré ou en goutte.

## Licence

Licence MIT + « BAL 1.0 — Bonne Action License ».

En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
c'est vous qui voyez.
