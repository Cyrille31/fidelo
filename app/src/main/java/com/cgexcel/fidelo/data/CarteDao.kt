/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.2.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Les requêtes SQL sur les cartes. Room écrit lui-même le code d'exécution
 * et vérifie chaque requête à la compilation.
 *
 * Un [Flow] est un flux de résultats : l'écran qui l'observe est
 * automatiquement rafraîchi à chaque modification de la table.
 */
@Dao
abstract class CarteDao {

    @Query("SELECT * FROM cartes")
    abstract fun observerToutes(): Flow<List<Carte>>

    @Query("SELECT * FROM cartes WHERE id = :id")
    abstract fun observer(id: Long): Flow<Carte?>

    @Query("SELECT * FROM cartes WHERE id = :id")
    abstract suspend fun lire(id: Long): Carte?

    @Insert
    abstract suspend fun inserer(carte: Carte): Long

    @Update
    abstract suspend fun modifier(carte: Carte)

    @Query("DELETE FROM lieux WHERE carte_id = :carteId")
    protected abstract suspend fun supprimerLieuxDe(carteId: Long)

    @Query("DELETE FROM cartes WHERE id = :id")
    protected abstract suspend fun supprimerCarteSeule(id: Long)

    /** Supprime la carte et ses lieux, en une seule opération indivisible. */
    @Transaction
    open suspend fun supprimer(id: Long) {
        supprimerLieuxDe(id)
        supprimerCarteSeule(id)
    }
}
