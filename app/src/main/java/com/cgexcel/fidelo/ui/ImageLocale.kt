/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.4.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.cgexcel.fidelo.FideloApp

/** Proportions d'une carte bancaire (85,6 × 54 mm). */
const val RATIO_CARTE = 85.6f / 54f

/**
 * Affiche une image du stockage privé. Elle est lue en arrière-plan, sans
 * bloquer l'interface, et réduite à [largeurMax] pixels.
 */
@Composable
fun ImageLocale(
    chemin: String,
    largeurMax: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    description: String? = null,
) {
    val images = (LocalContext.current.applicationContext as FideloApp).depot.images
    val image by produceState<ImageBitmap?>(null, chemin, largeurMax) {
        value = images.charger(chemin, largeurMax)?.asImageBitmap()
    }
    image?.let { Image(it, description, modifier, contentScale = contentScale) }
}
