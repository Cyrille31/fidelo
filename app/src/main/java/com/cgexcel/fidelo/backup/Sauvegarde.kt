/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.4.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.backup

import android.content.Context
import android.net.Uri
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.data.CarteEtLieux
import com.cgexcel.fidelo.data.CarteRepository
import com.cgexcel.fidelo.data.ImageStore
import com.cgexcel.fidelo.data.Lieu
import com.cgexcel.fidelo.location.distanceMetres
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Erreur compréhensible par l'utilisateur, affichée telle quelle. */
class ErreurSauvegarde(message: String) : Exception(message)

/** Contenu d'une sauvegarde lue, en attente du choix « remplacer » ou « fusionner ». */
class ContenuSauvegarde(val cartes: List<CarteEtLieux>, val dossierImages: File)

/** Résultat d'un import. */
data class Bilan(val ajoutees: Int, val dejaPresentes: Int)

/**
 * Sauvegarde complète dans un unique fichier .zip :
 *
 * ```
 * fidelo.json            toutes les cartes et leurs lieux (texte lisible)
 * images/recto_….jpg     les images référencées par le JSON
 * ```
 *
 * Le fichier est écrit et relu via le sélecteur de fichiers d'Android :
 * l'utilisateur le range où il veut (téléphone, carte SD, Google Drive…).
 */
object Sauvegarde {

    private const val FICHIER_JSON = "fidelo.json"

    /** Version de la structure du JSON ; augmentera si elle change un jour. */
    private const val FORMAT = 1

    /** Taille maximale acceptée pour un élément du zip (protection contre un fichier piégé). */
    private const val TAILLE_MAX = 30L * 1024 * 1024

    /** Nom proposé par défaut, par exemple « fidelo-sauvegarde-2026-12-11.zip ». */
    fun nomParDefaut(): String =
        "fidelo-sauvegarde-${SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE).format(Date())}.zip"

    // --- Export --------------------------------------------------------------

    /** Écrit la sauvegarde ; renvoie le nombre de cartes et d'images exportées. */
    suspend fun exporter(context: Context, depot: CarteRepository, destination: Uri): Pair<Int, Int> =
        withContext(Dispatchers.IO) {
            val donnees = depot.toutes()
            val racine = JSONObject()
                .put("application", "Fidélo")
                .put("format", FORMAT)
                .put("version", versionApplication(context))
                .put("date", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.FRANCE).format(Date()))
                .put("cartes", JSONArray(donnees.map { versJson(it) }))

            val images = donnees
                .flatMap { listOf(it.carte.cheminRecto, it.carte.cheminPhotoCode) }
                .filterNotNull()
                .filter { depot.images.fichier(it).exists() }
                .toSet()

