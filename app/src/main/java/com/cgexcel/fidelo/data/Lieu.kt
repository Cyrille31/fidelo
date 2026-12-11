/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.4.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Un lieu associé à une carte : un disque de centre (latitude, longitude)
 * et de rayon donné. Une carte peut en avoir zéro, un ou plusieurs.
 */
@Entity(
    tableName = "lieux",
    foreignKeys = [
        ForeignKey(
            entity = Carte::class,
            parentColumns = ["id"],
            childColumns = ["carte_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("carte_id")],
)
data class Lieu(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "carte_id")
    val carteId: Long,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "rayon_m")
    val rayonMetres: Int = 150,
    val libelle: String? = null,
)
