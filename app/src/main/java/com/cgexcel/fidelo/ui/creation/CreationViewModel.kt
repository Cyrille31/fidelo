/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.creation

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cgexcel.fidelo.barcode.FormatCode
import com.cgexcel.fidelo.barcode.VerificationCode
import com.cgexcel.fidelo.barcode.lireDansImage
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.data.CarteRepository
import com.cgexcel.fidelo.data.carteAvecLogo
import com.cgexcel.fidelo.reseau.Logo
import com.cgexcel.fidelo.ui.EtatLogos
import com.cgexcel.fidelo.ui.RATIO_CARTE
import com.cgexcel.fidelo.ui.rechercherLogos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Les étapes du parcours de création, avec le titre affiché en haut de l'écran. */
enum class Etape(val titre: String) {
    SCAN("1/4 · Code-barres"),
    SAISIE("1/4 · Saisie du code"),
    PHOTO_CODE("1/4 · Photo du code"),
    RECTO("2/4 · Recto de la carte"),
    NOM("3/4 · Nom de l'enseigne"),
    LOGO("3/4 · Logo de l'enseigne"),
    COMMENTAIRE("4/4 · Commentaire"),
}

/** Ce que l'on sait de la future carte au fil des étapes. */
data class Brouillon(
    val valeur: String = "",
    val format: FormatCode? = null,
    val cheminPhotoCode: String? = null,
    val cheminRecto: String? = null,
    /** Vrai si le recto est un logo trouvé sur Internet (et non une photo). */
    val rectoEstLogo: Boolean = false,
    val nom: String = "",
    val commentaire: String = "",
    /** Message à afficher à l'étape de saisie (lecture non fiable, image illisible…). */
    val alerte: String? = null,
)

/**
 * Pilote le parcours de création : scan du code (ou saisie, ou photo en
 * dernier recours), recto, nom, commentaire. Il garde le brouillon même si
 * l'on tourne le téléphone ou revient en arrière.
 */
class CreationViewModel(private val depot: CarteRepository) : ViewModel() {

    private val images = depot.images

    private val _etape = MutableStateFlow(Etape.SCAN)
    val etape: StateFlow<Etape> = _etape

    private val _brouillon = MutableStateFlow(Brouillon())
    val brouillon: StateFlow<Brouillon> = _brouillon

    private val _idCree = MutableStateFlow<Long?>(null)
    val idCree: StateFlow<Long?> = _idCree

    private val _logos = MutableStateFlow<EtatLogos>(EtatLogos.Recherche)
    val logos: StateFlow<EtatLogos> = _logos
    private var nomCherche: String? = null

    private val historique = ArrayDeque<Etape>()
    private var enregistrementLance = false

    private fun aller(etape: Etape) {
        historique.addLast(_etape.value)
        _etape.value = etape
    }

    /** Revient à l'étape précédente ; faux s'il n'y en a pas (on quitte alors le parcours). */
    fun retour(): Boolean {
        _etape.value = historique.removeLastOrNull() ?: return false
        return true
    }

    // --- Étape 1 : le code-barres -------------------------------------------

    /** Le scan a reconnu un code : on vérifie qu'il se régénère à l'identique. */
    fun codeLu(valeur: String, format: FormatCode) {
        viewModelScope.launch {
            val fidele = withContext(Dispatchers.Default) { VerificationCode.regenerationFidele(valeur, format) }
            if (fidele) {
                remplacerPhotoCode(null)
                _brouillon.update { it.copy(valeur = valeur, format = format, alerte = null) }
                aller(Etape.RECTO)
            } else {
                _brouillon.update {
                    it.copy(
                        valeur = valeur,
                        format = format,
                        alerte = "Le code lu (${format.libelle}) ne se régénère pas à l'identique. " +
                            "Vérifiez le numéro et le format, corrigez-les si besoin.",
                    )
                }
                aller(Etape.SAISIE)
            }
        }
    }

    /** Image choisie dans la galerie : on y cherche le code ; à défaut, on passe à la saisie. */
    fun codeDepuisImage(uri: Uri) {
        viewModelScope.launch {
            val lu = images.importer(uri, largeurMax = 2400)?.let { lireDansImage(it) }
            if (lu != null) {
                codeLu(lu.first, lu.second)
            } else {
                _brouillon.update {
                    it.copy(alerte = "Aucun code-barres reconnu dans cette image. Saisissez le numéro, ou essayez une image plus nette.")
                }
                aller(Etape.SAISIE)
            }
        }
    }

    fun saisieManuelle() {
        _brouillon.update { it.copy(alerte = null) }
        aller(Etape.SAISIE)
    }

    fun codeSaisi(valeur: String, format: FormatCode) {
        viewModelScope.launch { remplacerPhotoCode(null) }
        _brouillon.update { it.copy(valeur = valeur, format = format, alerte = null) }
        aller(Etape.RECTO)
    }

    fun photographierCode() = aller(Etape.PHOTO_CODE)

    /** Dernier recours : on conserve la photo du code, sans valeur ni format. */
    fun photoCode(image: Bitmap) {
        viewModelScope.launch {
            remplacerPhotoCode(images.enregistrer(image, "code"))
            _brouillon.update { it.copy(valeur = "", format = null, alerte = null) }
            aller(Etape.RECTO)
        }
    }

