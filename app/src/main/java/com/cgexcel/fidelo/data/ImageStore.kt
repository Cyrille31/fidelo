/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.5.2
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Les images de l'application (recto des cartes, photo de code en dernier
 * recours), rangées en JPEG dans le dossier privé « images » de l'application.
 *
 * La base ne retient qu'un chemin relatif, par exemple
 * « images/recto_3f2a….jpg » : il reste valable après une sauvegarde puis une
 * restauration sur un autre téléphone.
 */
class ImageStore(private val context: Context) {

    private val dossier: File get() = File(context.filesDir, DOSSIER).apply { mkdirs() }

    /** Petit cache mémoire pour ne pas relire les vignettes à chaque défilement. */
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Enregistre une image en JPEG et renvoie son chemin relatif. */
    suspend fun enregistrer(image: Bitmap, prefixe: String): String = withContext(Dispatchers.IO) {
        val nom = "${prefixe}_${UUID.randomUUID()}.jpg"
        File(dossier, nom).outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        "$DOSSIER/$nom"
    }

    /** Copie un fichier image (venu d'une sauvegarde) et renvoie son nouveau chemin relatif. */
    suspend fun copier(source: File, prefixe: String): String = withContext(Dispatchers.IO) {
        val nom = "${prefixe}_${UUID.randomUUID()}.jpg"
        source.copyTo(File(dossier, nom))
        "$DOSSIER/$nom"
    }

    /** Efface les images qui ne sont plus référencées par aucune carte. */
    suspend fun nettoyer(referencees: Set<String>) = withContext(Dispatchers.IO) {
        dossier.listFiles()?.forEach { if ("$DOSSIER/${it.name}" !in referencees) it.delete() }
        cache.evictAll()
    }

    /** Oublie l'image mise en cache (elle a été modifiée par un autre éditeur). */
    fun oublier(chemin: String) {
        cache.snapshot().keys.filter { it.startsWith("$chemin@") }.forEach { cache.remove(it) }
    }

    fun fichier(chemin: String): File = File(context.filesDir, chemin)

    /** Supprime une image ; sans effet si le chemin est null ou le fichier absent. */
    suspend fun supprimer(chemin: String?) {
        if (chemin == null) return
        withContext(Dispatchers.IO) { fichier(chemin).delete() }
        cache.snapshot().keys.filter { it.startsWith("$chemin@") }.forEach { cache.remove(it) }
    }

    /** Variante immédiate de [supprimer], pour le nettoyage en fin d'écran. */
    fun supprimerTout(vararg chemins: String?) {
        chemins.filterNotNull().forEach { fichier(it).delete() }
    }

    /**
     * Lit une image en la réduisant à environ [largeurMax] pixels de large :
     * inutile de charger 4000 pixels pour une vignette de 400.
     */
    suspend fun charger(chemin: String, largeurMax: Int): Bitmap? {
        val cle = "$chemin@$largeurMax"
        cache.get(cle)?.let { return it }
        return withContext(Dispatchers.IO) {
            val f = fichier(chemin)
            if (!f.exists()) return@withContext null
            val dimensions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, dimensions)
            var echantillon = 1
            while (dimensions.outWidth / (echantillon * 2) >= largeurMax) echantillon *= 2
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = echantillon })
        }?.also { cache.put(cle, it) }
    }

    /**
     * Lit une image choisie par l'utilisateur dans sa galerie (sélecteur de
     * photos d'Android), réduite à [largeurMax] pixels de large au plus.
     */
    suspend fun importer(uri: Uri, largeurMax: Int = LARGEUR_MAX): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val image = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // ImageDecoder remet aussi à l'endroit les photos prises de travers.
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decodeur, _, _ ->
                    decodeur.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
            image?.reduite(largeurMax)
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        const val DOSSIER = "images"

        /** Largeur maximale des images enregistrées : largement assez pour un écran de téléphone. */
        const val LARGEUR_MAX = 1200
    }
}

/** Réduit une image si elle dépasse [largeurMax] pixels de large, en gardant ses proportions. */
fun Bitmap.reduite(largeurMax: Int): Bitmap =
    if (width <= largeurMax) {
        this
    } else {
        Bitmap.createScaledBitmap(this, largeurMax, (height.toLong() * largeurMax / width).toInt(), true)
    }

/**
 * Pose un logo au centre d'une carte blanche de proportions [ratio], pour que
 * toutes les tuiles de la grille aient la même allure.
 */
fun carteAvecLogo(logo: Bitmap, ratio: Float): Bitmap {
    val largeur = ImageStore.LARGEUR_MAX
    val hauteur = (largeur / ratio).toInt()
    val carte = Bitmap.createBitmap(largeur, hauteur, Bitmap.Config.ARGB_8888)
    val toile = Canvas(carte)
    toile.drawColor(Color.WHITE)
    val echelle = minOf(largeur * 0.8f / logo.width, hauteur * 0.7f / logo.height)
    val l = logo.width * echelle
    val h = logo.height * echelle
    val zone = RectF((largeur - l) / 2, (hauteur - h) / 2, (largeur + l) / 2, (hauteur + h) / 2)
    toile.drawBitmap(logo, null, zone, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    return carte
}
