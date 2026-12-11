/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.4.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cgexcel.fidelo.ui.FideloNavigation
import com.cgexcel.fidelo.ui.theme.FideloTheme

/** L'unique « fenêtre » Android de l'application ; tout le reste est en Compose. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Barre d'état transparente à icônes blanches, au-dessus de la barre rouge.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            FideloTheme {
                FideloNavigation()
            }
        }
    }

    /** À chaque ouverture (ou retour) de l'application : un relevé de position. */
    override fun onStart() {
        super.onStart()
        (application as FideloApp).releverPosition()
    }
}
