/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.8.2
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.reseau

import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.location.distanceMetres
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer

/**
 * Un magasin trouvé sur OpenStreetMap pour la carte [carteId].
 * @property adresse adresse postale si OpenStreetMap la connaît (sinon null)
 */
data class Magasin(
    val carteId: Long,
    val nom: String,
    val latitude: Double,
    val longitude: Double,
    val distance: Int,
    val adresse: String?,
)

/**
 * Cherche, autour d'une position, les magasins des enseignes dont on a une
 * carte, dans OpenStreetMap (la carte libre et collaborative du monde), via
 * le service public Overpass.
 *
 * Sont envoyés : la position (arrondie à 100 m environ) et les noms des
 * enseignes. Rien d'autre (ni numéro de carte, ni commentaire, ni image).
 */
object MagasinsProches {

    private const val AGENT = "Fidelo/0.8.2 (application Android personnelle de cartes de fidelite)"
    private const val API = "https://overpass-api.de/api/interpreter"

    /** Rayon de recherche, en mètres. */
    const val RAYON = 1000

    /**
     * Pour chaque carte dont l'enseigne a des magasins à moins de [RAYON] mètres,
     * ces magasins, du plus proche au plus lointain. Lève une exception sans connexion.
     */
    suspend fun chercher(cartes: List<Carte>, latitude: Double, longitude: Double): Map<Long, List<Magasin>> =
        withContext(Dispatchers.IO) {
            // Une enseigne par nom simplifié ; les noms trop courts trouveraient n'importe quoi.
            val enseignes = cartes.map { it to simplifier(it.nom) }.filter { it.second.length >= 3 }
            if (enseignes.isEmpty()) return@withContext emptyMap()

            val motif = enseignes.map { it.second }.distinct().joinToString("|") { motifSouple(it) }
            // Position arrondie à 3 décimales (environ 100 m) : assez pour un rayon d'un kilomètre.
            val lat = "%.3f".format(java.util.Locale.ROOT, latitude)
            val lon = "%.3f".format(java.util.Locale.ROOT, longitude)
            val autour = "(around:$RAYON,$lat,$lon)"
            val requete = """
                [out:json][timeout:20];
                (
                  nwr$autour["shop"]["name"~"$motif",i];
                  nwr$autour["amenity"]["name"~"$motif",i];
                  nwr$autour["brand"~"$motif",i];
                );
                out center tags;
            """.trimIndent()

            val elements = envoyer(requete).optJSONArray("elements") ?: return@withContext emptyMap()
            val resultat = mutableMapOf<Long, MutableList<Magasin>>()
            for (i in 0 until elements.length()) {
                val e = elements.getJSONObject(i)
                val centre = e.optJSONObject("center")
                val la = centre?.optDouble("lat") ?: e.optDouble("lat")
                val lo = centre?.optDouble("lon") ?: e.optDouble("lon")
                if (la.isNaN() || lo.isNaN()) continue
                val etiquettes = e.optJSONObject("tags") ?: continue
                val noms = listOf("name", "brand").mapNotNull { etiquettes.optString(it).takeIf(String::isNotEmpty) }
                    .map(::simplifier)
                val d = distanceMetres(latitude, longitude, la, lo).toInt()
                val nom = etiquettes.optString("name").ifEmpty { etiquettes.optString("brand") }
                for ((carte, cle) in enseignes) {
                    if (noms.any { cle in it }) {
                        resultat.getOrPut(carte.id) { mutableListOf() } +=
                            Magasin(carte.id, nom.ifEmpty { carte.nom }, la, lo, d, adresse(etiquettes))
                    }
                }
            }
            resultat.mapValues { (_, liste) -> liste.sortedBy { it.distance } }
        }

    /** « 12 rue des Lilas, 31670 Labège » d'après les étiquettes addr:* d'OpenStreetMap. */
    private fun adresse(e: JSONObject): String? {
        fun t(cle: String) = e.optString(cle).trim().takeIf { it.isNotEmpty() }
        val rue = listOfNotNull(t("addr:housenumber"), t("addr:street")).joinToString(" ").ifEmpty { null }
        val ville = listOfNotNull(t("addr:postcode"), t("addr:city")).joinToString(" ").ifEmpty { null }
        return listOfNotNull(rue, ville).joinToString(", ").ifEmpty { null }
    }

    /** Minuscules, sans accents, sans espaces ni ponctuation : « Leroy-Merlin » → « leroymerlin ». */
    fun simplifier(texte: String): String =
        Normalizer.normalize(texte, Normalizer.Form.NFD).lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

    /**
     * Expression régulière tolérante pour Overpass : accents indifférents et
     * séparateurs facultatifs entre les lettres (« leroymerlin » trouve
     * « Leroy Merlin », « LEROY-MERLIN »…). Les accents sont écrits en
     * alternatives (a|à…) plutôt qu'en classes [aà…], plus sûres en UTF-8.
     */
    private fun motifSouple(cle: String): String = cle.map { c ->
        when (c) {
            'a' -> "(a|à|â|ä)"
            'e' -> "(e|é|è|ê|ë|É)"
            'i' -> "(i|î|ï)"
            'o' -> "(o|ô|ö)"
            'u' -> "(u|ù|û|ü)"
            'c' -> "(c|ç)"
            else -> c.toString()
        }
    }.joinToString("[ .'-]?")

    private fun envoyer(requete: String): JSONObject {
        val connexion = (URL(API).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 8_000
            readTimeout = 25_000
            setRequestProperty("User-Agent", AGENT)
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        }
        try {
            connexion.outputStream.use { it.write(("data=" + URLEncoder.encode(requete, "UTF-8")).toByteArray()) }
            if (connexion.responseCode != 200) error("Overpass : réponse ${connexion.responseCode}")
            return JSONObject(connexion.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connexion.disconnect()
        }
    }
}
