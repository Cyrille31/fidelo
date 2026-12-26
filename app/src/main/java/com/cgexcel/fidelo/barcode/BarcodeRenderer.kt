/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.8.2
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.barcode

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.google.zxing.datamatrix.encoder.SymbolShapeHint

/**
 * Fabrique l'image d'un code-barres à partir de sa valeur et de son format.
 *
 * ZXing calcule une matrice de modules noirs et blancs, agrandie d'un facteur
 * entier pour remplir la taille demandée : les barres restent parfaitement
 * nettes, ce qui compte pour les lecteurs des caisses.
 */
object BarcodeRenderer {

    /**
     * Génère le code sous forme d'image noir sur blanc pur.
     * Lève une exception si la valeur est incompatible avec le format.
     */
    fun bitmap(valeur: String, format: FormatCode, largeurPx: Int, hauteurPx: Int): Bitmap {
        val matrice = encoder(valeur, format, largeurPx, hauteurPx)
        val l = matrice.width
        val h = matrice.height
        val pixels = IntArray(l * h)
        for (y in 0 until h) {
            val decalage = y * l
            for (x in 0 until l) {
                pixels[decalage + x] = if (matrice[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, l, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Vérifie qu'une valeur peut être codée dans un format.
     * @return null si tout va bien, sinon un message d'erreur en français.
     */
    fun verifier(valeur: String, format: FormatCode): String? {
        if (valeur.isEmpty()) return "Le numéro est vide."
        if (format.numerique && !valeur.all { it in '0'..'9' }) {
            return "Le format ${format.libelle} n'accepte que des chiffres."
        }
        return try {
            encoder(valeur, format, 400, 200)
            null
        } catch (e: Exception) {
            "Numéro incompatible avec le format ${format.libelle} : attendu ${format.aide}."
        }
    }

    private fun encoder(valeur: String, format: FormatCode, largeur: Int, hauteur: Int): BitMatrix {
        val indications = mutableMapOf<EncodeHintType, Any>()
        if (format in FORMATS_2D) {
            indications[EncodeHintType.MARGIN] = 1
            // Le jeu de caractères par défaut (Latin-1) couvre l'immense majorité
            // des cartes ; l'UTF-8 n'est imposé que s'il est indispensable.
            if (!Charsets.ISO_8859_1.newEncoder().canEncode(valeur)) {
                indications[EncodeHintType.CHARACTER_SET] = "UTF-8"
            }
        }
        if (format == FormatCode.QR_CODE) {
            // Niveau de correction M (15 %) : plus tolérant aux reflets d'un écran que
            // le niveau L par défaut. Le dessin change, pas le contenu.
            indications[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.M
        }
        if (format == FormatCode.DATA_MATRIX) {
            indications[EncodeHintType.DATA_MATRIX_SHAPE] = SymbolShapeHint.FORCE_SQUARE
        }
        return MultiFormatWriter().encode(valeur, format.zxing, largeur, hauteur, indications)
    }

    private val FORMATS_2D = setOf(
        FormatCode.QR_CODE, FormatCode.DATA_MATRIX, FormatCode.PDF_417, FormatCode.AZTEC,
    )
}
