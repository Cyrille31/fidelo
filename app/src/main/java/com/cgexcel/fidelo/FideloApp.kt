/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo

import android.app.Application
import android.content.Context
import android.location.Location
import com.cgexcel.fidelo.data.CarteRepository
import com.cgexcel.fidelo.data.FideloDatabase
import com.cgexcel.fidelo.data.ImageStore
import com.cgexcel.fidelo.location.Localisateur
import com.cgexcel.fidelo.reseau.MiseAJour
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import com.cgexcel.fidelo.reseau.Magasin
import com.cgexcel.fidelo.reseau.MagasinsProches
import com.cgexcel.fidelo.location.distanceMetres
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * L'objet « application », créé une seule fois au lancement. Il détient la
 * base, le dépôt de données et la position courante, partagés par tous les
 * écrans. C'est notre injection de dépendances « à la main », sans
 * bibliothèque dédiée.
 */
class FideloApp : Application() {

    private val base by lazy { FideloDatabase.creer(this) }

    val depot by lazy { CarteRepository(base.carteDao(), base.lieuDao(), ImageStore(this)) }

    val localisateur by lazy { Localisateur(this) }

    val miseAJour by lazy { MiseAJour(this) }

    private val portee = MainScope()
    private var releve: Job? = null

    private val _position = MutableStateFlow<Location?>(null)

    /** Position relevée à la dernière ouverture de l'application (null si inconnue). */
    val position: StateFlow<Location?> = _position

    /**
     * Relève la position une fois. Appelé à chaque ouverture de l'application :
     * la grille se réordonne dès que la position arrive.
     */
    fun releverPosition() {
        if (!localisateur.autorise() || releve?.isActive == true) return
        _position.value = null
        releve = portee.launch {
            val p = localisateur.relever()
            _position.value = p
            p?.let(::chercherMagasins)
        }
    }

    /** Une position obtenue ailleurs (fiche d'une carte) profite aussi à la grille. */
    fun positionConnue(position: Location) {
        _position.value = position
        chercherMagasins(position)
    }

    private val _magasins = MutableStateFlow<Map<Long, List<Magasin>>>(emptyMap())

    /**
     * Pour chaque carte dont l'enseigne a des magasins à moins d'un kilomètre
     * (d'après OpenStreetMap), ces magasins, du plus proche au plus lointain.
     */
    val magasins: StateFlow<Map<Long, List<Magasin>>> = _magasins

    /** Cartes déjà signalées par le message « magasins proches », pour ne pas le répéter. */
    var magasinsAnnonces: Set<Long> = emptySet()

    private var derniereRecherche: Triple<Location, Long, Int>? = null
    private var recherche: Job? = null

    /**
     * Interroge OpenStreetMap, au plus une fois toutes les 10 minutes tant
     * qu'on ne s'est pas déplacé de plus de 300 m et que les enseignes n'ont
     * pas changé. Sans connexion, les résultats précédents sont oubliés.
     */
    private fun chercherMagasins(position: Location) {
        if (recherche?.isActive == true) return
        recherche = portee.launch {
            val cartes = depot.cartes.first()
            val signature = cartes.map { it.nom }.sorted().hashCode()
            derniereRecherche?.let { (lieu, quand, sig) ->
                val immobile = distanceMetres(lieu.latitude, lieu.longitude, position.latitude, position.longitude) < 300
                val recente = System.currentTimeMillis() - quand < 10 * 60_000
                if (immobile && recente && sig == signature) return@launch
            }
            _magasins.value = try {
                MagasinsProches.chercher(cartes, position.latitude, position.longitude).also {
                    derniereRecherche = Triple(position, System.currentTimeMillis(), signature)
                }
            } catch (e: Exception) {
                emptyMap()
            }
        }
    }

    private val preferences by lazy { getSharedPreferences("fidelo", Context.MODE_PRIVATE) }

    /** Vrai une fois que la localisation a été demandée au premier lancement. */
    var localisationDemandee: Boolean
        get() = preferences.getBoolean("localisation_demandee", false)
        set(valeur) = preferences.edit().putBoolean("localisation_demandee", valeur).apply()

    /** Nombre de colonnes de la grille en portrait (2, 3 ou 4) ; une de plus en paysage. */
    var colonnes: Int
        get() = preferences.getInt("colonnes", 2).coerceIn(2, 4)
        set(valeur) = preferences.edit().putInt("colonnes", valeur.coerceIn(2, 4)).apply()
}
