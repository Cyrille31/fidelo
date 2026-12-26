/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.8.2
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.fiche

import android.location.Location
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cgexcel.fidelo.FideloApp
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.data.Lieu
import com.cgexcel.fidelo.data.carteAvecLogo
import com.cgexcel.fidelo.location.distanceMetres
import com.cgexcel.fidelo.location.localite
import com.cgexcel.fidelo.reseau.Logo
import com.cgexcel.fidelo.ui.EtatLogos
import com.cgexcel.fidelo.ui.RATIO_CARTE
import com.cgexcel.fidelo.ui.rechercherLogos
import kotlinx.coroutines.Dispatchers
import com.cgexcel.fidelo.reseau.Magasin
import com.cgexcel.fidelo.location.adresseDe
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Où en est l'association de la position courante à la carte. */
sealed interface EtatLieu {
    data object Repos : EtatLieu
    data object Releve : EtatLieu

    /** Un lieu de cette carte existe déjà à [distance] mètres : confirmation demandée. */
    data class Proche(val distance: Int, val position: Location) : EtatLieu

    /** La position est trop imprécise : confirmation demandée. */
    data class Imprecise(val position: Location) : EtatLieu
}

/** État et actions de la fiche d'une carte. */
class FicheViewModel(private val app: FideloApp, private val id: Long) : ViewModel() {

    private val depot = app.depot

