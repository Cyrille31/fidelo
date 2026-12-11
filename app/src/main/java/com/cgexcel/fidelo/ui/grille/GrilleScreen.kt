/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.2.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.grille

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.ui.BarreFidelo
import com.cgexcel.fidelo.ui.ImageLocale
import com.cgexcel.fidelo.ui.RATIO_CARTE
import com.cgexcel.fidelo.ui.couleurDe
import com.cgexcel.fidelo.ui.fideloViewModel
import com.cgexcel.fidelo.ui.initialesDe
import com.cgexcel.fidelo.ui.theme.RougeFidelo

/** Écran principal : la grille des cartes. */
@Composable
fun GrilleScreen(onOuvrir: (Long) -> Unit, onAjouter: () -> Unit) {
    val vm = fideloViewModel { GrilleViewModel(it) }
    val cartes by vm.cartes.collectAsState()

    Scaffold(
        topBar = { BarreFidelo("Fidélo") },
        floatingActionButton = {
            FloatingActionButton(onClick = onAjouter, containerColor = RougeFidelo, contentColor = Color.White) {
                Icon(Icons.Filled.Add, contentDescription = "Ajouter une carte")
            }
        },
    ) { marges ->
        val liste = cartes
        when {
            liste == null -> Box(Modifier.padding(marges))
            liste.isEmpty() -> Box(
                Modifier.padding(marges).fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Aucune carte pour l'instant.\nTouchez + pour ajouter votre première carte.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            else -> BoxWithConstraints(Modifier.padding(marges).fillMaxSize()) {
                // 2 colonnes sur un téléphone en portrait, 3 au-delà.
                val colonnes = if (maxWidth < 600.dp) 2 else 3
                LazyVerticalGrid(
                    columns = GridCells.Fixed(colonnes),
                    contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 88.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(liste, key = { it.id }) { carte ->
                        TuileCarte(carte, onClick = { onOuvrir(carte.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TuileCarte(carte: Carte, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(RATIO_CARTE)
                .clip(RoundedCornerShape(12.dp))
                .background(couleurDe(carte.nom)),
            contentAlignment = Alignment.Center,
        ) {
            // Initiales sur fond coloré, recouvertes par l'image du recto s'il y en a une.
            Text(
                initialesDe(carte.nom),
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            carte.cheminRecto?.let {
                ImageLocale(it, largeurMax = 600, modifier = Modifier.matchParentSize())
            }
            if (carte.favori) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = "Favorite",
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            carte.nom,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
