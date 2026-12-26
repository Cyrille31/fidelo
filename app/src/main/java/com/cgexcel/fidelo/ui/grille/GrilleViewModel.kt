/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.8.2
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.grille

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cgexcel.fidelo.FideloApp
import com.cgexcel.fidelo.backup.ContenuSauvegarde
import com.cgexcel.fidelo.backup.ErreurSauvegarde
import com.cgexcel.fidelo.backup.Sauvegarde
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Où en est une sauvegarde ou une restauration. */
sealed interface EtatSauvegarde {
    data object Repos : EtatSauvegarde

    /** Travail en cours ; [message] décrit ce qui se passe. */
    data class Travail(val message: String) : EtatSauvegarde

    /** Sauvegarde lue : l'utilisateur choisit entre remplacer et fusionner. */
    data class Choix(val contenu: ContenuSauvegarde, val actuelles: Int) : EtatSauvegarde

    /** « Remplacer » a été choisi : dernière confirmation avant d'effacer. */
    data class ConfirmerRemplacement(val contenu: ContenuSauvegarde, val actuelles: Int) : EtatSauvegarde
}

/**
 * État de l'écran principal : les cartes groupées et triées (null pendant le
 * chargement), recalculées dès que les cartes, les lieux ou la position
 * changent ; ainsi que l'export et l'import des sauvegardes.
 */
class GrilleViewModel(private val app: FideloApp) : ViewModel() {

    val sections: StateFlow<List<Section>?> =
        combine(app.depot.cartes, app.depot.lieux, app.position, app.magasins) { cartes, lieux, position, magasins ->
            TriCartes.trier(cartes, lieux, position, magasins.mapValues { it.value.first().distance })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _sauvegarde = MutableStateFlow<EtatSauvegarde>(EtatSauvegarde.Repos)
    val sauvegarde: StateFlow<EtatSauvegarde> = _sauvegarde

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Messages brefs affichés en bas de l'écran. */
    val messages: SharedFlow<String> = _messages

    fun exporter(destination: Uri) {
        _sauvegarde.value = EtatSauvegarde.Travail("Export en cours…")
        viewModelScope.launch {
            try {
                val (cartes, images) = Sauvegarde.exporter(app, app.depot, destination)
                _messages.emit("Sauvegarde exportée : $cartes carte(s), $images image(s).")
            } catch (e: Exception) {
                _messages.emit("Échec de l'export : ${e.message ?: "erreur inconnue"}")
            } finally {
                _sauvegarde.value = EtatSauvegarde.Repos
            }
        }
    }

    /** Lit le fichier choisi, puis propose « remplacer » ou « fusionner ». */
    fun lire(source: Uri) {
        _sauvegarde.value = EtatSauvegarde.Travail("Lecture de la sauvegarde…")
        viewModelScope.launch {
            _sauvegarde.value = try {
                val contenu = Sauvegarde.lire(app, source)
                if (contenu.cartes.isEmpty()) {
                    Sauvegarde.abandonner(contenu)
                    _messages.emit("Cette sauvegarde ne contient aucune carte.")
                    EtatSauvegarde.Repos
                } else {
                    EtatSauvegarde.Choix(contenu, app.depot.toutes().size)
                }
            } catch (e: ErreurSauvegarde) {
                _messages.emit(e.message ?: "Sauvegarde illisible.")
                EtatSauvegarde.Repos
            } catch (e: Exception) {
                _messages.emit("Fichier illisible : ce n'est pas une sauvegarde Fidélo.")
                EtatSauvegarde.Repos
            }
        }
    }

    fun fusionner() {
        val choix = _sauvegarde.value as? EtatSauvegarde.Choix ?: return
        appliquer(choix.contenu, remplacer = false)
    }

    fun demanderRemplacement() {
        val choix = _sauvegarde.value as? EtatSauvegarde.Choix ?: return
        _sauvegarde.value = EtatSauvegarde.ConfirmerRemplacement(choix.contenu, choix.actuelles)
    }

    fun remplacer() {
        val confirmation = _sauvegarde.value as? EtatSauvegarde.ConfirmerRemplacement ?: return
        appliquer(confirmation.contenu, remplacer = true)
    }

    fun annuler() {
        when (val e = _sauvegarde.value) {
            is EtatSauvegarde.Choix -> Sauvegarde.abandonner(e.contenu)
            is EtatSauvegarde.ConfirmerRemplacement -> Sauvegarde.abandonner(e.contenu)
            else -> Unit
        }
        _sauvegarde.value = EtatSauvegarde.Repos
    }

    private fun appliquer(contenu: ContenuSauvegarde, remplacer: Boolean) {
        _sauvegarde.value = EtatSauvegarde.Travail("Import en cours…")
        viewModelScope.launch {
            try {
                val bilan = Sauvegarde.appliquer(app.depot, contenu, remplacer)
                _messages.emit(
                    if (remplacer) {
                        "Import terminé : ${bilan.ajoutees} carte(s) restaurée(s)."
                    } else {
                        "Import terminé : ${bilan.ajoutees} carte(s) ajoutée(s), ${bilan.dejaPresentes} déjà présente(s)."
                    },
                )
            } catch (e: Exception) {
                _messages.emit("Échec de l'import : ${e.message ?: "erreur inconnue"}")
            } finally {
                _sauvegarde.value = EtatSauvegarde.Repos
            }
        }
    }
}
