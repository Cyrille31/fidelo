/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.creation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cgexcel.fidelo.barcode.BarcodeRenderer
import com.cgexcel.fidelo.barcode.FormatCode
import com.cgexcel.fidelo.ui.BarreFidelo
import com.cgexcel.fidelo.ui.AutresSourcesLogo
import com.cgexcel.fidelo.ui.CarteLogo
import com.cgexcel.fidelo.ui.couleurDe
import com.cgexcel.fidelo.ui.initialesDe
import com.cgexcel.fidelo.ui.EtatLogos
import com.cgexcel.fidelo.ui.CodeBarres
import com.cgexcel.fidelo.ui.ImageLocale
import com.cgexcel.fidelo.ui.RATIO_CARTE
import com.cgexcel.fidelo.ui.fideloViewModel

/**
 * Création d'une carte, en quatre temps : code-barres, recto, nom, commentaire.
 * Le bouton retour d'Android ramène à l'étape précédente.
 */
@Composable
fun CreationScreen(onQuitter: () -> Unit, onCree: (Long, Boolean) -> Unit) {
    val vm = fideloViewModel { CreationViewModel(it.depot) }
    val etape by vm.etape.collectAsState()
    val brouillon by vm.brouillon.collectAsState()
    val idCree by vm.idCree.collectAsState()
    LaunchedEffect(idCree) { idCree?.let { onCree(it, vm.retoucherApres.value) } }

    val retour = { if (!vm.retour()) onQuitter() }
    BackHandler(onBack = retour)

    Scaffold(topBar = { BarreFidelo(etape.titre, onRetour = retour) }) { marges ->
        Box(Modifier.padding(marges).fillMaxSize()) {
            when (etape) {
                Etape.SCAN -> EtapeScan(onLu = vm::codeLu, onManuel = vm::saisieManuelle, onImage = vm::codeDepuisImage)
                Etape.SAISIE -> EtapeSaisie(
                    valeurInitiale = brouillon.valeur,
                    formatInitial = brouillon.format,
                    alerte = brouillon.alerte,
                    bouton = "Continuer",
                    onValider = vm::codeSaisi,
                    onPhoto = vm::photographierCode,
                )
                Etape.PHOTO_CODE -> EtapePhoto(
                    titre = "Dernier recours : photographiez le code-barres",
                    detail = "Bien net et bien droit. La photo sera présentée telle quelle en caisse : " +
                        "sa lecture sera moins fiable qu'un code régénéré.",
                    ratio = null,
                    onPhoto = vm::photoCode,
                )
                Etape.RECTO -> EtapeRecto(brouillon, vm)
                Etape.NOM -> EtapeTexte(
                    valeur = brouillon.nom,
                    onChange = vm::nom,
                    etiquette = "Nom de l'enseigne",
                    bouton = "Continuer",
                    boutonActif = brouillon.nom.isNotBlank(),
                    multiligne = false,
                    onValider = vm::apresNom,
                )
                Etape.LOGO -> EtapeLogo(brouillon.nom, vm)
                Etape.COMMENTAIRE -> EtapeTexte(
                    valeur = brouillon.commentaire,
                    onChange = vm::commentaire,
                    etiquette = "Commentaire (facultatif)",
                    bouton = "Enregistrer la carte",
                    boutonActif = true,
                    multiligne = true,
                    onValider = { vm.enregistrer() },
                    enTete = { ApercuCarte(brouillon, vm) },
                )
            }
        }
    }
}

