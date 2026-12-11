/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.edition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cgexcel.fidelo.barcode.FormatCode
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.data.CarteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Enregistrement d'une nouvelle carte saisie à la main. */
class EditionViewModel(private val depot: CarteRepository) : ViewModel() {

    private val _idCree = MutableStateFlow<Long?>(null)

    /** Identifiant de la carte une fois enregistrée ; l'écran ouvre alors sa fiche. */
    val idCree: StateFlow<Long?> = _idCree

    private var enCours = false

    fun enregistrer(nom: String, valeur: String, format: FormatCode, commentaire: String) {
        if (enCours) return
        enCours = true
        viewModelScope.launch {
            _idCree.value = depot.ajouter(
                Carte(
                    nom = nom.trim(),
                    valeurCode = valeur,
                    formatCode = format.name,
                    commentaire = commentaire.trim().ifEmpty { null },
                ),
            )
        }
    }

    companion object {
        /**
         * Nettoie un numéro saisi : pour les formats numériques, on ne garde que
         * les chiffres (les espaces recopiés depuis la carte sont ignorés).
         */
        fun normaliser(valeur: String, format: FormatCode): String =
            if (format.numerique) valeur.filter { it in '0'..'9' } else valeur.trim()
    }
}
