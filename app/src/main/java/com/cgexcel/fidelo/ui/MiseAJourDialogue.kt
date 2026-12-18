/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.7.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cgexcel.fidelo.reseau.EtatMaj

/** Fenêtres de la mise à jour, affichables au-dessus de n'importe quel écran. */
@Composable
fun MiseAJourDialogue() {
    val maj = fideloApp().miseAJour
    val etat by maj.etat.collectAsState()

    when (val e = etat) {
        EtatMaj.Rien -> Unit
        EtatMaj.Verification -> AlertDialog(
            onDismissRequest = maj::fermer,
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Text("Recherche d'une nouvelle version…")
                }
            },
            confirmButton = {},
        )
        is EtatMaj.Disponible -> AlertDialog(
            onDismissRequest = maj::fermer,
            title = { Text("Fidélo ${e.version.numero} est disponible") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Version installée : ${e.installee}. Vos cartes sont conservées.")
                    Text(
                        e.version.notes,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                    )
                }
            },
            confirmButton = { TextButton(onClick = maj::installer) { Text("Installer") } },
            dismissButton = { TextButton(onClick = maj::fermer) { Text("Plus tard") } },
        )
        is EtatMaj.AutorisationRequise -> AlertDialog(
            onDismissRequest = maj::fermer,
            title = { Text("Une autorisation est nécessaire") },
            text = {
                Text(
                    "Android doit autoriser Fidélo à installer ses propres mises à jour. Touchez " +
                        "« Ouvrir le réglage », activez l'autorisation, revenez ici, puis touchez « Installer ».",
                )
            },
            confirmButton = { TextButton(onClick = maj::installer) { Text("Installer") } },
            dismissButton = {
                Row {
                    TextButton(onClick = maj::fermer) { Text("Plus tard") }
                    TextButton(onClick = maj::ouvrirReglageInstallation) { Text("Ouvrir le réglage") }
                }
            },
        )
        is EtatMaj.Telechargement -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Téléchargement…") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(progress = { e.progression }, modifier = Modifier.fillMaxWidth())
                    Text("${(e.progression * 100).toInt()} %")
                }
            },
            confirmButton = {},
        )
        is EtatMaj.Information -> AlertDialog(
            onDismissRequest = maj::fermer,
            text = { Text(e.message) },
            confirmButton = { TextButton(onClick = maj::fermer) { Text("OK") } },
        )
    }
}