/** Saisie (ou correction) du numéro et du format, avec le dernier recours photo. */
@Composable
internal fun EtapeSaisie(
    valeurInitiale: String,
    formatInitial: FormatCode?,
    alerte: String?,
    bouton: String,
    onValider: (String, FormatCode) -> Unit,
    onPhoto: () -> Unit,
    enTete: @Composable () -> Unit = {},
) {
    var saisie by rememberSaveable { mutableStateOf(valeurInitiale) }
    var nomFormat by rememberSaveable {
        mutableStateOf((formatInitial ?: FormatCode.deviner(valeurInitiale) ?: FormatCode.EAN_13).name)
    }
    // Format deviné d'après le numéro tant que l'utilisateur n'en a pas choisi un lui-même.
    var auto by rememberSaveable { mutableStateOf(formatInitial == null) }
    val format = FormatCode.depuisNom(nomFormat) ?: FormatCode.EAN_13
    val valeur = CreationViewModel.normaliser(saisie, format)
    val erreur = if (valeur.isEmpty()) null else BarcodeRenderer.verifier(valeur, format)

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        enTete()
        alerte?.let {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp)) {
                Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        OutlinedTextField(
            value = saisie,
            onValueChange = {
                saisie = it
                if (auto) FormatCode.deviner(it)?.let { f -> nomFormat = f.name }
            },
            label = { Text("Numéro de la carte") },
            singleLine = true,
            isError = erreur != null,
            supportingText = {
                Text(
                    erreur ?: when {
                        !auto -> "${format.libelle} : ${format.aide}"
                        format == FormatCode.UPC_A -> "Format choisi d'après le numéro : UPC-A, rangé en EAN-13 avec un 0 devant"
                        else -> "Format choisi d'après le numéro : ${format.libelle}"
                    },
                )
            },
            keyboardOptions = KeyboardOptions(
                // En automatique, le clavier complet permet aussi les numéros avec des lettres.
                keyboardType = if (!auto && format.numerique) KeyboardType.Number else KeyboardType.Ascii,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        SelecteurFormat(
            format,
            auto = auto,
            onAuto = {
                auto = true
                FormatCode.deviner(saisie)?.let { f -> nomFormat = f.name }
            },
            onChoix = {
                auto = false
                nomFormat = it.name
            },
        )
        if (valeur.isNotEmpty() && erreur == null) {
            Text("Aperçu", style = MaterialTheme.typography.labelLarge)
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                CodeBarres(valeur, format, Modifier.padding(16.dp))
            }
        }
        Button(
            onClick = {
                val (v, f) = FormatCode.canonique(valeur, format)
                onValider(v, f)
            },
            enabled = valeur.isNotEmpty() && erreur == null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(bouton) }

        Spacer(Modifier.padding(4.dp))
        HorizontalDivider()
        Text("Rien n'y fait ?", style = MaterialTheme.typography.titleSmall)
        Text(
            "En dernier recours, Fidélo peut conserver une photo du code-barres. Elle sera " +
                "présentée telle quelle en caisse, avec une qualité moindre qu'un code régénéré.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(onClick = onPhoto, modifier = Modifier.fillMaxWidth()) {
            Text("Garder une photo du code-barres")
        }
    }
}

/** Recto : photo cadrée, image de la galerie, ou rien. */
@Composable
private fun EtapeRecto(brouillon: Brouillon, vm: CreationViewModel) {
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::imageChoisie)
    }
    val choisirImage = { galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val recto = brouillon.cheminRecto

    if (recto == null) {
        EtapePhoto(
            titre = "Photographiez le recto de la carte",
            detail = "Placez la carte dans le cadre. Carte sans support physique ? " +
                "Choisissez plutôt une image de la galerie ou de Google Photos.",
            ratio = RATIO_CARTE,
            onPhoto = vm::photoRecto,
        ) {
            FilledTonalButton(onClick = choisirImage) { Text("Galerie…") }
            FilledTonalButton(onClick = vm::versNom) { Text("Passer") }
        }
    } else {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ImageLocale(
                recto,
                largeurMax = 1200,
                modifier = Modifier.fillMaxWidth().aspectRatio(RATIO_CARTE).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop,
                description = "Recto de la carte",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = vm::reprendreRecto, modifier = Modifier.weight(1f)) { Text("Reprendre") }
                Button(onClick = vm::versNom, modifier = Modifier.weight(1f)) { Text("Continuer") }
            }
        }
    }
}