    val carte: StateFlow<Carte?> = depot.carte(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lieux: StateFlow<List<Lieu>> = depot.lieuxDe(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _etatLieu = MutableStateFlow<EtatLieu>(EtatLieu.Repos)
    val etatLieu: StateFlow<EtatLieu> = _etatLieu

    /** Recherche de logo en cours d'affichage (null : fenêtre fermée). */
    private val _logos = MutableStateFlow<EtatLogos?>(null)
    val logos: StateFlow<EtatLogos?> = _logos

    private val _magasins = MutableStateFlow<List<Magasin>>(emptyList())

    /**
     * Magasins de l'enseigne trouvés près d'ici (OpenStreetMap), au plus cinq.
     * Ceux dont OpenStreetMap ignore l'adresse la reçoivent du géocodage du téléphone.
     */
    val magasins: StateFlow<List<Magasin>> = _magasins

    init {
        viewModelScope.launch {
            app.magasins.map { it[id].orEmpty().take(5) }.distinctUntilChanged().collectLatest { liste ->
                _magasins.value = liste
                for (m in liste.filter { it.adresse == null }) {
                    val adresse = adresseDe(app, m.latitude, m.longitude) ?: continue
                    _magasins.update { l -> l.map { if (it == m) it.copy(adresse = adresse) else it } }
                }
            }
        }
    }

    /** Enregistre un magasin trouvé comme lieu de la carte, sous son nom. */
    fun associerMagasin(m: Magasin) {
        viewModelScope.launch {
            depot.ajouterLieu(Lieu(carteId = id, latitude = m.latitude, longitude = m.longitude, libelle = m.nom))
            _messages.emit("« ${m.nom} » ajouté aux lieux associés.")
        }
    }

    private val _lieuANommer = MutableSharedFlow<Lieu>(extraBufferCapacity = 1)

    /** Lieu tout juste associé, dont l'écran propose de préciser le nom. */
    val lieuANommer: SharedFlow<Lieu> = _lieuANommer

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Messages brefs affichés en bas de l'écran. */
    val messages: SharedFlow<String> = _messages

    fun basculerFavori() {
        val c = carte.value ?: return
        viewModelScope.launch { depot.basculerFavori(c) }
    }

    fun renommer(nom: String) {
        val c = carte.value ?: return
        if (nom.isBlank()) return
        viewModelScope.launch { depot.renommer(c, nom) }
    }

    /** Enregistre le commentaire ; null ou vide pour le supprimer. */
    fun changerCommentaire(texte: String?) {
        val c = carte.value ?: return
        viewModelScope.launch { depot.changerCommentaire(c, texte) }
    }

    // --- Lieux ---------------------------------------------------------------

    /** Relève la position, puis l'associe à la carte (après confirmation si besoin). */
    fun associerLieu() {
        if (_etatLieu.value != EtatLieu.Repos) return
        _etatLieu.value = EtatLieu.Releve
        viewModelScope.launch {
            // Pour enregistrer un lieu, on se donne un peu plus de temps pour viser 25 m.
            val position = app.localisateur.relever(precisionVisee = 25f, delaiMs = 15_000)
            if (position == null) {
                _etatLieu.value = EtatLieu.Repos
                _messages.emit("Position indisponible : vérifiez que la localisation du téléphone est activée.")
                return@launch
            }
            app.positionConnue(position)
            val plusProche = lieux.value.minOfOrNull {
                distanceMetres(position.latitude, position.longitude, it.latitude, it.longitude)
            }
            _etatLieu.value = when {
                plusProche != null && plusProche < SEUIL_PROCHE -> EtatLieu.Proche(plusProche.roundToInt(), position)
                position.accuracy > SEUIL_IMPRECIS -> EtatLieu.Imprecise(position)
                else -> {
                    enregistrerLieu(position)
                    EtatLieu.Repos
                }
            }
        }
    }

    fun confirmerLieu(position: Location) {
        _etatLieu.value = EtatLieu.Repos
        viewModelScope.launch { enregistrerLieu(position) }
    }

    fun annulerLieu() {
        _etatLieu.value = EtatLieu.Repos
    }

    /**
     * Enregistre le lieu, nommé d'après la localité quand elle est connue,
     * puis propose de préciser ce nom (« Carrefour Labège »…).
     */
    private suspend fun enregistrerLieu(position: Location) {
        val nom = localite(app, position.latitude, position.longitude)
        val lieu = Lieu(carteId = id, latitude = position.latitude, longitude = position.longitude, libelle = nom)
        val idLieu = depot.ajouterLieu(lieu)
        _messages.emit("Lieu associé (précision ± ${position.accuracy.roundToInt()} m).")
        _lieuANommer.emit(lieu.copy(id = idLieu))
    }

    fun renommerLieu(lieu: Lieu, libelle: String) {
        viewModelScope.launch { depot.modifierLieu(lieu.copy(libelle = libelle.trim().ifEmpty { null })) }
    }

    fun supprimerLieu(lieu: Lieu) {
        viewModelScope.launch { depot.supprimerLieu(lieu) }
    }

    // --- Logo ----------------------------------------------------------------

    fun chercherLogo() {
        val nom = carte.value?.nom ?: return
        _logos.value = EtatLogos.Recherche
        viewModelScope.launch { _logos.value = rechercherLogos(nom) }
    }

    fun choisirLogo(logo: Logo) {
        val c = carte.value ?: return
        _logos.value = null
        viewModelScope.launch {
            val image = withContext(Dispatchers.Default) { carteAvecLogo(logo.image, RATIO_CARTE) }
            depot.remplacerRecto(c, image)
            _messages.emit("Logo enregistré.")
        }
    }

    /** Logo téléchargé (Google Images…) : posé sur une carte blanche, il devient l'image. */
    fun logoChoisi(uri: Uri) {
        val c = carte.value ?: return
        _logos.value = null
        viewModelScope.launch {
            val logo = depot.images.importer(uri)
            if (logo == null) {
                _messages.emit("Impossible de lire cette image.")
                return@launch
            }
            val image = withContext(Dispatchers.Default) { carteAvecLogo(logo, RATIO_CARTE) }
            depot.remplacerRecto(c, image)
            _messages.emit("Logo enregistré.")
        }
    }

    fun fermerLogos() {
        _logos.value = null
    }

    /** Supprime la carte puis appelle [ensuite] (retour à la grille). */
    fun supprimer(ensuite: () -> Unit) {
        viewModelScope.launch {
            depot.supprimer(id)
            ensuite()
        }
    }

    private companion object {
        /** En deçà, un nouveau lieu doublerait presque un lieu existant (mètres). */
        const val SEUIL_PROCHE = 100f

        /** Au-delà, la position est jugée trop imprécise (mètres). */
        const val SEUIL_IMPRECIS = 150f
    }
}