    private suspend fun remplacerPhotoCode(chemin: String?) {
        val ancien = _brouillon.value.cheminPhotoCode
        _brouillon.update { it.copy(cheminPhotoCode = chemin) }
        if (ancien != chemin) images.supprimer(ancien)
    }

    // --- Étape 2 : le recto -------------------------------------------------

    fun photoRecto(image: Bitmap) {
        viewModelScope.launch { remplacerRecto(images.enregistrer(image, "recto")) }
    }

    /** Logo choisi parmi ceux trouvés : il devient le recto. */
    fun choisirLogo(logo: Logo) {
        viewModelScope.launch {
            val carte = withContext(Dispatchers.Default) { carteAvecLogo(logo.image, RATIO_CARTE) }
            remplacerRecto(images.enregistrer(carte, "recto"), estLogo = true)
            aller(Etape.COMMENTAIRE)
        }
    }

    /** Image choisie dans la galerie (logo, capture d'écran…). */
    fun imageChoisie(uri: Uri) {
        viewModelScope.launch {
            val image = images.importer(uri) ?: return@launch
            remplacerRecto(images.enregistrer(image, "recto"))
        }
    }

    /** Logo téléchargé (Google Images…) : posé sur une carte blanche, il devient le recto. */
    fun logoChoisi(uri: Uri) {
        viewModelScope.launch {
            val logo = images.importer(uri) ?: return@launch
            val carte = withContext(Dispatchers.Default) { carteAvecLogo(logo, RATIO_CARTE) }
            remplacerRecto(images.enregistrer(carte, "recto"), estLogo = true)
            aller(Etape.COMMENTAIRE)
        }
    }

    fun reprendreRecto() {
        viewModelScope.launch { remplacerRecto(null) }
    }

    private suspend fun remplacerRecto(chemin: String?, estLogo: Boolean = false) {
        val ancien = _brouillon.value.cheminRecto
        _brouillon.update { it.copy(cheminRecto = chemin, rectoEstLogo = estLogo) }
        if (ancien != chemin) images.supprimer(ancien)
    }

    fun versNom() = aller(Etape.NOM)

    // --- Étapes 3 et 4 : nom et commentaire ---------------------------------

    fun nom(texte: String) = _brouillon.update { it.copy(nom = texte) }

    fun commentaire(texte: String) = _brouillon.update { it.copy(commentaire = texte) }

    fun versCommentaire() = aller(Etape.COMMENTAIRE)

    /**
     * Après le nom : sans photo du recto, on propose le logo de l'enseigne,
     * cherché sur Internet ; sinon on passe directement au commentaire.
     */
    fun apresNom() {
        val b = _brouillon.value
        if (b.cheminRecto != null && !b.rectoEstLogo) {
            aller(Etape.COMMENTAIRE)
            return
        }
        versLogos()
    }

    /** Étape du logo, avec la recherche (relancée seulement si le nom a changé). */
    fun versLogos() {
        aller(Etape.LOGO)
        val nom = _brouillon.value.nom.trim()
        if (nom == nomCherche && _logos.value !is EtatLogos.Aucun) return
        nomCherche = nom
        _logos.value = EtatLogos.Recherche
        viewModelScope.launch { _logos.value = rechercherLogos(nom) }
    }

    /** Depuis la validation : revenir au recto pour reprendre la photo ou choisir une autre image. */
    fun changerImage() = aller(Etape.RECTO)

    private val _retoucherApres = MutableStateFlow(false)

    /** Vrai si l'utilisateur a demandé à recadrer l'image juste après l'enregistrement. */
    val retoucherApres: StateFlow<Boolean> = _retoucherApres

    /** Enregistre la carte ; avec [retoucher], l'écran de retouche s'ouvre ensuite. */
    fun enregistrer(retoucher: Boolean = false) {
        if (enregistrementLance) return
        enregistrementLance = true
        _retoucherApres.value = retoucher
        val b = _brouillon.value
        viewModelScope.launch {
            _idCree.value = depot.ajouter(
                Carte(
                    nom = b.nom.trim(),
                    valeurCode = b.valeur,
                    formatCode = b.format?.name ?: Carte.FORMAT_PHOTO,
                    cheminRecto = b.cheminRecto,
                    cheminPhotoCode = b.cheminPhotoCode,
                    commentaire = b.commentaire.trim().ifEmpty { null },
                ),
            )
        }
    }

    /** Parcours abandonné : on efface les photos déjà prises. */
    override fun onCleared() {
        if (!enregistrementLance) {
            images.supprimerTout(_brouillon.value.cheminRecto, _brouillon.value.cheminPhotoCode)
        }
    }

    companion object {
        /**
         * Nettoie un numéro saisi : pour les formats numériques, on ne garde que
         * les chiffres (les espaces recopiés depuis la carte sont ignorés).
         */
        fun normaliser(valeur: String, format: FormatCode): String = when {
            format.numerique -> valeur.filter { it in '0'..'9' }
            // Un numéro tout en chiffres recopié avec des espaces (« 913 572 … ») : on les retire.
            valeur.all { it in '0'..'9' || it.isWhitespace() } -> valeur.filterNot { it.isWhitespace() }
            else -> valeur.trim()
        }
    }
}