/** Choix du logo de l'enseigne parmi ceux trouvés sur Internet. */
@Composable
private fun EtapeLogo(nom: String, vm: CreationViewModel) {
    val etat by vm.logos.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val e = etat
        when (e) {
            EtatLogos.Recherche -> Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Text("Recherche du logo de « ${nom.trim()} »…")
            }
            is EtatLogos.Aucun -> Text(e.message)
            is EtatLogos.Trouves -> {
                Text("Touchez le bon logo :", style = MaterialTheme.typography.titleMedium)
                e.logos.forEach { logo -> CarteLogo(logo, onClick = { vm.choisirLogo(logo) }) }
                Text(
                    "Logos issus de Wikidata, de Wikimedia Commons ou du site de l'enseigne.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (e !is EtatLogos.Recherche) AutresSourcesLogo(nom, onImage = vm::logoChoisi)
        OutlinedButton(onClick = vm::versCommentaire, modifier = Modifier.fillMaxWidth()) {
            Text("Passer, sans logo")
        }
    }
}

/** Saisie d'un texte (nom ou commentaire) avec un bouton de validation. */
@Composable
private fun EtapeTexte(
    valeur: String,
    onChange: (String) -> Unit,
    etiquette: String,
    bouton: String,
    boutonActif: Boolean,
    multiligne: Boolean,
    onValider: () -> Unit,
    enTete: @Composable () -> Unit = {},
) {
    val focus = remember { FocusRequester() }
    // Le clavier ne s'ouvre d'office que pour le nom : au commentaire, il cacherait l'aperçu.
    LaunchedEffect(Unit) { if (!multiligne) focus.requestFocus() }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        enTete()
        OutlinedTextField(
            value = valeur,
            onValueChange = onChange,
            label = { Text(etiquette) },
            singleLine = !multiligne,
            minLines = if (multiligne) 3 else 1,
            keyboardOptions = KeyboardOptions(
                capitalization = if (multiligne) KeyboardCapitalization.Sentences else KeyboardCapitalization.Words,
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        Button(onClick = onValider, enabled = boutonActif, modifier = Modifier.fillMaxWidth()) { Text(bouton) }
    }
}

/**
 * Aperçu de la future tuile, avant l'enregistrement : l'image telle qu'elle
 * apparaîtra, avec de quoi la recadrer, la changer ou chercher un autre logo.
 */
@Composable
private fun ApercuCarte(brouillon: Brouillon, vm: CreationViewModel) {
    Text("Aperçu de la carte", style = MaterialTheme.typography.titleMedium)
    Box(
        Modifier.fillMaxWidth(0.7f).aspectRatio(RATIO_CARTE).clip(RoundedCornerShape(12.dp))
            .background(couleurDe(brouillon.nom)),
        contentAlignment = Alignment.Center,
    ) {
        val chemin = brouillon.cheminRecto
        if (chemin != null) {
            ImageLocale(chemin, 800, Modifier.fillMaxSize(), description = brouillon.nom)
        } else {
            Text(initialesDe(brouillon.nom), color = Color.White, style = MaterialTheme.typography.headlineMedium)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (brouillon.cheminRecto != null) {
            OutlinedButton(onClick = { vm.enregistrer(retoucher = true) }, modifier = Modifier.weight(1f)) {
                Text("Recadrer…")
            }
        }
        OutlinedButton(onClick = vm::changerImage, modifier = Modifier.weight(1f)) {
            Text(if (brouillon.cheminRecto != null) "Changer d'image" else "Ajouter une image")
        }
    }
    OutlinedButton(onClick = vm::versLogos, modifier = Modifier.fillMaxWidth()) {
        Text("Chercher un logo sur Internet")
    }
    if (brouillon.cheminRecto != null) {
        Text(
            "« Recadrer… » enregistre la carte puis ouvre la retouche de l'image.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Bouton qui déroule la liste des onze formats. */
@Composable
private fun SelecteurFormat(format: FormatCode, auto: Boolean, onAuto: () -> Unit, onChoix: (FormatCode) -> Unit) {
    var ouvert by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { ouvert = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Format : ${format.libelle}" + if (auto) " (automatique)" else "", Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = ouvert, onDismissRequest = { ouvert = false }) {
            DropdownMenuItem(
                text = { Text("Automatique (d'après le numéro)") },
                onClick = {
                    onAuto()
                    ouvert = false
                },
            )
            FormatCode.entries.forEach { f ->
                DropdownMenuItem(
                    text = { Text(f.libelle) },
                    onClick = {
                        onChoix(f)
                        ouvert = false
                    },
                )
            }
        }
    }
}
