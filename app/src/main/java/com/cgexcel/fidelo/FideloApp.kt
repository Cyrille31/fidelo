/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.2.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo

import android.app.Application
import com.cgexcel.fidelo.data.CarteRepository
import com.cgexcel.fidelo.data.FideloDatabase
import com.cgexcel.fidelo.data.ImageStore

/**
 * L'objet « application », créé une seule fois au lancement. Il détient la
 * base et le dépôt de données, partagés par tous les écrans. C'est notre
 * injection de dépendances « à la main », sans bibliothèque dédiée.
 */
class FideloApp : Application() {

    private val base by lazy { FideloDatabase.creer(this) }

    val depot by lazy { CarteRepository(base.carteDao(), ImageStore(this)) }
}
