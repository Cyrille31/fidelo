/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.3.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * La base SQLite de l'application (fichier « fidelo.db » du stockage privé).
 *
 * Le numéro de version augmentera à chaque changement de structure ; une
 * « migration » écrite à la main fera alors passer les données existantes
 * d'une structure à l'autre sans rien perdre.
 */
@Database(entities = [Carte::class, Lieu::class], version = 1, exportSchema = false)
abstract class FideloDatabase : RoomDatabase() {

    abstract fun carteDao(): CarteDao

    abstract fun lieuDao(): LieuDao

    companion object {
        fun creer(context: Context): FideloDatabase =
            Room.databaseBuilder(context, FideloDatabase::class.java, "fidelo.db").build()
    }
}
