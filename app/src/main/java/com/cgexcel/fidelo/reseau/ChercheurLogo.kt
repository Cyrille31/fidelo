/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.5.1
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
import java.text.Normalizer

/** Un logo trouvé pour une enseigne, avec de quoi le reconnaître. */
class Logo(val libelle: String, val description: String?, val image: Bitmap)

/**
 * Cherche le logo d'une enseigne à partir de son nom.
 *
 * Il ne transmet que le nom de l'enseigne tapé par l'utilisateur. Deux
 * sources libres, interrogées en parallèle :
 * - Wikidata, la base de connaissances de Wikipédia : le ou les logos
 *   officiels de l'enseigne (anciens compris), à défaut l'icône de son site ;
 * - Wikimedia Commons, la photothèque de Wikipédia : les fichiers dont le
 *   nom contient « logo » et le nom de l'enseigne.
 */
object ChercheurLogo {

    private const val AGENT = "Fidelo/0.5.1 (application Android personnelle de cartes de fidelite)"
    private const val API = "https://www.wikidata.org/w/api.php?format=json"
    private const val COMMONS = "https://commons.wikimedia.org/w/api.php?format=json"

    /** Une image à télécharger, avant téléchargement. */
    private class Piste(val fichier: String?, val adresse: String, val libelle: String, val description: String?)

    /**
     * Renvoie au plus [maximum] logos, du plus pertinent au moins pertinent.
     * Lève une exception en l'absence de connexion.
     */
    suspend fun chercher(nom: String, maximum: Int = 8): List<Logo> = withContext(Dispatchers.IO) {
        val (wikidata, commons) = coroutineScope {
            val a = async { runCatching { pistesWikidata(nom) } }
            val b = async { runCatching { pistesCommons(nom) } }
            a.await() to b.await()
        }
        // Les deux sources en panne : c'est la connexion qui manque.
        if (wikidata.isFailure && commons.isFailure) throw wikidata.exceptionOrNull()!!

        // Un même fichier peut venir des deux sources : on ne le garde qu'une fois.
        val vus = HashSet<String>()
        val pistes = (wikidata.getOrDefault(emptyList()) + commons.getOrDefault(emptyList()))
            .filter { it.fichier == null || vus.add(it.fichier.lowercase()) }
            .take(maximum + 4)

        // Téléchargement en parallèle, puis remise dans l'ordre de pertinence.
        coroutineScope {
            pistes.map { p ->
                async { telechargerImage(p.adresse)?.let { Logo(p.libelle, p.description, it) } }
            }.awaitAll()
        }.filterNotNull().take(maximum)
    }

    private fun pistesWikidata(nom: String): List<Piste> {
        val recherche = lireJson(
            "$API&action=wbsearchentities&language=fr&uselang=fr&type=item&limit=6&search=${encoder(nom)}",
        )
        val resultats = recherche.optJSONArray("search") ?: return emptyList()
        val ids = (0 until resultats.length()).map { resultats.getJSONObject(it).getString("id") }
        if (ids.isEmpty()) return emptyList()
        val entites = lireJson(
            "$API&action=wbgetentities&props=claims|labels|descriptions&languages=fr|en&ids=${ids.joinToString("|")}",
        ).getJSONObject("entities")

        return ids.flatMap { id ->
            val entite = entites.optJSONObject(id) ?: return@flatMap emptyList()
            val libelle = texte(entite, "labels") ?: return@flatMap emptyList()
            val description = texte(entite, "descriptions")
            val logos = valeurs(entite, "P154").take(3).map { fichier ->
                Piste(normaliserFichier(fichier), cheminCommons(fichier), libelle, description)
            }
            logos.ifEmpty {
                valeurs(entite, "P856").take(1).mapNotNull { site ->
                    runCatching { URL(site).host }.getOrNull()?.let {
                        Piste(null, "https://$it/apple-touch-icon.png", libelle, "Icône du site $it")
                    }
                }
            }
        }
    }

    private fun pistesCommons(nom: String): List<Piste> {
        val reponse = lireJson(
            "$COMMONS&action=query&generator=search&gsrnamespace=6&gsrlimit=20" +
                "&gsrsearch=${encoder("$nom logo")}",
        )
        val pages = reponse.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        val cle = simplifier(nom)
        return pages.keys().asSequence()
            .map { pages.getJSONObject(it) }
            .sortedBy { it.optInt("index", 99) }
            .map { it.optString("title").removePrefix("File:").removePrefix("Fichier:") }
            .filter { titre ->
                val t = simplifier(titre)
                "logo" in t && cle in t &&
                    titre.substringAfterLast('.').lowercase() in setOf("svg", "png", "jpg", "jpeg", "webp", "gif")
            }
            .map { titre ->
                Piste(normaliserFichier(titre), cheminCommons(titre), titre.substringBeforeLast('.'), "Wikimedia Commons")
            }
            .toList()
    }

    /** Adresse d'une vignette de 600 pixels de large d'un fichier de Commons (les SVG sont convertis). */
    private fun cheminCommons(fichier: String) =
        "https://commons.wikimedia.org/wiki/Special:FilePath/" + encoder(fichier.replace(' ', '_')) + "?width=600"

    private fun normaliserFichier(fichier: String) = fichier.replace('_', ' ').trim()

    /** Minuscules, sans accents ni espaces ni tirets : « Leroy-Merlin » → « leroymerlin ». */
    private fun simplifier(texte: String): String =
        Normalizer.normalize(texte, Normalizer.Form.NFD).lowercase().filter { it.isLetterOrDigit() && it < '\u0300' }

    /** Valeurs textuelles d'une propriété Wikidata (P154 : logo, P856 : site officiel). */
    private fun valeurs(entite: JSONObject, propriete: String): List<String> {
        val liste = entite.optJSONObject("claims")?.optJSONArray(propriete) ?: return emptyList()
        return (0 until liste.length()).mapNotNull {
            liste.optJSONObject(it)?.optJSONObject("mainsnak")?.optJSONObject("datavalue")?.opt("value") as? String
        }
    }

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
