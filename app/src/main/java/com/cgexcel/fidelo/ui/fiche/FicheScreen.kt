/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.8.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.fiche

import android.Manifest
import android.widget.Toast
import android.net.Uri
import android.content.Intent
import android.content.Context
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.ui.platform.LocalContext
import com.cgexcel.fidelo.reseau.Magasin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cgexcel.fidelo.barcode.FormatCode
import com.cgexcel.fidelo.data.Carte
import com.cgexcel.fidelo.data.Lieu
import com.cgexcel.fidelo.location.distanceMetres
import com.cgexcel.fidelo.ui.BarreFidelo
import com.cgexcel.fidelo.ui.AutresSourcesLogo
import com.cgexcel.fidelo.ui.CarteLogo
import com.cgexcel.fidelo.ui.numeroLisible
import com.cgexcel.fidelo.ui.CodeBarres
import com.cgexcel.fidelo.ui.DialogueTexte
import com.cgexcel.fidelo.ui.EtatLogos
import com.cgexcel.fidelo.ui.ImageLocale
import com.cgexcel.fidelo.ui.fideloApp
import com.cgexcel.fidelo.ui.fideloViewModel
import com.cgexcel.fidelo.ui.theme.RougeFidelo
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Fiche d'une carte : le code-barres en grand, à luminosité maximale, puis
 * le nom, le commentaire, le favori et les lieux associés.
 */
