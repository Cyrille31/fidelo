/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.3.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.data

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow

/**
 * Point d'entrée unique des écrans vers les données. Il masque les détails
 * (base, fichiers images) : les écrans ne parlent qu'à lui.
 */
class CarteRepository(
    private val dao: CarteDao,
    private val lieuDao: LieuDao,
    val images: ImageStore,
) {

    val cartes: Flow<List<Carte>> = dao.observerToutes()

    /** Tous les lieux de toutes les cartes, pour le tri géographique. */
    val lieux: Flow<List<Lieu>> = lieuDao.observerTous()

    fun carte(id: Long): Flow<Carte?> = dao.observer(id)

    fun lieuxDe(carteId: Long): Flow<List<Lieu>> = lieuDao.observerDe(carteId)

    suspend fun ajouter(carte: Carte): Long = dao.inserer(carte)

    suspend fun modifier(carte: Carte) = dao.modifier(carte)

    suspend fun basculerFavori(carte: Carte) = dao.modifier(carte.copy(favori = !carte.favori))

    /** Remplace le commentaire ; un texte vide ou null l'efface. */
    suspend fun changerCommentaire(carte: Carte, texte: String?) =
        dao.modifier(carte.copy(commentaire = texte?.trim()?.ifEmpty { null }))

    /** Remplace l'image du recto et efface l'ancienne. */
    suspend fun remplacerRecto(carte: Carte, image: Bitmap) {
        val chemin = images.enregistrer(image, "recto")
        dao.modifier(carte.copy(cheminRecto = chemin))
        images.supprimer(carte.cheminRecto)
    }

    suspend fun ajouterLieu(lieu: Lieu): Long = lieuDao.inserer(lieu)

    suspend fun modifierLieu(lieu: Lieu) = lieuDao.modifier(lieu)

    suspend fun supprimerLieu(lieu: Lieu) = lieuDao.supprimer(lieu)

    /** Supprime la carte, ses lieux et ses fichiers images. */
    suspend fun supprimer(id: Long) {
        val carte = dao.lire(id) ?: return
        dao.supprimer(id)
        images.supprimer(carte.cheminRecto)
        images.supprimer(carte.cheminPhotoCode)
    }
}
