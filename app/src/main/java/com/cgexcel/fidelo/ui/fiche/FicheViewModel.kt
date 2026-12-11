/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.2.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.fiche

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.data.CarteRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** État de la fiche d'une carte. */
class FicheViewModel(private val depot: CarteRepository, private val id: Long) : ViewModel() {

    val carte: StateFlow<Carte?> = depot.carte(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Supprime la carte puis appelle [ensuite] (retour à la grille). */
    fun supprimer(ensuite: () -> Unit) {
        viewModelScope.launch {
            depot.supprimer(id)
            ensuite()
        }
    }
}
