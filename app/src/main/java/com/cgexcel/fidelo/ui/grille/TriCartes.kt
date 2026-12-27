/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.1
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
 * @property magasins cartes dont la distance est celle d'un magasin trouvé sur OpenStreetMap
 * @property encadrees cartes à encadrer (magasin proche, rappelé dans les groupes du bas)
 */
data class Section(
    val titre: String,
    val cartes: List<Carte>,
    val distances: Map<Long, Int> = emptyMap(),
    val magasins: Set<Long> = emptySet(),
    val encadrees: Set<Long> = emptySet(),
)

/**
 * Ordre d'affichage de la grille :
 * 1. les cartes dont un lieu contient la position courante, puis celles dont
 *    un magasin de l'enseigne est à moins d'un kilomètre (OpenStreetMap), de
 *    la plus proche à la plus lointaine ;
 * 2. les favorites ;
 * 3. toutes les autres.
 * Une carte d'un magasin proche figure aussi dans son groupe (2 ou 3), encadrée.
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

        // En haut : les lieux associés (on y est), puis les magasins trouvés sur
        // OpenStreetMap, chacun du plus proche au plus lointain.
        val parMagasin = if (position == null) emptyMap() else magasins.filterKeys { it !in distances }
        val toutes = distances.mapValues { it.value.toInt() } + parMagasin
        val proches = cartes.filter { it.id in toutes }
            .sortedWith(compareBy({ it.id in parMagasin }, { toutes[it.id] }))
        // Une carte d'un magasin proche reste aussi dans son groupe, encadrée, avec sa distance.
        val reste = cartes.filter { it.id !in distances }
        return listOf(
            Section("À proximité", proches, toutes, parMagasin.keys),
            Section(
                "Favoris",
                reste.filter { it.favori }.sortedWith(alphabetique),
                parMagasin,
                parMagasin.keys,
                encadrees = parMagasin.keys,
            ),
            Section(
                "Ordre alphabétique",
                reste.filterNot { it.favori }.sortedWith(alphabetique),
                parMagasin,
                parMagasin.keys,
                encadrees = parMagasin.keys,
            ),
        ).filter { it.cartes.isNotEmpty() }
    }
}
