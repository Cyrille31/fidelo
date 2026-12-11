/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.3.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.reseau

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Un logo trouvé pour une enseigne, avec de quoi le reconnaître. */
class Logo(val libelle: String, val description: String?, val image: Bitmap)

/**
 * Cherche le logo d'une enseigne à partir de son nom.
 *
 * C'est le SEUL usage du réseau dans Fidélo, et il ne transmet que le nom
 * de l'enseigne tapé par l'utilisateur. Source : Wikidata, la base de
 * connaissances libre de Wikipédia (logo officiel hébergé sur Wikimedia
 * Commons) ; à défaut, l'icône du site officiel de l'enseigne.
 */
object ChercheurLogo {

    private const val AGENT = "Fidelo/0.3.0 (application Android personnelle de cartes de fidelite)"
    private const val API = "https://www.wikidata.org/w/api.php?format=json"

    /**
     * Renvoie au plus [maximum] logos, du plus pertinent au moins pertinent.
     * Lève une exception en l'absence de connexion.
     */
    suspend fun chercher(nom: String, maximum: Int = 4): List<Logo> = withContext(Dispatchers.IO) {
        val recherche = lireJson(
            "$API&action=wbsearchentities&language=fr&uselang=fr&type=item&limit=8&search=${encoder(nom)}",
        )
        val resultats = recherche.optJSONArray("search") ?: return@withContext emptyList()
        val ids = (0 until resultats.length()).map { resultats.getJSONObject(it).getString("id") }
        if (ids.isEmpty()) return@withContext emptyList()

        val entites = lireJson(
            "$API&action=wbgetentities&props=claims|labels|descriptions&languages=fr|en&ids=${ids.joinToString("|")}",
        ).getJSONObject("entities")

        // Les candidats sont téléchargés en parallèle, puis remis dans l'ordre de pertinence.
        coroutineScope {
            ids.map { id ->
                async {
                    runCatching { candidat(entites.optJSONObject(id)) }.getOrNull()
                }
            }.awaitAll()
        }.filterNotNull().take(maximum)
    }

    private fun candidat(entite: JSONObject?): Logo? {
        if (entite == null) return null
        val libelle = texte(entite, "labels") ?: return null
        val image = valeur(entite, "P154")?.let { fichier ->
            telechargerImage(
                "https://commons.wikimedia.org/wiki/Special:FilePath/" +
                    encoder(fichier.replace(' ', '_')) + "?width=600",
            )
        } ?: valeur(entite, "P856")?.let { site ->
            telechargerImage("https://${URL(site).host}/apple-touch-icon.png")
        } ?: return null
        return Logo(libelle, texte(entite, "descriptions"), image)
    }

    /** Première valeur textuelle d'une propriété Wikidata (P154 : logo, P856 : site officiel). */
    private fun valeur(entite: JSONObject, propriete: String): String? =
        entite.optJSONObject("claims")?.optJSONArray(propriete)?.optJSONObject(0)
            ?.optJSONObject("mainsnak")?.optJSONObject("datavalue")?.opt("value") as? String

    /** Libellé ou description, en français de préférence. */
    private fun texte(entite: JSONObject, champ: String): String? {
        val textes = entite.optJSONObject(champ) ?: return null
        return (textes.optJSONObject("fr") ?: textes.optJSONObject("en"))?.optString("value")
    }

    private fun ouvrir(adresse: String): HttpURLConnection =
        (URL(adresse).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", AGENT)
        }

    private fun lireJson(adresse: String): JSONObject {
        val connexion = ouvrir(adresse)
        try {
            return JSONObject(connexion.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connexion.disconnect()
        }
    }

    private fun telechargerImage(adresse: String): Bitmap? {
        val connexion = ouvrir(adresse)
        return try {
            if (connexion.responseCode != 200) {
                null
            } else {
                connexion.inputStream.use { BitmapFactory.decodeStream(it) }
            }
        } catch (e: Exception) {
            null
        } finally {
            connexion.disconnect()
        }
    }

    private fun encoder(texte: String): String = URLEncoder.encode(texte, "UTF-8").replace("+", "%20")
}
