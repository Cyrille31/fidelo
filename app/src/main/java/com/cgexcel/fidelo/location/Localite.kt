/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.8.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Nom de la localité (ville, village) d'une position, pour proposer un nom
 * au lieu que l'on vient d'associer à une carte.
 *
 * Le service de géocodage du téléphone (celui de Google sur la plupart des
 * appareils) reçoit les coordonnées et renvoie l'adresse. Sans connexion, ou
 * sur un téléphone sans ce service, la fonction renvoie simplement null.
 */
suspend fun localite(context: Context, latitude: Double, longitude: Double): String? =
    geocoder(context, latitude, longitude)?.let { it.locality ?: it.subAdminArea }

/** Adresse postale d'une position (« 12 rue des Lilas, 31670 Labège, France »), ou null. */
suspend fun adresseDe(context: Context, latitude: Double, longitude: Double): String? =
    geocoder(context, latitude, longitude)?.getAddressLine(0)

private suspend fun geocoder(context: Context, latitude: Double, longitude: Double): Address? {
    if (!Geocoder.isPresent()) return null
    val geocodeur = Geocoder(context, Locale.FRANCE)
    val adresse: Address? = withTimeoutOrNull(8_000) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { suite ->
                geocodeur.getFromLocation(
                    latitude,
                    longitude,
                    1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(adresses: MutableList<Address>) {
                            if (suite.isActive) suite.resume(adresses.firstOrNull())
                        }

                        override fun onError(message: String?) {
                            if (suite.isActive) suite.resume(null)
                        }
                    },
                )
            }
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    geocodeur.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }.getOrNull()
            }
        }
    }
    return adresse
}
