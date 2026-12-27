/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.barcode

import android.graphics.Bitmap
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Lit un code-barres dans une image (photo de la galerie, Google Photos,
 * capture d'écran). ML Kit d'abord ; s'il ne trouve rien, ZXing en mode
 * approfondi, qui rattrape parfois les images petites ou peu contrastées.
 *
 * @return la valeur et le format (UPC-A rangé en EAN-13), ou null si aucun code n'est lu
 */
suspend fun lireDansImage(image: Bitmap): Pair<String, FormatCode>? =
    (parMlKit(image) ?: parZxing(image))?.let { (valeur, format) -> FormatCode.canonique(valeur, format) }

private suspend fun parMlKit(image: Bitmap): Pair<String, FormatCode>? {
    val scanner = BarcodeScanning.getClient(OPTIONS_MLKIT)
    return try {
        suspendCancellableCoroutine { suite ->
            scanner.process(InputImage.fromBitmap(image, 0))
                .addOnSuccessListener { codes ->
                    val code = codes.firstOrNull { it.rawValue != null && formatMlKit(it.format) != null }
                    val trouve = code?.let { it.rawValue!! to formatMlKit(it.format)!! }
                    if (suite.isActive) suite.resume(trouve)
                }
                .addOnFailureListener { if (suite.isActive) suite.resume(null) }
        }
    } finally {
        scanner.close()
    }
}

private suspend fun parZxing(image: Bitmap): Pair<String, FormatCode>? = withContext(Dispatchers.Default) {
    val pixels = IntArray(image.width * image.height)
    image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
    val source = RGBLuminanceSource(image.width, image.height, pixels)
    val indications = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.ALSO_INVERTED to true)
    try {
        val resultat = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)), indications)
        FormatCode.depuisZxing(resultat.barcodeFormat)?.let { resultat.text to it }
    } catch (e: Exception) {
        null
    }
}
