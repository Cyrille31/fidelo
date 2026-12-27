/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Prépare le choix d'une image et renvoie l'action qui l'ouvre.
 *
 * Android propose d'abord la liste des applications de photos du téléphone
 * (Google Photos, Galerie…), qui montrent toute la photothèque, y compris
 * les photos sauvegardées en ligne et les captures d'écran. Le sélecteur
 * intégré d'Android, qui ne montre parfois qu'une partie des photos, ne sert
 * qu'en secours, si aucune application ne répond.
 */
@Composable
fun rememberChoixImage(onImage: (Uri) -> Unit): () -> Unit {
    val secours = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onImage)
    }
    val application = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultat ->
        resultat.data?.data?.let(onImage)
    }
    return remember(application, secours) {
        {
            val choix = Intent(Intent.ACTION_PICK).setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
            try {
                application.launch(Intent.createChooser(choix, "Choisir une image avec…"))
            } catch (e: ActivityNotFoundException) {
                secours.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
    }
}
