/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.7.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.grille

import android.location.Location
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.data.Lieu
import com.cgexcel.fidelo.location.distanceMetres
import java.text.Collator
import java.util.Locale

/**
 * Un groupe de cartes de la grille, avec son titre.
 * @property distances distance en mètres de chaque carte proche (section « À proximité »)
 * @property magasins cartes proches seulement par un magasin trouvé sur OpenStreetMap
 */
data class Section(
    val titre: String,
    val cartes: List<Carte>,
    val distances: Map<Long, Int> = emptyMap(),
    val magasins: Set<Long> = emptySet(),
)

/**
 * Ordre d'affichage de la grille :
 * 1. les cartes dont un lieu contient la position courante, puis celles dont
 *    un magasin de l'enseigne est à moins d'un kilomètre (OpenStreetMap), de
 *    la plus proche à la plus lointaine ;
 * 2. les favorites ;
 * 3. toutes les autres.
 * Les groupes 2 et 3 sont classés par ordre alphabétique « à la française »
 * (É rangé avec E, majuscules ignorées). Sans position, le groupe 1 est vide.
 */
object TriCartes {

    fun trier(
        cartes: List<Carte>,
        lieux: List<Lieu>,
        position: Location?,
        magasins: Map<Long, Int> = emptyMap(),
    ): List<Section> {
        val collator = Collator.getInstance(Locale.FRENCH).apply { strength = Collator.SECONDARY }
        val alphabetique = Comparator<Carte> { a, b -> collator.compare(a.nom, b.nom) }

        // Pour chaque carte, la plus petite distance parmi ses lieux qui contiennent la position.
        val distances = mutableMapOf<Long, Float>()
        if (position != null) {
            for (lieu in lieux) {
                val d = distanceMetres(position.latitude, position.longitude, lieu.latitude, lieu.longitude)
                if (d <= lieu.rayonMetres) distances[lieu.carteId] = minOf(d, distances[lieu.carteId] ?: d)
            }
        }

        // Un lieu associé l'emporte : on y est. Sinon, le magasin le plus proche.
        val parMagasin = if (position == null) emptyMap() else magasins.filterKeys { it !in distances }
        val toutes = distances.mapValues { it.value.toInt() } + parMagasin
        // Les lieux associés d'abord, puis les magasins, chacun du plus proche au plus lointain.
        val proches = cartes.filter { it.id in toutes }
            .sortedWith(compareBy({ it.id in parMagasin }, { toutes[it.id] }))
        val reste = cartes.filter { it.id !in toutes }
        return listOf(
            Section("À proximité", proches, toutes, parMagasin.keys),
            Section("Favoris", reste.filter { it.favori }.sortedWith(alphabetique)),
            Section("Ordre alphabétique", reste.filterNot { it.favori }.sortedWith(alphabetique)),
        ).filter { it.cartes.isNotEmpty() }
    }
}
