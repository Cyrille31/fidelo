/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.4.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Relevé ponctuel de la position, avec le service de localisation intégré
 * à Android (LocationManager), sans bibliothèque Google.
 *
 * Aucun suivi : on demande UNE position, on l'obtient, on s'arrête. Rien ne
 * tourne en arrière-plan.
 */
class Localisateur(private val context: Context) {

    private val gestionnaire = context.getSystemService(LocationManager::class.java)

    private fun accorde(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Vrai si l'utilisateur a autorisé la localisation (approximative ou précise). */
    fun autorise(): Boolean =
        accorde(Manifest.permission.ACCESS_FINE_LOCATION) || accorde(Manifest.permission.ACCESS_COARSE_LOCATION)

    /**
     * Relève la position actuelle. Le GPS et le réseau (Wi-Fi, antennes) sont
     * interrogés en même temps : le réseau répond vite, même à l'intérieur
     * d'un magasin ; le GPS est plus précis dehors. On s'arrête dès qu'une
     * position atteint [precisionVisee] mètres, sinon on garde la meilleure
     * obtenue au bout de [delaiMs] millisecondes.
     *
     * @return la position, ou null si elle est indisponible ou refusée
     */
    suspend fun relever(precisionVisee: Float = 50f, delaiMs: Long = 10_000): Location? {
        if (!autorise()) return null
        val fournisseurs = buildList {
            if (accorde(Manifest.permission.ACCESS_FINE_LOCATION) && actif(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (actif(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
        }
        var meilleure: Location? = null
        if (fournisseurs.isNotEmpty()) {
            withTimeoutOrNull(delaiMs) {
                channelFlow {
                    fournisseurs.forEach { f -> launch { unique(f)?.let { send(it) } } }
                }.onEach { position ->
                    val actuelle = meilleure
                    if (actuelle == null || precision(position) < precision(actuelle)) meilleure = position
                }.firstOrNull { precision(it) <= precisionVisee }
            }
        }
        return meilleure ?: derniereConnue()
    }

    private fun actif(fournisseur: String): Boolean =
        try {
            gestionnaire.isProviderEnabled(fournisseur)
        } catch (e: Exception) {
            false
        }

    private fun precision(position: Location): Float =
        if (position.hasAccuracy()) position.accuracy else Float.MAX_VALUE

    /** Une seule position d'un fournisseur donné. */
    @SuppressLint("MissingPermission")
    private suspend fun unique(fournisseur: String): Location? = try {
        suspendCancellableCoroutine { suite ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                gestionnaire.getCurrentLocation(fournisseur, signal, ContextCompat.getMainExecutor(context)) { position ->
                    if (suite.isActive) suite.resume(position)
                }
                suite.invokeOnCancellation { signal.cancel() }
            } else {
                // Les quatre méthodes sont écrites : sur Android 10 et avant,
                // en omettre une fait planter l'application.
                val ecouteur = object : LocationListener {
                    override fun onLocationChanged(position: Location) {
                        gestionnaire.removeUpdates(this)
                        if (suite.isActive) suite.resume(position)
                    }

                    @Deprecated("Requis par les anciennes versions d'Android")
                    @Suppress("OVERRIDE_DEPRECATION")
                    override fun onStatusChanged(fournisseur: String?, statut: Int, extras: Bundle?) = Unit

                    override fun onProviderEnabled(fournisseur: String) = Unit

                    override fun onProviderDisabled(fournisseur: String) {
                        gestionnaire.removeUpdates(this)
                        if (suite.isActive) suite.resume(null)
                    }
                }
                @Suppress("DEPRECATION")
                gestionnaire.requestSingleUpdate(fournisseur, ecouteur, Looper.getMainLooper())
                suite.invokeOnCancellation { gestionnaire.removeUpdates(ecouteur) }
            }
        }
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    /** Dernière position connue du téléphone, si elle date de moins de 10 minutes. */
    @SuppressLint("MissingPermission")
    private fun derniereConnue(): Location? = try {
        gestionnaire.getProviders(true)
            .mapNotNull { gestionnaire.getLastKnownLocation(it) }
            .filter { System.currentTimeMillis() - it.time < 10 * 60_000 }
            .maxByOrNull { it.time }
    } catch (e: SecurityException) {
        null
    }
}

/** Distance en mètres entre deux points (latitude, longitude). */
fun distanceMetres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
    val resultat = FloatArray(1)
    Location.distanceBetween(lat1, lon1, lat2, lon2, resultat)
    return resultat[0]
}
