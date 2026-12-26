/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.8.1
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
 */
data class Section(
    val titre: String,
    val cartes: List<Carte>,
    val distances: Map<Long, Int> = emptyMap(),
    val magasins: Set<Long> = emptySet(),
)

/**
 * Ordre d'affichage de la grille :
 * 1. les cartes dont un lieu contient la position courante, de la plus
 *    proche à la plus lointaine ;
 * 2. les favorites ;
 * 3. toutes les autres.
 * Une carte dont un magasin est à moins d'un kilomètre (OpenStreetMap) reste
 * dans son groupe, avec la distance du magasin.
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

        // Seuls les lieux associés font remonter une carte : on y est. Un magasin
        // trouvé sur OpenStreetMap laisse la carte à sa place, avec sa distance.
        val proches = cartes.filter { it.id in distances }.sortedBy { distances[it.id] }
        val reste = cartes.filter { it.id !in distances }
        val parMagasin = if (position == null) emptyMap() else magasins.filterKeys { it !in distances }
        return listOf(
            Section("À proximité", proches, distances.mapValues { it.value.toInt() }),
            Section("Favoris", reste.filter { it.favori }.sortedWith(alphabetique), parMagasin, parMagasin.keys),
            Section(
                "Ordre alphabétique",
                reste.filterNot { it.favori }.sortedWith(alphabetique),
                parMagasin,
                parMagasin.keys,
            ),
        ).filter { it.cartes.isNotEmpty() }
    }
}
