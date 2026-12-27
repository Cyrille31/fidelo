/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.barcode

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

/**
 * Analyse en continu les images de la caméra avec ML Kit.
 *
 * Plutôt qu'une seule photo, on examine des dizaines d'images par seconde :
 * un reflet ou un moiré qui gêne sur une image disparaît souvent sur la
 * suivante, dès qu'on bouge un peu. Pour écarter une lecture erronée, la même
 * valeur doit être lue deux fois de suite avant d'être acceptée.
 *
 * @param onLu appelé une seule fois, avec la valeur et le format reconnus
 */
class AnalyseurCode(private val onLu: (String, FormatCode) -> Unit) : ImageAnalysis.Analyzer {

    private val scanner = BarcodeScanning.getClient(OPTIONS_MLKIT)

    private var derniereLecture: String? = null
    private var termine = false

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(image: ImageProxy) {
        val media = image.image
        if (termine || media == null) {
            image.close()
            return
        }
        val entree = InputImage.fromMediaImage(media, image.imageInfo.rotationDegrees)
        scanner.process(entree)
            .addOnSuccessListener { codes -> traiter(codes) }
            .addOnCompleteListener { image.close() }
    }

    private fun traiter(codes: List<Barcode>) {
        if (termine) return
        val code = codes.firstOrNull { it.rawValue != null && formatDe(it) != null } ?: return
        val brut = code.rawValue ?: return
        // Un UPC-A est rangé en EAN-13 précédé d'un 0 (voir FormatCode.canonique).
        val (valeur, format) = FormatCode.canonique(brut, formatDe(code) ?: return)
        val cle = "${format.name}|$valeur"
        if (cle == derniereLecture) {
            termine = true
            onLu(valeur, format)
        } else {
            derniereLecture = cle
        }
    }

    fun fermer() = scanner.close()

    private fun formatDe(code: Barcode): FormatCode? = formatMlKit(code.format)
}

/** Les onze formats de Fidélo, pour ML Kit (caméra et images de la galerie). */
internal val OPTIONS_MLKIT: BarcodeScannerOptions = BarcodeScannerOptions.Builder()
    .setBarcodeFormats(
        Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A,
        Barcode.FORMAT_UPC_E, Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39,
        Barcode.FORMAT_ITF, Barcode.FORMAT_QR_CODE, Barcode.FORMAT_DATA_MATRIX,
        Barcode.FORMAT_PDF417, Barcode.FORMAT_AZTEC,
    )
    .build()

/** Format Fidélo correspondant à un format ML Kit, ou null s'il n'est pas accepté. */
internal fun formatMlKit(format: Int): FormatCode? = when (format) {
    Barcode.FORMAT_EAN_13 -> FormatCode.EAN_13
    Barcode.FORMAT_EAN_8 -> FormatCode.EAN_8
    Barcode.FORMAT_UPC_A -> FormatCode.UPC_A
    Barcode.FORMAT_UPC_E -> FormatCode.UPC_E
    Barcode.FORMAT_CODE_128 -> FormatCode.CODE_128
    Barcode.FORMAT_CODE_39 -> FormatCode.CODE_39
    Barcode.FORMAT_ITF -> FormatCode.ITF
    Barcode.FORMAT_QR_CODE -> FormatCode.QR_CODE
    Barcode.FORMAT_DATA_MATRIX -> FormatCode.DATA_MATRIX
    Barcode.FORMAT_PDF417 -> FormatCode.PDF_417
    Barcode.FORMAT_AZTEC -> FormatCode.AZTEC
    else -> null
}

/**
 * Convertit une image de la caméra en Bitmap, limitée à la zone visible à
 * l'écran et remise à l'endroit (le capteur est souvent monté de travers).
 */
fun ImageProxy.versBitmapDroit(): Bitmap {
    val brut = toBitmap()
    val zone = android.graphics.Rect(cropRect).apply {
        if (!intersect(0, 0, brut.width, brut.height)) set(0, 0, brut.width, brut.height)
    }
    val rotation = Matrix().apply { postRotate(imageInfo.rotationDegrees.toFloat()) }
    return Bitmap.createBitmap(brut, zone.left, zone.top, zone.width(), zone.height(), rotation, true)
}
