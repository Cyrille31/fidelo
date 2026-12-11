/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.2.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.data

import kotlinx.coroutines.flow.Flow

/**
 * Point d'entrée unique des écrans vers les données. Il masque les détails
 * (base, fichiers images) : les écrans ne parlent qu'à lui.
 */
class CarteRepository(private val dao: CarteDao, val images: ImageStore) {

    val cartes: Flow<List<Carte>> = dao.observerToutes()

    fun carte(id: Long): Flow<Carte?> = dao.observer(id)

    suspend fun ajouter(carte: Carte): Long = dao.inserer(carte)

    suspend fun modifier(carte: Carte) = dao.modifier(carte)

    /** Supprime la carte, ses lieux et ses fichiers images. */
    suspend fun supprimer(id: Long) {
        val carte = dao.lire(id) ?: return
        dao.supprimer(id)
        images.supprimer(carte.cheminRecto)
        images.supprimer(carte.cheminPhotoCode)
    }
}
