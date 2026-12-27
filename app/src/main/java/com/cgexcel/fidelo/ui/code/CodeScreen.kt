/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.code

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.cgexcel.fidelo.ui.BarreFidelo
import com.cgexcel.fidelo.ui.creation.EtapePhoto
import com.cgexcel.fidelo.ui.creation.EtapeSaisie
import com.cgexcel.fidelo.ui.creation.EtapeScan
import com.cgexcel.fidelo.ui.fideloViewModel

/**
 * Écran de modification du code-barres d'une carte existante. Il s'ouvre
 * sur la saisie, pré-remplie avec le numéro et le format actuels.
 */
@Composable
fun CodeScreen(id: Long, onRetour: () -> Unit) {
    val vm = fideloViewModel { CodeViewModel(it, id) }
    val carte by vm.carte.collectAsState()
    val mode by vm.mode.collectAsState()
    val proposition by vm.proposition.collectAsState()
    val termine by vm.termine.collectAsState()
    LaunchedEffect(termine) { if (termine) onRetour() }

    val retour = { if (!vm.retour()) onRetour() }
    BackHandler(onBack = retour)

    Scaffold(topBar = { BarreFidelo(mode.titre, onRetour = retour) }) { marges ->
        Box(Modifier.padding(marges).fillMaxSize()) {
            when (mode) {
                ModeCode.SCAN -> EtapeScan(onLu = vm::codeLu, onManuel = { vm.retour() }, onImage = vm::codeDepuisImage)
                ModeCode.PHOTO -> EtapePhoto(
                    titre = "Dernier recours : photographiez le code-barres",
                    detail = "Bien net et bien droit. La photo sera présentée telle quelle en caisse : " +
                        "sa lecture sera moins fiable qu'un code régénéré.",
                    ratio = null,
                    onPhoto = vm::photoCode,
                )
                ModeCode.SAISIE -> proposition?.let { p ->
                    // Une nouvelle proposition (après un scan) réinitialise le formulaire.
                    key(p.version) {
                        EtapeSaisie(
                            valeurInitiale = p.valeur,
                            formatInitial = p.format,
                            alerte = p.alerte,
                            bouton = "Enregistrer le code",
                            onValider = vm::enregistrer,
                            onPhoto = vm::photographier,
                            enTete = {
                                Text(
                                    "Carte « ${carte?.nom ?: ""} » : corrigez le numéro ou le format, " +
                                        "ou scannez à nouveau le code.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                OutlinedButton(onClick = vm::scanner, modifier = Modifier.fillMaxWidth()) {
                                    Text("Scanner à nouveau")
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
