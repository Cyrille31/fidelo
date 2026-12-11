/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.2.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.grille

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.data.CarteRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** État de l'écran principal : la liste triée des cartes (null pendant le chargement). */
class GrilleViewModel(depot: CarteRepository) : ViewModel() {

    val cartes: StateFlow<List<Carte>?> = depot.cartes
        .map { TriCartes.trier(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
