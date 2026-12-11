/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.2.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.fiche

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cgexcel.fidelo.barcode.FormatCode
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.ui.BarreFidelo
import com.cgexcel.fidelo.ui.CodeBarres
import com.cgexcel.fidelo.ui.ImageLocale
import com.cgexcel.fidelo.ui.fideloViewModel

/** Fiche d'une carte : le code-barres en grand, à luminosité maximale. */
@Composable
fun FicheScreen(id: Long, onRetour: () -> Unit) {
    val vm = fideloViewModel { FicheViewModel(it, id) }
    val carte by vm.carte.collectAsState()
    var confirmerSuppression by remember { mutableStateOf(false) }

    LuminositeMaximale()

    Scaffold(
        topBar = {
            BarreFidelo(carte?.nom ?: "", onRetour = onRetour) {
                IconButton(onClick = { confirmerSuppression = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Supprimer la carte")
                }
            }
        },
    ) { marges ->
        val c = carte ?: return@Scaffold
        Column(
            Modifier.padding(marges).fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ZoneCode(c)
            Text(
                c.nom,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (confirmerSuppression) {
        AlertDialog(
            onDismissRequest = { confirmerSuppression = false },
            title = { Text("Supprimer cette carte ?") },
            text = { Text("La carte « ${carte?.nom ?: ""} » sera définitivement effacée.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmerSuppression = false
                    vm.supprimer(onRetour)
                }) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { confirmerSuppression = false }) { Text("Annuler") }
            },
        )
    }
}

/** Le haut de la fiche : code régénéré en noir sur blanc pur, numéro lisible dessous. */
@Composable
private fun ZoneCode(carte: Carte) {
    Column(
        Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val format = FormatCode.depuisNom(carte.formatCode)
        val photo = carte.cheminPhotoCode
        when {
            format != null -> CodeBarres(carte.valeurCode, format)
            photo != null -> {
                ImageLocale(
                    photo,
                    largeurMax = 2000,
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.FillWidth,
                    description = "Photo du code-barres",
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Photo du code-barres : qualité moindre, la lecture en caisse peut échouer.",
                    color = Color(0xFF9A3412),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
            else -> Text("Format de code inconnu : ${carte.formatCode}", color = Color.Black)
        }
        // Le numéro en clair, utile si la caisse doit le saisir à la main.
        if (carte.valeurCode.isNotEmpty() && carte.valeurCode.length <= 40) {
            Spacer(Modifier.height(12.dp))
            Text(
                carte.valeurCode,
                color = Color.Black,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}
