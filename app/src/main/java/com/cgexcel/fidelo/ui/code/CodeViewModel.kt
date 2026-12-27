/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.code

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cgexcel.fidelo.FideloApp
import com.cgexcel.fidelo.barcode.FormatCode
import com.cgexcel.fidelo.barcode.VerificationCode
import com.cgexcel.fidelo.barcode.lireDansImage
import com.cgexcel.fidelo.data.Carte
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Les trois façons de changer le code d'une carte existante. */
enum class ModeCode(val titre: String) {
    SAISIE("Modifier le code-barres"),
    SCAN("Scanner le code-barres"),
    PHOTO("Photo du code-barres"),
}

/** Ce que l'écran de saisie doit afficher (valeur proposée, format, message). */
data class PropositionCode(val valeur: String, val format: FormatCode?, val alerte: String?, val version: Int = 0)

/**
 * Remplace le code-barres d'une carte déjà enregistrée : par saisie (le
 * numéro actuel est pré-rempli), par un nouveau scan, ou en dernier recours
 * par une photo du code. Le reste de la carte (nom, image, lieux…) ne change pas.
 */
class CodeViewModel(app: FideloApp, private val id: Long) : ViewModel() {

    private val depot = app.depot

    private val _carte = MutableStateFlow<Carte?>(null)
    val carte: StateFlow<Carte?> = _carte

    private val _mode = MutableStateFlow(ModeCode.SAISIE)
    val mode: StateFlow<ModeCode> = _mode

    private val _proposition = MutableStateFlow<PropositionCode?>(null)
    val proposition: StateFlow<PropositionCode?> = _proposition

    private val _termine = MutableStateFlow(false)

    /** Vrai une fois le code enregistré : l'écran se ferme. */
    val termine: StateFlow<Boolean> = _termine

    init {
        viewModelScope.launch {
            val c = depot.carte(id).first()
            _carte.value = c
            if (c != null) {
                _proposition.value = PropositionCode(c.valeurCode, FormatCode.depuisNom(c.formatCode), null)
            }
        }
    }

    fun scanner() {
        _mode.value = ModeCode.SCAN
    }

    fun photographier() {
        _mode.value = ModeCode.PHOTO
    }

    /** Retour arrière : depuis le scan ou la photo, on revient à la saisie ; faux s'il faut quitter. */
    fun retour(): Boolean {
        if (_mode.value == ModeCode.SAISIE) return false
        _mode.value = ModeCode.SAISIE
        return true
    }

    /** Code lu au scan : enregistré s'il se régénère à l'identique, sinon proposé à la saisie. */
    fun codeLu(valeur: String, format: FormatCode) {
        viewModelScope.launch {
            val fidele = withContext(Dispatchers.Default) { VerificationCode.regenerationFidele(valeur, format) }
            if (fidele) {
                enregistrer(valeur, format)
            } else {
                _proposition.value = PropositionCode(
                    valeur,
                    format,
                    "Le code lu (${format.libelle}) ne se régénère pas à l'identique. " +
                        "Vérifiez le numéro et le format, corrigez-les si besoin.",
                    version = (_proposition.value?.version ?: 0) + 1,
                )
                _mode.value = ModeCode.SAISIE
            }
        }
    }

    /** Image choisie dans la galerie : on y cherche le code ; à défaut, retour à la saisie. */
    fun codeDepuisImage(uri: Uri) {
        viewModelScope.launch {
            val lu = depot.images.importer(uri, largeurMax = 2400)?.let { lireDansImage(it) }
            if (lu != null) {
                codeLu(lu.first, lu.second)
            } else {
                val p = _proposition.value
                _proposition.value = PropositionCode(
                    p?.valeur ?: "",
                    p?.format,
                    "Aucun code-barres reconnu dans cette image. Saisissez le numéro, ou essayez une image plus nette.",
                    version = (p?.version ?: 0) + 1,
                )
                _mode.value = ModeCode.SAISIE
            }
        }
    }

    /** Nouveau numéro et format : l'éventuelle photo du code devient inutile et est effacée. */
    fun enregistrer(valeur: String, format: FormatCode) {
        val c = _carte.value ?: return
        viewModelScope.launch {
            depot.modifier(c.copy(valeurCode = valeur, formatCode = format.name, cheminPhotoCode = null))
            if (c.cheminPhotoCode != null) depot.images.supprimer(c.cheminPhotoCode)
            _termine.value = true
        }
    }

    /** Dernier recours : la photo remplace le code. */
    fun photoCode(image: Bitmap) {
        val c = _carte.value ?: return
        viewModelScope.launch {
            val chemin = depot.images.enregistrer(image, "code")
            depot.modifier(c.copy(valeurCode = "", formatCode = Carte.FORMAT_PHOTO, cheminPhotoCode = chemin))
            if (c.cheminPhotoCode != null) depot.images.supprimer(c.cheminPhotoCode)
            _termine.value = true
        }
    }
}