@Composable
fun FicheScreen(id: Long, onRetour: () -> Unit, onRetoucher: (Long) -> Unit, onModifierCode: (Long) -> Unit) {
    val vm = fideloViewModel { FicheViewModel(it, id) }
    val app = fideloApp()
    val context = LocalContext.current
    val carte by vm.carte.collectAsState()
    val lieux by vm.lieux.collectAsState()
    val etatLieu by vm.etatLieu.collectAsState()
    val logos by vm.logos.collectAsState()
    val magasins by vm.magasins.collectAsState()
    val ici by app.position.collectAsState()

    val bandeau = remember { SnackbarHostState() }
    val portee = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.messages.collect { bandeau.showSnackbar(it) } }

    var menu by remember { mutableStateOf(false) }
    var renommage by remember { mutableStateOf(false) }
    var confirmerSuppression by remember { mutableStateOf(false) }
    var commentaireVisible by remember { mutableStateOf(false) }
    var editionCommentaire by remember { mutableStateOf(false) }
    var confirmerEffacement by remember { mutableStateOf(false) }
    var lieuARenommer by remember { mutableStateOf<Lieu?>(null) }
    // Un lieu vient d'être associé : on propose aussitôt de le nommer (localité pré-remplie).
    LaunchedEffect(Unit) { vm.lieuANommer.collect { lieuARenommer = it } }
    var lieuASupprimer by remember { mutableStateOf<Lieu?>(null) }

    // Demande d'accès à la position, si elle n'a pas encore été accordée.
    val demandePosition = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) {
            vm.associerLieu()
        } else {
            portee.launch { bandeau.showSnackbar("Sans accès à la position, impossible d'associer un lieu.") }
        }
    }

    LuminositeMaximale()
    RotationBloquee()

    Scaffold(
        topBar = {
            BarreFidelo(carte?.nom ?: "", onRetour = onRetour) {
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Plus d'actions")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Modifier l'image") },
                            onClick = {
                                menu = false
                                onRetoucher(id)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Modifier le code-barres") },
                            onClick = {
                                menu = false
                                onModifierCode(id)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Renommer la carte") },
                            onClick = {
                                menu = false
                                renommage = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Chercher le logo") },
                            onClick = {
                                menu = false
                                vm.chercherLogo()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Supprimer la carte") },
                            onClick = {
                                menu = false
                                confirmerSuppression = true
                            },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(bandeau) },
    ) { marges ->
        val c = carte ?: return@Scaffold
        Column(
            Modifier.padding(marges).fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ZoneCode(c)
            Text(
                c.nom,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Commentaire : révélé à la demande, puis modifiable ou supprimable.
                val commentaire = c.commentaire
                when {
                    commentaire == null -> OutlinedButton(
                        onClick = { editionCommentaire = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Ajouter un commentaire") }
                    !commentaireVisible -> OutlinedButton(
                        onClick = { commentaireVisible = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Afficher le commentaire") }
                    else -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(commentaire, Modifier.padding(12.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editionCommentaire = true }, modifier = Modifier.weight(1f)) {
                                Text("Modifier")
                            }
                            OutlinedButton(onClick = { confirmerEffacement = true }, modifier = Modifier.weight(1f)) {
                                Text("Supprimer")
                            }
                        }
                    }
                }

                OutlinedButton(onClick = vm::basculerFavori, modifier = Modifier.fillMaxWidth()) {
                    Icon(
                        if (c.favori) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = null,
                        tint = RougeFidelo,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (c.favori) "Retirer des favoris" else "Ajouter aux favoris")
                }

                OutlinedButton(
                    onClick = {
                        if (app.localisateur.autorise()) {
                            vm.associerLieu()
                        } else {
                            demandePosition.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                            )
                        }
                    },
                    enabled = etatLieu == EtatLieu.Repos,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (etatLieu == EtatLieu.Releve) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Localisation en cours…")
                    } else {
                        Icon(Icons.Filled.Place, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Associer ce lieu")
                    }
                }

                // Magasins trouvés près d'ici, sauf ceux déjà associés (un lieu à moins de 100 m).
                val nouveaux = magasins.filter { m ->
                    lieux.none { distanceMetres(it.latitude, it.longitude, m.latitude, m.longitude) < 100 }
                }
                if (nouveaux.isNotEmpty()) {
                    Text(
                        "Magasins proches",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    nouveaux.forEach { m ->
                        LigneMagasin(
                            magasin = m,
                            onCarte = { ouvrirCarte(context, m) },
                            onAssocier = { vm.associerMagasin(m) },
                        )
                    }
                    Text(
                        "D'après OpenStreetMap. Touchez un magasin pour l'ouvrir dans votre application de cartes.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                if (lieux.isNotEmpty()) {
                    Text(
                        "Lieux associés",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    lieux.forEachIndexed { rang, lieu ->
                        val distance = ici?.let {
                            distanceMetres(it.latitude, it.longitude, lieu.latitude, lieu.longitude).roundToInt()
                        }
                        LigneLieu(
                            lieu = lieu,
                            rang = rang,
                            distance = distance,
                            onRenommer = { lieuARenommer = lieu },
                            onSupprimer = { lieuASupprimer = lieu },
                        )
                    }
                }
            }
        }
    }

    // --- Fenêtres de dialogue ------------------------------------------------

    if (renommage) {
        DialogueTexte(
            titre = "Renommer la carte",
            valeurInitiale = carte?.nom ?: "",
            etiquette = "Nom de l'enseigne",
            multiligne = false,
            onValider = {
                renommage = false
                vm.renommer(it)
            },
            onAnnuler = { renommage = false },
        )
    }

    if (editionCommentaire) {
        DialogueTexte(
            titre = "Commentaire",
            valeurInitiale = carte?.commentaire ?: "",
            etiquette = "Commentaire",
            multiligne = true,
            onValider = {
                editionCommentaire = false
                commentaireVisible = true
                vm.changerCommentaire(it)
            },
            onAnnuler = { editionCommentaire = false },
        )
    }

    if (confirmerEffacement) {
        Confirmation(
            titre = "Supprimer le commentaire ?",
            texte = "Le commentaire sera effacé.",
            bouton = "Supprimer",
            onOui = {
                confirmerEffacement = false
                commentaireVisible = false
                vm.changerCommentaire(null)
            },
            onNon = { confirmerEffacement = false },
        )
    }

    when (val e = etatLieu) {
        is EtatLieu.Proche -> Confirmation(
            titre = "Lieu déjà associé",
            texte = "Un lieu de cette carte se trouve déjà à ${e.distance} m d'ici. L'associer quand même ?",
            bouton = "Associer quand même",
            onOui = { vm.confirmerLieu(e.position) },
            onNon = vm::annulerLieu,
        )
        is EtatLieu.Imprecise -> Confirmation(
            titre = "Position imprécise",
            texte = "La position n'est connue qu'à ± ${e.position.accuracy.roundToInt()} m près. " +
                "Vous pouvez réessayer près d'une fenêtre ou dehors. L'associer quand même ?",
            bouton = "Associer quand même",
            onOui = { vm.confirmerLieu(e.position) },
            onNon = vm::annulerLieu,
        )
        else -> Unit
    }

    lieuARenommer?.let { lieu ->
        DialogueTexte(
            titre = "Nom du lieu",
            valeurInitiale = lieu.libelle ?: "",
            etiquette = "Par exemple : centre commercial",
            multiligne = false,
            onValider = {
                lieuARenommer = null
                vm.renommerLieu(lieu, it)
            },
            onAnnuler = { lieuARenommer = null },
        )
    }

    lieuASupprimer?.let { lieu ->
        Confirmation(
            titre = "Supprimer ce lieu ?",
            texte = "La carte ne sera plus proposée en tête à cet endroit.",
            bouton = "Supprimer",
            onOui = {
                lieuASupprimer = null
                vm.supprimerLieu(lieu)
            },
            onNon = { lieuASupprimer = null },
        )
    }

    logos?.let { etat ->
        AlertDialog(
            onDismissRequest = vm::fermerLogos,
            title = { Text("Logo de « ${carte?.nom ?: ""} »") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (etat) {
                        EtatLogos.Recherche -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Recherche en cours…")
                        }
                        is EtatLogos.Aucun -> Text(etat.message)
                        is EtatLogos.Trouves -> {
                            Text("Touchez le bon logo : il remplacera l'image actuelle.")
                            etat.logos.forEach { logo -> CarteLogo(logo, onClick = { vm.choisirLogo(logo) }) }
                        }
                    }
                    if (etat !is EtatLogos.Recherche) AutresSourcesLogo(carte?.nom ?: "", onImage = vm::logoChoisi)
                }
            },
            confirmButton = { TextButton(onClick = vm::fermerLogos) { Text("Fermer") } },
        )
    }

    if (confirmerSuppression) {
        Confirmation(
            titre = "Supprimer cette carte ?",
            texte = "La carte « ${carte?.nom ?: ""} » sera définitivement effacée, avec ses lieux.",
            bouton = "Supprimer",
            onOui = {
                confirmerSuppression = false
                vm.supprimer(onRetour)
            },
            onNon = { confirmerSuppression = false },
        )
    }
}

/** Une ligne de la liste des lieux : nom, rayon, distance actuelle, suppression. */
@Composable
private fun LigneLieu(lieu: Lieu, rang: Int, distance: Int?, onRenommer: () -> Unit, onSupprimer: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Place, contentDescription = null, tint = RougeFidelo)
        Column(
            Modifier.weight(1f).clickable(onClick = onRenommer).padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(lieu.libelle ?: "Lieu ${rang + 1} (toucher pour nommer)")
            val details = buildString {
                append("Rayon ${lieu.rayonMetres} m · ")
                append(String.format(Locale.FRANCE, "%.5f, %.5f", lieu.latitude, lieu.longitude))
                if (distance != null) append(" · à $distance m d'ici")
            }
            Text(details, style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = onSupprimer) {
            Icon(Icons.Filled.Delete, contentDescription = "Supprimer ce lieu")
        }
    }
}

/** Un magasin trouvé sur OpenStreetMap : nom, adresse, distance ; « + » pour l'associer. */
@Composable
private fun LigneMagasin(magasin: Magasin, onCarte: () -> Unit, onAssocier: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = RougeFidelo)
        Column(Modifier.weight(1f).clickable(onClick = onCarte).padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(magasin.nom)
            Text(
                (magasin.adresse ?: "Adresse inconnue") + " · à ${magasin.distance} m",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        IconButton(onClick = onAssocier) {
            Icon(Icons.Filled.Add, contentDescription = "Associer ce magasin à la carte")
        }
    }
}

/** Ouvre l'application de cartes du téléphone (Google Maps, Waze…) sur le magasin. */
private fun ouvrirCarte(context: Context, m: Magasin) {
    val nom = Uri.encode(m.nom)
    val adresse = Uri.parse("geo:${m.latitude},${m.longitude}?q=${m.latitude},${m.longitude}($nom)")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, adresse))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Aucune application de cartes n'est installée.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun Confirmation(titre: String, texte: String, bouton: String, onOui: () -> Unit, onNon: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNon,
        title = { Text(titre) },
        text = { Text(texte) },
        confirmButton = { TextButton(onClick = onOui) { Text(bouton) } },
        dismissButton = { TextButton(onClick = onNon) { Text("Annuler") } },
    )
}

/** Le haut de la fiche : code régénéré en noir sur blanc pur, numéro lisible dessous. */
@Composable
private fun ZoneCode(carte: Carte) {
    Column(
        Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val format = FormatCode.depuisNom(carte.formatCode)
        val photo = carte.cheminPhotoCode
        when {
            format != null -> CodeBarres(carte.valeurCode, format)
            photo != null -> {
                ImageLocale(
                    photo,
                    largeurMax = 2000,
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.FillWidth,
                    description = "Photo du code-barres",
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Photo du code-barres : qualité moindre, la lecture en caisse peut échouer.",
                    color = Color(0xFF9A3412),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
            else -> Text("Format de code inconnu : ${carte.formatCode}", color = Color.Black)
        }
        // Le numéro en clair, utile si la caisse doit le saisir à la main.
        if (carte.valeurCode.isNotEmpty() && carte.valeurCode.length <= 40) {
            Spacer(Modifier.height(12.dp))
            Text(
                numeroLisible(carte.valeurCode),
                color = Color.Black,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        } else if (carte.valeurCode.length > 40) {
            // Contenu long (QR Code…) : affiché sur demande, pour le comparer à la carte.
            var visible by remember { mutableStateOf(false) }
            TextButton(onClick = { visible = !visible }) {
                Text(if (visible) "Masquer le contenu" else "Afficher le contenu (${carte.valeurCode.length} caractères)")
            }
            if (visible) {
                Text(
                    carte.valeurCode,
                    color = Color.Black,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
