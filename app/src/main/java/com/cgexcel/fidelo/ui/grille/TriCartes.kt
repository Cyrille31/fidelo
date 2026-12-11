/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.1.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.grille

import com.cgexcel.fidelo.data.Carte
import java.text.Collator
import java.util.Locale

/**
 * Ordre d'affichage de la grille.
 *
 * Étape 1 : les favorites d'abord, puis toutes les autres par ordre
 * alphabétique « à la française » (É rangé avec E, majuscules ignorées).
 * L'étape 3 ajoutera devant les cartes du magasin où l'on se trouve.
 */
object TriCartes {

    fun trier(cartes: List<Carte>): List<Carte> {
        val collator = Collator.getInstance(Locale.FRENCH).apply { strength = Collator.SECONDARY }
        return cartes.sortedWith(
            compareByDescending<Carte> { it.favori }
                .thenComparator { a, b -> collator.compare(a.nom, b.nom) },
        )
    }
}
