/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.4.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.cgexcel.fidelo.FideloApp
import com.cgexcel.fidelo.ui.theme.RougeFidelo

/**
 * Obtient le ViewModel d'un écran en lui fournissant l'application (dépôt de
 * données, position…). Le ViewModel est créé une fois, puis conservé tant
 * que l'écran existe.
 */
@Composable
inline fun <reified VM : ViewModel> fideloViewModel(crossinline creer: (FideloApp) -> VM): VM {
    val app = fideloApp()
    return viewModel(factory = viewModelFactory { initializer { creer(app) } })
}

/** L'objet application, depuis un écran. */
@Composable
fun fideloApp(): FideloApp = LocalContext.current.applicationContext as FideloApp

/** Boîte de dialogue de saisie d'un texte (commentaire, libellé d'un lieu…). */
@Composable
fun DialogueTexte(
    titre: String,
    valeurInitiale: String,
    etiquette: String,
    multiligne: Boolean,
    onValider: (String) -> Unit,
    onAnnuler: () -> Unit,
) {
    var texte by remember { mutableStateOf(valeurInitiale) }
    AlertDialog(
        onDismissRequest = onAnnuler,
        title = { Text(titre) },
        text = {
            OutlinedTextField(
                value = texte,
                onValueChange = { texte = it },
                label = { Text(etiquette) },
                singleLine = !multiligne,
                minLines = if (multiligne) 3 else 1,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        },
        confirmButton = { TextButton(onClick = { onValider(texte) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}

/** Barre de titre rouge commune à tous les écrans. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarreFidelo(
    titre: String,
    onRetour: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(titre, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onRetour != null) {
                IconButton(onClick = onRetour) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = RougeFidelo,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
        ),
    )
}

private val Palette = listOf(
    Color(0xFFBE123C), Color(0xFF1D4ED8), Color(0xFF047857), Color(0xFFB45309),
    Color(0xFF6D28D9), Color(0xFF0E7490), Color(0xFF4D7C0F), Color(0xFF9D174D),
    Color(0xFF374151),
)

/** Couleur de remplacement d'une carte sans photo, toujours la même pour un nom donné. */
fun couleurDe(nom: String): Color = Palette[Math.floorMod(nom.trim().lowercase().hashCode(), Palette.size)]

/** Initiales d'un nom : « Super U » → « SU », « Decathlon » → « DE ». */
fun initialesDe(nom: String): String {
    val mots = nom.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        mots.isEmpty() -> "?"
        mots.size == 1 -> mots[0].take(2).uppercase()
        else -> "${mots[0].first()}${mots[1].first()}".uppercase()
    }
}
