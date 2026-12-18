/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.7.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.fiche

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

/**
 * Tant que l'écran qui appelle cette fonction est affiché, la luminosité est
 * poussée au maximum et l'écran ne se met pas en veille. Tout est restauré
 * dès qu'on le quitte.
 *
 * Seule la fenêtre de Fidélo est concernée : le réglage général du téléphone
 * n'est jamais modifié, d'où l'absence de permission nécessaire.
 */
@Composable
fun LuminositeMaximale() {
    val activite = LocalContext.current.trouverActivite()
    DisposableEffect(activite) {
        val fenetre = activite?.window
        val avant = fenetre?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        fenetre?.let {
            it.attributes = it.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
            it.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            fenetre?.let {
                it.attributes = it.attributes.apply { screenBrightness = avant }
                it.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
}

/**
 * Tant que l'écran qui appelle cette fonction est affiché, le téléphone ne
 * pivote plus : l'orientation du moment est conservée, pour que le code ne
 * bouge pas pendant que la caisse le lit.
 */
@Composable
fun RotationBloquee() {
    val activite = LocalContext.current.trouverActivite()
    DisposableEffect(activite) {
        activite?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { activite?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}

private tailrec fun Context.trouverActivite(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.trouverActivite()
    else -> null
}
