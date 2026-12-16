/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.5.3
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cgexcel.fidelo.reseau.ChercheurLogo
import com.cgexcel.fidelo.reseau.Logo

/** État d'une recherche de logo. */
sealed interface EtatLogos {
    data object Recherche : EtatLogos
    data class Trouves(val logos: List<Logo>) : EtatLogos
    data class Aucun(val message: String) : EtatLogos
}

/** Cherche les logos d'une enseigne et traduit le résultat en état affichable. */
suspend fun rechercherLogos(nom: String): EtatLogos = try {
    val trouves = ChercheurLogo.chercher(nom.trim())
    if (trouves.isEmpty()) EtatLogos.Aucun("Aucun logo trouvé pour « ${nom.trim()} ».") else EtatLogos.Trouves(trouves)
} catch (e: Exception) {
    EtatLogos.Aucun("Recherche impossible : vérifiez la connexion Internet.")
}

/** Un logo proposé : l'image sur fond blanc, le nom et la description Wikidata. */
@Composable
fun CarteLogo(logo: Logo, onClick: () -> Unit) {
    val image = remember(logo) { logo.image.asImageBitmap() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(width = 120.dp, height = 76.dp).clip(RoundedCornerShape(8.dp)).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Image(image, contentDescription = logo.libelle, modifier = Modifier.padding(6.dp), contentScale = ContentScale.Fit)
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text(logo.libelle, style = MaterialTheme.typography.titleSmall)
                logo.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

/**
 * Autres sources de logo : une recherche Google Images dans le navigateur
 * (l'image se télécharge par un appui long), puis le choix de l'image
 * téléchargée, qui sera posée sur une carte blanche comme les autres logos.
 */
@Composable
fun AutresSourcesLogo(nom: String, onImage: (Uri) -> Unit) {
    val context = LocalContext.current
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onImage)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pas le bon logo ?", style = MaterialTheme.typography.titleSmall)
        Text(
            "1. « Chercher sur Google Images » ouvre le navigateur. 2. Appui long sur le logo voulu, " +
                "puis « Télécharger l'image ». 3. Revenez dans Fidélo et touchez « Choisir l'image téléchargée ».",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(
            onClick = {
                val adresse = "https://www.google.com/search?tbm=isch&q=" + Uri.encode("${nom.trim()} logo")
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse)))
                } catch (e: ActivityNotFoundException) {
                    // Aucun navigateur : rien à faire, le bouton suivant reste disponible.
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Chercher sur Google Images") }
        OutlinedButton(
            onClick = { galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Choisir l'image téléchargée") }
    }
}
