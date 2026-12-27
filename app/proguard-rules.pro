# CGExcel — Fidélo — Cyrille Gindre — © 2026 — version 0.9.1
# Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
# En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
# action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
# c'est vous qui voyez.

# Règles de R8, l'outil qui réduit l'APK en retirant le code inutilisé.
#
# Les bibliothèques utilisées (Room, CameraX, ML Kit, ZXing, Compose) livrent
# leurs propres règles ; Fidélo n'utilise aucune réflexion. On garde seulement
# les noms de fichiers et numéros de ligne, pour que les rapports de plantage
# restent lisibles.
-keepattributes SourceFile,LineNumberTable
