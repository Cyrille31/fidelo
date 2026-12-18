/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.6.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cgexcel.fidelo.ui.apropos.AProposScreen
import com.cgexcel.fidelo.ui.code.CodeScreen
import com.cgexcel.fidelo.ui.creation.CreationScreen
import com.cgexcel.fidelo.ui.fiche.FicheScreen
import com.cgexcel.fidelo.ui.grille.GrilleScreen
import com.cgexcel.fidelo.ui.retouche.RetoucheScreen

/**
 * Le plan de l'application : chaque écran a une adresse (« grille »,
 * « fiche/12 »…) et la navigation passe de l'une à l'autre.
 */
@Composable
fun FideloNavigation() {
    val nav = rememberNavController()

    NavHost(navController = nav, startDestination = "grille") {
        composable("grille") { entree ->
            GrilleScreen(
                onOuvrir = { id -> if (entree.actif()) nav.navigate("fiche/$id") },
                onAjouter = { if (entree.actif()) nav.navigate("nouvelle") },
                onAPropos = { if (entree.actif()) nav.navigate("apropos") },
            )
        }
        composable(
            "fiche/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entree ->
            FicheScreen(
                id = entree.arguments?.getLong("id") ?: 0L,
                onRetour = { if (entree.actif()) nav.popBackStack() },
                onRetoucher = { id -> if (entree.actif()) nav.navigate("retouche/$id") },
                onModifierCode = { id -> if (entree.actif()) nav.navigate("code/$id") },
            )
        }
        composable(
            "code/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entree ->
            CodeScreen(
                id = entree.arguments?.getLong("id") ?: 0L,
                onRetour = { if (entree.actif()) nav.popBackStack() },
            )
        }
        composable(
            "retouche/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entree ->
            RetoucheScreen(
                id = entree.arguments?.getLong("id") ?: 0L,
                onRetour = { if (entree.actif()) nav.popBackStack() },
            )
        }
        composable("apropos") { entree ->
            AProposScreen(onRetour = { if (entree.actif()) nav.popBackStack() })
        }
        composable("nouvelle") { entree ->
            CreationScreen(
                onQuitter = { if (entree.actif()) nav.popBackStack() },
                onCree = { id, retoucher ->
                    // On remplace l'écran de création par la fiche de la carte créée,
                    // et l'on ouvre la retouche par-dessus si elle a été demandée.
                    nav.navigate("fiche/$id") { popUpTo("grille") }
                    if (retoucher) nav.navigate("retouche/$id")
                },
            )
        }
    }
}

/**
 * Vrai si l'écran est au premier plan. Évite qu'un double appui rapide
 * n'ouvre deux fois le même écran ou ne revienne en arrière deux fois.
 */
private fun NavBackStackEntry.actif(): Boolean = lifecycle.currentState == Lifecycle.State.RESUMED
