/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.2.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.barcode

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * Contrôle « aller-retour » : on régénère le code à partir de la valeur lue,
 * puis on relit l'image obtenue avec un second décodeur (ZXing). Si l'on ne
 * retombe pas exactement sur la même valeur, le code affiché en caisse ne
 * serait pas fiable : on propose alors la saisie manuelle.
 */
object VerificationCode {

    fun regenerationFidele(valeur: String, format: FormatCode): Boolean = try {
        val largeur = 1000
        val hauteur = if (format.carre) 1000 else 400
        val image = BarcodeRenderer.bitmap(valeur, format, largeur, hauteur)
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        val source = RGBLuminanceSource(image.width, image.height, pixels)
        val indications = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(format.zxing),
            DecodeHintType.TRY_HARDER to true,
        )
        MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)), indications).text == valeur
    } catch (e: Exception) {
        false
    }
}
