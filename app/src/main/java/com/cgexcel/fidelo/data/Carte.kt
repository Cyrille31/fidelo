/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.3.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Une carte de fidélité : une ligne de la table « cartes ».
 *
 * Le code-barres est stocké sous forme de valeur + format, jamais d'image :
 * il est régénéré à chaque affichage. Les images (recto, et en dernier recours
 * la photo du code) sont des fichiers du stockage privé ; seul leur chemin est ici.
 */
@Entity(tableName = "cartes")
data class Carte(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Nom de l'enseigne. */
    val nom: String,
    @ColumnInfo(name = "valeur_code")
    val valeurCode: String,
    /** Nom d'une constante de [com.cgexcel.fidelo.barcode.FormatCode], par exemple « EAN_13 ». */
    @ColumnInfo(name = "format_code")
    val formatCode: String,
    @ColumnInfo(name = "chemin_recto")
    val cheminRecto: String? = null,
    /** Photo du code-barres, conservée seulement si le décodage a échoué. */
    @ColumnInfo(name = "chemin_photo_code")
    val cheminPhotoCode: String? = null,
    val commentaire: String? = null,
    val favori: Boolean = false,
    /** Date de création, en millisecondes depuis le 1er janvier 1970. */
    @ColumnInfo(name = "date_creation")
    val dateCreation: Long = System.currentTimeMillis(),
) {
    companion object {
        /**
         * Valeur de [formatCode] d'une carte dont le code n'a pu être ni lu ni
         * saisi : seule sa photo ([cheminPhotoCode]) est alors affichée.
         */
        const val FORMAT_PHOTO = "PHOTO"
    }
}
