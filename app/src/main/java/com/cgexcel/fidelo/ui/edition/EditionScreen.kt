/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.edition

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cgexcel.fidelo.barcode.BarcodeRenderer
import com.cgexcel.fidelo.barcode.FormatCode
import com.cgexcel.fidelo.ui.BarreFidelo
import com.cgexcel.fidelo.ui.CodeBarres
import com.cgexcel.fidelo.ui.fideloViewModel

/**
 * Saisie manuelle d'une carte : nom, format, numéro, commentaire facultatif.
 * Un aperçu du code s'affiche dès que le numéro est valide.
 */
@Composable
fun EditionScreen(onRetour: () -> Unit, onCree: (Long) -> Unit) {
    val vm = fideloViewModel { EditionViewModel(it) }
    val idCree by vm.idCree.collectAsState()
    LaunchedEffect(idCree) { idCree?.let(onCree) }

    // rememberSaveable : la saisie survit à une rotation de l'écran.
    var nom by rememberSaveable { mutableStateOf("") }
    var saisie by rememberSaveable { mutableStateOf("") }
    var nomFormat by rememberSaveable { mutableStateOf(FormatCode.EAN_13.name) }
    var commentaire by rememberSaveable { mutableStateOf("") }

    val format = FormatCode.depuisNom(nomFormat) ?: FormatCode.EAN_13
    val valeur = EditionViewModel.normaliser(saisie, format)
    val erreur = if (valeur.isEmpty()) null else BarcodeRenderer.verifier(valeur, format)
    val valide = nom.isNotBlank() && valeur.isNotEmpty() && erreur == null

    Scaffold(topBar = { BarreFidelo("Nouvelle carte", onRetour = onRetour) }) { marges ->
        Column(
            Modifier
                .padding(marges)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = nom,
                onValueChange = { nom = it },
                label = { Text("Nom de l'enseigne") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )

            SelecteurFormat(format, onChoix = { nomFormat = it.name })

            OutlinedTextField(
                value = saisie,
                onValueChange = { saisie = it },
                label = { Text("Numéro de la carte") },
                singleLine = true,
                isError = erreur != null,
                supportingText = { Text(erreur ?: "${format.libelle} : ${format.aide}") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (format.numerique) KeyboardType.Number else KeyboardType.Ascii,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (valeur.isNotEmpty() && erreur == null) {
                Text("Aperçu", style = MaterialTheme.typography.labelLarge)
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CodeBarres(valeur, format, Modifier.padding(16.dp))
                }
            }

            OutlinedTextField(
                value = commentaire,
                onValueChange = { commentaire = it },
                label = { Text("Commentaire (facultatif)") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = { vm.enregistrer(nom, valeur, format, commentaire) },
                enabled = valide,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Enregistrer") }
        }
    }
}

/** Bouton qui déroule la liste des onze formats. */
@Composable
private fun SelecteurFormat(format: FormatCode, onChoix: (FormatCode) -> Unit) {
    var ouvert by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { ouvert = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Format : ${format.libelle}")
            Spacer(Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = ouvert, onDismissRequest = { ouvert = false }) {
            FormatCode.entries.forEach { f ->
                DropdownMenuItem(
                    text = { Text(f.libelle) },
                    onClick = {
                        onChoix(f)
                        ouvert = false
                    },
                )
            }
        }
    }
}
