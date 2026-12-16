/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.5.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.retouche

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Opérations de retouche sur une image. Le cadre de recadrage est exprimé en
 * fractions de l'image (0 à 1) : il s'applique donc à l'identique à l'aperçu
 * réduit affiché à l'écran et à l'image en pleine taille enregistrée.
 */
object Transformations {

    /**
     * Fait tourner l'image de [angle] degrés. Pour un angle quelconque
     * (redressement), l'image s'agrandit et les coins découverts sont blancs.
     */
    fun pivoter(source: Bitmap, angle: Float): Bitmap {
        if (angle % 360f == 0f) return source
        val rotation = Matrix().apply { postRotate(angle) }
        val bornes = RectF(0f, 0f, source.width.toFloat(), source.height.toFloat())
        rotation.mapRect(bornes)
        val resultat = Bitmap.createBitmap(ceil(bornes.width()).toInt(), ceil(bornes.height()).toInt(), Bitmap.Config.ARGB_8888)
        val toile = Canvas(resultat)
        toile.drawColor(Color.WHITE)
        rotation.postTranslate(-bornes.left, -bornes.top)
        toile.drawBitmap(source, rotation, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return resultat
    }

    /** Ne garde que la partie de l'image située dans [cadre] (fractions de 0 à 1). */
    fun recadrer(source: Bitmap, cadre: RectF): Bitmap {
        val gauche = (cadre.left * source.width).roundToInt().coerceIn(0, source.width - 1)
        val haut = (cadre.top * source.height).roundToInt().coerceIn(0, source.height - 1)
        val largeur = (cadre.width() * source.width).roundToInt().coerceIn(1, source.width - gauche)
        val hauteur = (cadre.height() * source.height).roundToInt().coerceIn(1, source.height - haut)
        return Bitmap.createBitmap(source, gauche, haut, largeur, hauteur)
    }

    /**
     * Le plus grand cadre centré de proportions [ratio] (largeur / hauteur, en
     * pixels) dans une image de [largeur] × [hauteur].
     */
    fun cadreAuRatio(largeur: Int, hauteur: Int, ratio: Float): RectF {
        val ratioImage = largeur.toFloat() / hauteur
        return if (ratioImage > ratio) {
            val l = ratio / ratioImage
            RectF((1 - l) / 2, 0f, (1 + l) / 2, 1f)
        } else {
            val h = ratioImage / ratio
            RectF(0f, (1 - h) / 2, 1f, (1 + h) / 2)
        }
    }
}
