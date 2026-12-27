/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.grille

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import java.text.Normalizer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.runtime.setValue
import com.cgexcel.fidelo.backup.Sauvegarde
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.cgexcel.fidelo.ui.fideloApp
import com.cgexcel.fidelo.ui.BarreFidelo
import com.cgexcel.fidelo.ui.ImageLocale
import com.cgexcel.fidelo.ui.RATIO_CARTE
import com.cgexcel.fidelo.ui.couleurDe
import com.cgexcel.fidelo.ui.fideloViewModel
import com.cgexcel.fidelo.ui.initialesDe
import com.cgexcel.fidelo.ui.theme.RougeFidelo

/** Écran principal : la grille des cartes. */
@Composable
fun GrilleScreen(onOuvrir: (Long) -> Unit, onAjouter: () -> Unit, onAPropos: () -> Unit) {
    val vm = fideloViewModel { GrilleViewModel(it) }
    val sections by vm.sections.collectAsState()
    val sauvegarde by vm.sauvegarde.collectAsState()
    val app = fideloApp()

    val bandeau = remember { SnackbarHostState() }
    // Message des magasins proches, affiché en haut de la grille.
    val annonce = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { bandeau.showSnackbar(it) } }
    // Message bref quand des magasins de vos enseignes sont trouvés près d'ici (une fois par découverte).
    LaunchedEffect(Unit) {
        app.magasins.collect { trouves ->
            if (trouves.isEmpty() || trouves.keys == app.magasinsAnnonces) return@collect
            app.magasinsAnnonces = trouves.keys
            val noms = trouves.values.map { it.first().nom }.distinct()
            annonce.showSnackbar(
                if (noms.size == 1) "Magasin proche : ${noms[0]}" else "Magasins proches : ${noms.take(3).joinToString(", ")}" +
                    if (noms.size > 3) "…" else "",
            )
        }
    }
    var menu by remember { mutableStateOf(false) }
    var colonnes by remember { mutableIntStateOf(app.colonnes) }
    val paysage = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Recherche par nom : null quand le champ de recherche est fermé.
    var recherche by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = recherche != null) { recherche = null }
    val focus = remember { FocusRequester() }
    LaunchedEffect(recherche != null) { if (recherche != null) focus.requestFocus() }

    // Sélecteur de fichiers d'Android : où enregistrer, quel fichier relire.
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let(vm::exporter)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::lire)
    }

    // Au tout premier lancement seulement, on demande l'accès à la position
    // (« pendant l'utilisation de l'application »). En cas de refus, on ne
    // redemande pas : le bouton « Associer ce lieu » de la fiche le fera.
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { reponses ->
        if (reponses.values.any { it }) app.releverPosition()
    }
    LaunchedEffect(Unit) {
        if (!app.localisateur.autorise() && !app.localisationDemandee) {
            app.localisationDemandee = true
            demande.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    Scaffold(
        topBar = {
            Column {
                BarreFidelo("Fidélo") {
                    IconButton(onClick = { recherche = if (recherche == null) "" else null }) {
                        Icon(Icons.Filled.Search, contentDescription = "Rechercher une carte")
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Exporter une sauvegarde") },
                                onClick = {
                                    menu = false
                                    exporter.launch(Sauvegarde.nomParDefaut())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Importer une sauvegarde") },
                                onClick = {
                                    menu = false
                                    importer.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Rechercher une mise à jour") },
                                onClick = {
                                    menu = false
                                    app.miseAJour.verifier(manuelle = true)
                                },
                            )
                            HorizontalDivider()
                            // Nombre de colonnes en portrait ; une de plus en paysage.
                            (2..4).forEach { n ->
                                DropdownMenuItem(
                                    text = { Text("$n colonnes" + if (paysage) " (${n + 1} en paysage)" else "") },
                                    leadingIcon = {
                                        if (n == colonnes) Icon(Icons.Filled.Check, contentDescription = "Choix actuel")
                                    },
                                    onClick = {
                                        menu = false
                                        colonnes = n
                                        app.colonnes = n
                                    },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("À propos") },
                                onClick = {
                                    menu = false
                                    onAPropos()
                                },
                            )
                        }
                    }
                }
                recherche?.let { texte ->
                    OutlinedTextField(
                        value = texte,
                        onValueChange = { recherche = it },
                        placeholder = { Text("Nom de l'enseigne") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { recherche = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Fermer la recherche")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).focusRequester(focus),
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(bandeau) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAjouter, containerColor = RougeFidelo, contentColor = Color.White) {
                Icon(Icons.Filled.Add, contentDescription = "Ajouter une carte")
            }
        },
    ) { marges ->
        val liste = sections?.let { filtrer(it, recherche) }
        when {
            liste == null -> Box(Modifier.padding(marges))
            liste.isEmpty() -> Box(
                Modifier.padding(marges).fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (recherche.isNullOrBlank()) {
                        "Aucune carte pour l'instant.\nTouchez + pour ajouter votre première carte."
                    } else {
                        "Aucune carte ne correspond à « ${recherche?.trim()} »."
                    },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            else -> Box(Modifier.padding(marges).fillMaxSize()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (paysage) colonnes + 1 else colonnes),
                    contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 88.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Les titres de groupe n'apparaissent que s'il y a plusieurs groupes.
                    val titres = liste.size > 1
                    liste.forEach { section ->
                        if (titres) {
                            item(key = "titre-${section.titre}", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    section.titre,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                        // Une même carte peut figurer dans deux groupes : la clé inclut le groupe.
                        items(section.cartes, key = { "${section.titre}-${it.id}" }) { carte ->
                            TuileCarte(
                                carte,
                                section.distances[carte.id],
                                magasin = carte.id in section.magasins,
                                encadree = carte.id in section.encadrees,
                                onClick = { onOuvrir(carte.id) },
                            )
                        }
                    }
                }
                SnackbarHost(annonce, Modifier.align(Alignment.TopCenter))
            }
        }
    }

    DialoguesSauvegarde(sauvegarde, vm)
}

/** Sans accents ni majuscules : « Éléphant » devient « elephant ». */
private fun simplifier(texte: String): String =
    Normalizer.normalize(texte, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

/** Ne garde que les cartes dont le nom contient le texte recherché. */
private fun filtrer(sections: List<Section>, recherche: String?): List<Section> {
    if (recherche.isNullOrBlank()) return sections
    val cle = simplifier(recherche.trim())
    return sections
        .map { s -> s.copy(cartes = s.cartes.filter { simplifier(it.nom).contains(cle) }) }
        .filter { it.cartes.isNotEmpty() }
}

@Composable
private fun TuileCarte(carte: Carte, distance: Int?, magasin: Boolean, encadree: Boolean, onClick: () -> Unit) {
    val forme = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .clip(forme)
            // Encadrée : un magasin de l'enseigne est proche (rappel dans les groupes du bas).
            .then(if (encadree) Modifier.border(2.dp, RougeFidelo, forme).padding(4.dp) else Modifier)
            .clickable(onClick = onClick),
    ) {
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
                    Icons.Filled.Favorite,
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
        if (distance != null) {
            Text(
                // « magasin » : trouvé sur OpenStreetMap, sans lieu associé à la carte.
                if (magasin) "magasin à $distance m" else "à $distance m",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Fenêtres de l'import : attente, choix remplacer / fusionner, confirmation. */
@Composable
private fun DialoguesSauvegarde(etat: EtatSauvegarde, vm: GrilleViewModel) {
    when (etat) {
        EtatSauvegarde.Repos -> Unit
        is EtatSauvegarde.Travail -> AlertDialog(
            onDismissRequest = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(etat.message)
                }
            },
            confirmButton = {},
        )
        is EtatSauvegarde.Choix -> AlertDialog(
            onDismissRequest = vm::annuler,
            title = { Text("Importer ${etat.contenu.cartes.size} carte(s)") },
            text = {
                Text(
                    "Fusionner : les cartes de la sauvegarde s'ajoutent à vos ${etat.actuelles} carte(s). " +
                        "Une carte déjà présente (même numéro) est gardée telle quelle ; seuls ses lieux " +
                        "manquants sont ajoutés.\n\n" +
                        "Remplacer : vos ${etat.actuelles} carte(s) actuelle(s) sont effacées et remplacées " +
                        "par celles de la sauvegarde.",
                )
            },
            confirmButton = { TextButton(onClick = vm::fusionner) { Text("Fusionner") } },
            dismissButton = {
                Row {
                    TextButton(onClick = vm::annuler) { Text("Annuler") }
                    TextButton(onClick = vm::demanderRemplacement) { Text("Remplacer") }
                }
            },
        )
        is EtatSauvegarde.ConfirmerRemplacement -> AlertDialog(
            onDismissRequest = vm::annuler,
            title = { Text("Tout remplacer ?") },
            text = {
                Text(
                    "Vos ${etat.actuelles} carte(s) actuelle(s), leurs lieux et leurs images seront " +
                        "définitivement effacés, puis remplacés par les ${etat.contenu.cartes.size} carte(s) " +
                        "de la sauvegarde.",
                )
            },
            confirmButton = { TextButton(onClick = vm::remplacer) { Text("Tout remplacer") } },
            dismissButton = { TextButton(onClick = vm::annuler) { Text("Annuler") } },
        )
    }
}
