/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.3.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.grille

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cgexcel.fidelo.FideloApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * État de l'écran principal : les cartes groupées et triées (null pendant le
 * chargement). Recalculé dès que les cartes, les lieux ou la position changent.
 */
class GrilleViewModel(app: FideloApp) : ViewModel() {

    val sections: StateFlow<List<Section>?> =
        combine(app.depot.cartes, app.depot.lieux, app.position) { cartes, lieux, position ->
            TriCartes.trier(cartes, lieux, position)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
