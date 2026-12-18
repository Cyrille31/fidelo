/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.7.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.apropos

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cgexcel.fidelo.R
import com.cgexcel.fidelo.ui.BarreFidelo
import com.cgexcel.fidelo.ui.fideloApp

/** Phrase de la « BAL 1.0 — Bonne Action License », reprise à l'identique. */
const val PHRASE_BAL =
    "En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne " +
        "action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier… " +
        "c'est vous qui voyez."

/** Écran « À propos » : marque, version, licence, confidentialité, sources. */
@Composable
fun AProposScreen(onRetour: () -> Unit) {
    val app = fideloApp()
    val context = LocalContext.current

    Scaffold(topBar = { BarreFidelo("À propos", onRetour = onRetour) }) { marges ->
        Column(
            Modifier.padding(marges).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painterResource(R.drawable.fidelo_icone),
                contentDescription = null,
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)),
            )
            Text("Fidélo", style = MaterialTheme.typography.headlineMedium)
            Text("Version ${app.miseAJour.versionInstallee}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Vos cartes de fidélité, sans compte ni publicité.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text("CGExcel — Cyrille Gindre — © 2026", style = MaterialTheme.typography.titleSmall)

            OutlinedButton(onClick = { app.miseAJour.verifier(manuelle = true) }) {
                Text("Rechercher une mise à jour")
            }

            Rubrique("Licence") {
                Text("Licence MIT, accompagnée de « BAL 1.0 — Bonne Action License ».")
                Text(PHRASE_BAL, fontStyle = FontStyle.Italic)
            }
            Rubrique("Confidentialité") {
                Text(
                    "Aucun compte, aucune publicité, aucun serveur. Vos cartes, photos, commentaires " +
                        "et lieux restent sur ce téléphone, sauf dans les sauvegardes que vous exportez " +
                        "vous-même.",
                )
                Text(
                    "Internet ne sert qu'à chercher le logo d'une enseigne (seul son nom est envoyé à " +
                        "Wikidata et Wikimedia Commons) et à vérifier s'il existe une nouvelle version de Fidélo (GitHub).",
                )
                Text(
                    "La position n'est relevée que pendant l'utilisation : une fois à l'ouverture, et " +
                        "quand vous associez un lieu. Elle n'est envoyée qu'au service de géocodage du " +
                        "téléphone, quand vous associez un lieu, pour en retrouver la localité ; et, " +
                        "arrondie à 100 m avec les noms de vos enseignes, à OpenStreetMap pour trouver " +
                        "les magasins proches.",
                )
            }
            Rubrique("Sources et bibliothèques") {
                Text(
                    "Logos : Wikidata et Wikimedia Commons ; ils restent la propriété de leurs titulaires.",
                )
                Text(
                    "Bibliothèques : Android Jetpack (Compose, Room, CameraX, Navigation) et ZXing, " +
                        "sous licence Apache 2.0 ; ML Kit de Google pour la lecture des codes-barres.",
                )
            }
            TextButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Cyrille31/fidelo")))
            }) { Text("Code source sur GitHub") }
        }
    }
}

@Composable
private fun Rubrique(titre: String, contenu: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titre, style = MaterialTheme.typography.titleSmall)
            contenu()
        }
    }
}
