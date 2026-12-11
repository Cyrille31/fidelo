/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.4.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Les requêtes SQL sur les lieux associés aux cartes. */
@Dao
interface LieuDao {

    @Query("SELECT * FROM lieux")
    fun observerTous(): Flow<List<Lieu>>

    @Query("SELECT * FROM lieux")
    suspend fun tous(): List<Lieu>

    @Query("SELECT * FROM lieux WHERE carte_id = :carteId ORDER BY id")
    fun observerDe(carteId: Long): Flow<List<Lieu>>

    @Insert
    suspend fun inserer(lieu: Lieu): Long

    @Insert
    suspend fun insererTous(lieux: List<Lieu>)

    @Update
    suspend fun modifier(lieu: Lieu)

    @Delete
    suspend fun supprimer(lieu: Lieu)
}
