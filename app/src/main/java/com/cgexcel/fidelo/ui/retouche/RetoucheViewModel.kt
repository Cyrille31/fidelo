/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.6.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.retouche

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cgexcel.fidelo.FideloApp
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.data.ImageStore
import com.cgexcel.fidelo.data.reduite
import com.cgexcel.fidelo.ui.RATIO_CARTE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Les réglages de la retouche en cours. */
data class Reglages(
    /** Quart de tour, en degrés : 0, 90, 180 ou 270. */
    val quartDeTour: Int = 0,
    /** Redressement fin, en degrés (de -20 à +20). */
    val redressement: Float = 0f,
    /** Cadre de recadrage, en fractions de l'image tournée. */
    val cadre: RectF = RectF(0f, 0f, 1f, 1f),
    /** Vrai si le cadre garde les proportions d'une carte bancaire. */
    val formatCarte: Boolean = true,
) {
    val angle: Float get() = quartDeTour + redressement
}

/**
 * Retouche simple de l'image d'une carte : pivoter, redresser, recadrer.
 * L'aperçu est calculé sur une image réduite pour rester fluide ; la version
 * enregistrée est recalculée sur l'image complète.
 */
class RetoucheViewModel(private val app: FideloApp, private val id: Long) : ViewModel() {

    private val depot = app.depot

    private val _carte = MutableStateFlow<Carte?>(null)
    val carte: StateFlow<Carte?> = _carte

    private var source: Bitmap? = null
    private var sourceApercu: Bitmap? = null

    private val _apercu = MutableStateFlow<Bitmap?>(null)

    /** L'image tournée, réduite, telle qu'affichée sous le cadre. */
    val apercu: StateFlow<Bitmap?> = _apercu

    private val _reglages = MutableStateFlow(Reglages())
    val reglages: StateFlow<Reglages> = _reglages

    private val _chargement = MutableStateFlow(true)
    val chargement: StateFlow<Boolean> = _chargement

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    private val _termine = MutableStateFlow(false)

    /** Vrai une fois l'image enregistrée : l'écran se ferme. */
    val termine: StateFlow<Boolean> = _termine

    init {
        charger()
    }

    /** (Re)lit la carte et son image, par exemple après une retouche dans un autre éditeur. */
    fun charger() {
        viewModelScope.launch {
            _chargement.value = true
            val c = depot.carte(id).first()
            _carte.value = c
            val chemin = c?.cheminRecto
            if (chemin != null) depot.images.oublier(chemin)
            source = chemin?.let { depot.images.charger(it, ImageStore.LARGEUR_MAX) }
            sourceApercu = source?.reduite(800)
            _reglages.value = Reglages()
            recalculer(reinitialiserCadre = true)
            _chargement.value = false
        }
    }

    fun pivoter(sens: Int) {
        _reglages.update { it.copy(quartDeTour = (it.quartDeTour + 90 * sens + 360) % 360) }
        recalculer(reinitialiserCadre = true)
    }

    fun redresser(degres: Float) {
        _reglages.update { it.copy(redressement = degres) }
        recalculer(reinitialiserCadre = false)
    }

    fun basculerFormatCarte() {
        _reglages.update { it.copy(formatCarte = !it.formatCarte) }
        recalculer(reinitialiserCadre = true)
    }

    fun changerCadre(cadre: RectF) {
        _reglages.update { it.copy(cadre = cadre) }
    }

    private fun recalculer(reinitialiserCadre: Boolean) {
        val base = sourceApercu ?: run {
            _apercu.value = null
            return
        }
        viewModelScope.launch {
            val r = _reglages.value
            val image = withContext(Dispatchers.Default) { Transformations.pivoter(base, r.angle) }
            if (_reglages.value.angle != r.angle) return@launch // un réglage plus récent est en route
            _apercu.value = image
            if (reinitialiserCadre) {
                _reglages.update {
                    it.copy(
                        cadre = if (it.formatCarte) {
                            Transformations.cadreAuRatio(image.width, image.height, RATIO_CARTE)
                        } else {
                            RectF(0f, 0f, 1f, 1f)
                        },
                    )
                }
            }
        }
    }

    /** Applique pivotement et recadrage à l'image complète, puis l'enregistre. */
    fun enregistrer() {
        val c = _carte.value ?: return
        val complete = source ?: return
        val r = _reglages.value
        viewModelScope.launch {
            val resultat = withContext(Dispatchers.Default) {
                Transformations.recadrer(Transformations.pivoter(complete, r.angle), r.cadre).reduite(ImageStore.LARGEUR_MAX)
            }
            depot.remplacerRecto(c, resultat)
            _termine.value = true
        }
    }

    /** Remplace l'image par une image choisie dans la galerie, puis la recharge. */
    fun remplacerPar(uri: Uri) {
        val c = _carte.value ?: return
        viewModelScope.launch {
            val image = depot.images.importer(uri)
            if (image == null) {
                _messages.emit("Impossible de lire cette image.")
                return@launch
            }
            depot.remplacerRecto(c, image)
            charger()
        }
    }

    fun retirerImage() {
        val c = _carte.value ?: return
        viewModelScope.launch {
            depot.retirerRecto(c)
            _termine.value = true
        }
    }

    /** Fichier de l'image actuelle, à confier à un autre éditeur. */
    fun fichierImage() = _carte.value?.cheminRecto?.let { depot.images.fichier(it) }
}
