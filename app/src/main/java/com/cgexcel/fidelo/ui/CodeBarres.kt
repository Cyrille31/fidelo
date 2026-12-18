/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.6.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.cgexcel.fidelo.barcode.BarcodeRenderer
import com.cgexcel.fidelo.barcode.FormatCode

/**
 * Affiche un code-barres régénéré, à la taille exacte des pixels de l'écran
 * (aucun lissage), pour que les barres soient le plus nettes possible.
 */
@Composable
fun CodeBarres(valeur: String, format: FormatCode, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val densite = LocalDensity.current
        val largeur = constraints.maxWidth
        val (l, h) = when {
            format.carre -> minOf(largeur, with(densite) { 280.dp.roundToPx() }).let { it to it }
            format == FormatCode.PDF_417 -> largeur to largeur / 3
            else -> largeur to (largeur * 0.4f).toInt()
        }
        val image = remember(valeur, format, l, h) {
            runCatching { BarcodeRenderer.bitmap(valeur, format, l, h).asImageBitmap() }.getOrNull()
        }
        if (image == null) {
            Text("Impossible de générer ce code.", color = Color.Black)
        } else {
            Image(
                bitmap = image,
                contentDescription = "Code-barres ${format.libelle}",
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(
                    with(densite) { image.width.toDp() },
                    with(densite) { image.height.toDp() },
                ),
            )
        }
    }
}

/**
 * Numéro présenté pour être lu ou recopié à la main : un numéro tout en
 * chiffres est découpé par groupes de 3 en partant de la droite
 * (« 0491528982433 » → « 0 491 528 982 433 »). Les autres restent tels quels.
 */
fun numeroLisible(valeur: String): String {
    if (valeur.length < 6 || !valeur.all { it in '0'..'9' }) return valeur
    return valeur.reversed().chunked(3).joinToString(" ").reversed()
}