            val sortie: OutputStream = context.contentResolver.openOutputStream(destination)
                ?: throw ErreurSauvegarde("Impossible d'écrire le fichier choisi.")
            ZipOutputStream(sortie.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(FICHIER_JSON))
                zip.write(racine.toString(2).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                images.forEach { chemin ->
                    zip.putNextEntry(ZipEntry(chemin))
                    depot.images.fichier(chemin).inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            donnees.size to images.size
        }

    private fun versJson(element: CarteEtLieux): JSONObject {
        val c = element.carte
        return JSONObject()
            .put("nom", c.nom)
            .put("valeur", c.valeurCode)
            .put("format", c.formatCode)
            .put("recto", c.cheminRecto ?: JSONObject.NULL)
            .put("photoCode", c.cheminPhotoCode ?: JSONObject.NULL)
            .put("commentaire", c.commentaire ?: JSONObject.NULL)
            .put("favori", c.favori)
            .put("dateCreation", c.dateCreation)
            .put(
                "lieux",
                JSONArray(
                    element.lieux.map {
                        JSONObject()
                            .put("latitude", it.latitude)
                            .put("longitude", it.longitude)
                            .put("rayon", it.rayonMetres)
                            .put("libelle", it.libelle ?: JSONObject.NULL)
                    },
                ),
            )
    }

    private fun versionApplication(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

    // --- Lecture -------------------------------------------------------------

    /**
     * Lit et vérifie une sauvegarde, sans encore rien modifier. Les images sont
     * extraites dans un dossier temporaire.
     */
    suspend fun lire(context: Context, source: Uri): ContenuSauvegarde = withContext(Dispatchers.IO) {
        val dossier = File(context.cacheDir, "import").apply {
            deleteRecursively()
            mkdirs()
        }
        var json: String? = null
        val entree: InputStream = context.contentResolver.openInputStream(source)
            ?: throw ErreurSauvegarde("Impossible d'ouvrir le fichier choisi.")
        ZipInputStream(entree.buffered()).use { zip ->
            while (true) {
                val element = zip.nextEntry ?: break
                val nom = element.name
                when {
                    element.isDirectory -> Unit
                    nom == FICHIER_JSON -> json = lireBorne(zip).toString(Charsets.UTF_8)
                    // Seuls des noms simples sont acceptés dans « images/ » :
                    // un nom comme « ../../base » ne doit jamais sortir du dossier.
                    nom.startsWith("${ImageStore.DOSSIER}/") && nomSur(nom.substringAfter('/')) ->
                        File(dossier, nom.substringAfter('/')).writeBytes(lireBorne(zip))
                    else -> Unit
                }
                zip.closeEntry()
            }
        }
        val texte = json ?: throw ErreurSauvegarde("Ce fichier n'est pas une sauvegarde Fidélo (fidelo.json absent).")
        val racine = JSONObject(texte)
        if (racine.optInt("format", 0) > FORMAT) {
            throw ErreurSauvegarde("Cette sauvegarde vient d'une version plus récente de Fidélo : mettez l'application à jour.")
        }
        val cartes = racine.optJSONArray("cartes") ?: JSONArray()
        ContenuSauvegarde((0 until cartes.length()).map { depuisJson(cartes.getJSONObject(it)) }, dossier)
    }

    private fun depuisJson(o: JSONObject): CarteEtLieux {
        val lieux = o.optJSONArray("lieux") ?: JSONArray()
        return CarteEtLieux(
            Carte(
                nom = o.getString("nom"),
                valeurCode = o.optString("valeur", ""),
                formatCode = o.optString("format", Carte.FORMAT_PHOTO),
                cheminRecto = o.texte("recto"),
                cheminPhotoCode = o.texte("photoCode"),
                commentaire = o.texte("commentaire"),
                favori = o.optBoolean("favori", false),
                dateCreation = o.optLong("dateCreation", System.currentTimeMillis()),
            ),
            (0 until lieux.length()).map {
                val l = lieux.getJSONObject(it)
                Lieu(
                    carteId = 0,
                    latitude = l.getDouble("latitude"),
                    longitude = l.getDouble("longitude"),
                    rayonMetres = l.optInt("rayon", 150),
                    libelle = l.texte("libelle"),
                )
            },
        )
    }

    /** Valeur texte d'un champ, ou null s'il est absent ou vide. */
    private fun JSONObject.texte(cle: String): String? =
        if (isNull(cle)) null else optString(cle).ifEmpty { null }

    private fun nomSur(nom: String): Boolean = nom.matches(Regex("[A-Za-z0-9._-]+")) && nom != "." && nom != ".."

    private fun lireBorne(zip: ZipInputStream): ByteArray {
        val tampon = java.io.ByteArrayOutputStream()
        val bloc = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = zip.read(bloc)
            if (n < 0) break
            total += n
            if (total > TAILLE_MAX) throw ErreurSauvegarde("Sauvegarde refusée : un élément est anormalement gros.")
            tampon.write(bloc, 0, n)
        }
        return tampon.toByteArray()
    }

    // --- Import --------------------------------------------------------------

    /**
     * Applique une sauvegarde lue.
     *
     * - [remplacer] = vrai : toutes les cartes actuelles sont effacées, puis
     *   remplacées par celles de la sauvegarde.
     * - [remplacer] = faux (fusion) : les cartes de la sauvegarde s'ajoutent.
     *   Une carte déjà présente (même numéro et même format ; même nom pour
     *   une carte sans code) est gardée telle quelle ; seuls ses lieux
     *   manquants sont ajoutés.
     */
    suspend fun appliquer(depot: CarteRepository, contenu: ContenuSauvegarde, remplacer: Boolean): Bilan {
        try {
            if (remplacer) {
                val liste = contenu.cartes.map { it.copy(carte = avecImages(depot, contenu, it.carte)) }
                depot.remplacerTout(liste)
                depot.images.nettoyer(
                    liste.flatMap { listOf(it.carte.cheminRecto, it.carte.cheminPhotoCode) }.filterNotNull().toSet(),
                )
                return Bilan(liste.size, 0)
            }

            val existantes = depot.toutes().toMutableList()
            var ajoutees = 0
            var dejaPresentes = 0
            for (importee in contenu.cartes) {
                val doublon = existantes.firstOrNull { memeCarte(it.carte, importee.carte) }
                if (doublon != null) {
                    dejaPresentes++
                    val nouveaux = importee.lieux.filter { l ->
                        doublon.lieux.none { distanceMetres(it.latitude, it.longitude, l.latitude, l.longitude) < 20f }
                    }
                    depot.ajouterLieux(nouveaux.map { it.copy(id = 0, carteId = doublon.carte.id) })
                } else {
                    val element = importee.copy(carte = avecImages(depot, contenu, importee.carte))
                    val id = depot.ajouterAvecLieux(element)
                    existantes += element.copy(carte = element.carte.copy(id = id))
                    ajoutees++
                }
            }
            return Bilan(ajoutees, dejaPresentes)
        } finally {
            contenu.dossierImages.deleteRecursively()
        }
    }

    /** Copie les images de la carte depuis le dossier temporaire ; met à jour leurs chemins. */
    private suspend fun avecImages(depot: CarteRepository, contenu: ContenuSauvegarde, carte: Carte): Carte {
        suspend fun copie(chemin: String?, prefixe: String): String? {
            if (chemin == null) return null
            val source = File(contenu.dossierImages, chemin.substringAfterLast('/'))
            return if (source.exists()) depot.images.copier(source, prefixe) else null
        }
        return carte.copy(
            id = 0,
            cheminRecto = copie(carte.cheminRecto, "recto"),
            cheminPhotoCode = copie(carte.cheminPhotoCode, "code"),
        )
    }

    private fun memeCarte(a: Carte, b: Carte): Boolean =
        if (a.formatCode == Carte.FORMAT_PHOTO || b.formatCode == Carte.FORMAT_PHOTO) {
            a.formatCode == b.formatCode && a.nom.trim().equals(b.nom.trim(), ignoreCase = true)
        } else {
            a.valeurCode == b.valeurCode && a.formatCode == b.formatCode
        }

    /** Abandon après lecture : on efface le dossier temporaire. */
    fun abandonner(contenu: ContenuSauvegarde) {
        contenu.dossierImages.deleteRecursively()
    }
}
