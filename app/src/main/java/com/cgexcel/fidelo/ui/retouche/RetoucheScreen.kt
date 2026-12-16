/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.5.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.retouche

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.RectF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.cgexcel.fidelo.ui.BarreFidelo
import com.cgexcel.fidelo.ui.RATIO_CARTE
import com.cgexcel.fidelo.ui.fideloViewModel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Retouche de l'image d'une carte : pivoter, redresser et recadrer dans
 * Fidélo ; pour le reste (effacer, tampon, texte…), ouvrir l'image dans un
 * éditeur du téléphone.
 */
@Composable
fun RetoucheScreen(id: Long, onRetour: () -> Unit) {
    val vm = fideloViewModel { RetoucheViewModel(it, id) }
    val carte by vm.carte.collectAsState()
    val apercu by vm.apercu.collectAsState()
    val reglages by vm.reglages.collectAsState()
    val chargement by vm.chargement.collectAsState()
    val termine by vm.termine.collectAsState()
    LaunchedEffect(termine) { if (termine) onRetour() }

    val context = LocalContext.current
    val bandeau = remember { SnackbarHostState() }
    val portee = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.messages.collect { bandeau.showSnackbar(it) } }

    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::remplacerPar)
    }
    // Au retour de l'éditeur externe, on relit l'image : il a pu la modifier sur place.
    val editeur = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.charger() }

    fun ouvrirEditeur() {
        val fichier = vm.fichierImage() ?: return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fichiers", fichier)
        val intention = Intent(Intent.ACTION_EDIT)
            .setDataAndType(uri, "image/jpeg")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        try {
            editeur.launch(Intent.createChooser(intention, "Retoucher avec…"))
        } catch (e: ActivityNotFoundException) {
            portee.launch { bandeau.showSnackbar("Aucun éditeur d'images n'est installé.") }
        }
    }

    Scaffold(
        topBar = { BarreFidelo("Image de ${carte?.nom ?: "la carte"}", onRetour = onRetour) },
        snackbarHost = { SnackbarHost(bandeau) },
    ) { marges ->
        Column(
            Modifier.padding(marges).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val image = apercu
            when {
                chargement -> Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                image == null -> Text("Cette carte n'a pas encore d'image.")
                else -> {
                    ZoneRecadrage(
                        image = image,
                        cadre = reglages.cadre,
                        ratio = if (reglages.formatCarte) RATIO_CARTE else null,
                        onCadre = vm::changerCadre,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { vm.pivoter(-1) }) { Text("⟲ 90°") }
                        OutlinedButton(onClick = { vm.pivoter(1) }) { Text("⟳ 90°") }
                        FilterChip(
                            selected = reglages.formatCarte,
                            onClick = vm::basculerFormatCarte,
                            label = { Text("Format carte") },
                        )
                    }
                    Text("Redresser : ${"%.1f".format(reglages.redressement)}°", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Slider(
                            value = reglages.redressement,
                            onValueChange = vm::redresser,
                            valueRange = -20f..20f,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { vm.redresser(0f) }) { Text("0°") }
                    }
                    Text(
                        "Faites glisser les coins du cadre pour recadrer, ou l'intérieur pour le déplacer.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = vm::enregistrer, modifier = Modifier.fillMaxWidth()) { Text("Enregistrer") }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Autres retouches", style = MaterialTheme.typography.titleSmall)
            Text(
                "Effacer une partie, tampon, texte… : ouvrez l'image dans un éditeur du téléphone " +
                    "(Galerie, Google Photos, Snapseed…). S'il enregistre une copie dans la galerie, " +
                    "revenez ici et touchez « Remplacer par une image… ».",
                style = MaterialTheme.typography.bodySmall,
            )
            if (image != null) {
                OutlinedButton(onClick = ::ouvrirEditeur, modifier = Modifier.fillMaxWidth()) {
                    Text("Ouvrir dans un éditeur")
                }
            }
            OutlinedButton(
                onClick = { galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Remplacer par une image…") }
            if (image != null) {
                TextButton(onClick = vm::retirerImage, modifier = Modifier.fillMaxWidth()) {
                    Text("Retirer l'image")
                }
            }
        }
    }
}

/** Les quatre coins du cadre, et le déplacement du cadre entier. */
private const val AUCUN = -1
private const val DEPLACER = 4

/**
 * L'image avec, par-dessus, le cadre de recadrage manipulable au doigt.
 * Si [ratio] est donné, le cadre garde ces proportions (en pixels de l'image).
 */
@Composable
private fun ZoneRecadrage(image: android.graphics.Bitmap, cadre: RectF, ratio: Float?, onCadre: (RectF) -> Unit) {
    val imageAffichee = remember(image) { image.asImageBitmap() }
    val cadreActuel by rememberUpdatedState(cadre)
    val prise = remember { mutableIntStateOf(AUCUN) }
    val seuil = with(LocalDensity.current) { 32.dp.toPx() }

    BoxWithConstraints(Modifier.fillMaxWidth().height(320.dp).background(Color(0xFF222222))) {
        val largeurZone = constraints.maxWidth.toFloat()
        val hauteurZone = constraints.maxHeight.toFloat()
        // Où l'image est-elle dessinée dans la zone (mise à l'échelle « Fit ») ?
        val echelle = minOf(largeurZone / image.width, hauteurZone / image.height)
        val l = image.width * echelle
        val h = image.height * echelle
        val zoneImage = Rect(Offset((largeurZone - l) / 2, (hauteurZone - h) / 2), Size(l, h))
        // Proportions du cadre exprimées en fractions de l'image.
        val ratioFractions = ratio?.let { it * image.height / image.width }

        Image(imageAffichee, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        Canvas(
            Modifier.fillMaxSize().pointerInput(image, ratio) {
                detectDragGestures(
                    onDragStart = { p ->
                        val c = enPixels(cadreActuel, zoneImage)
                        val coins = listOf(c.topLeft, c.topRight, c.bottomRight, c.bottomLeft)
                        val proche = coins.indices.minByOrNull { hypot(coins[it].x - p.x, coins[it].y - p.y) }!!
                        prise.intValue = when {
                            hypot(coins[proche].x - p.x, coins[proche].y - p.y) < seuil -> proche
                            c.contains(p) -> DEPLACER
                            else -> AUCUN
                        }
                    },
                    onDragEnd = { prise.intValue = AUCUN },
                    onDrag = { changement, delta ->
                        changement.consume()
                        val dx = delta.x / zoneImage.width
                        val dy = delta.y / zoneImage.height
                        val nouveau = when (val p = prise.intValue) {
                            AUCUN -> null
                            DEPLACER -> deplacer(cadreActuel, dx, dy)
                            else -> tirerCoin(cadreActuel, p, dx, dy, ratioFractions)
                        }
                        nouveau?.let(onCadre)
                    },
                )
            },
        ) {
            val c = enPixels(cadre, zoneImage)
            // Assombrit tout ce qui sera coupé.
            clipRect(c.left, c.top, c.right, c.bottom, clipOp = ClipOp.Difference) {
                drawRect(Color.Black.copy(alpha = 0.55f))
            }
            drawRect(Color.White, topLeft = c.topLeft, size = c.size, style = Stroke(2.dp.toPx()))
            listOf(c.topLeft, c.topRight, c.bottomRight, c.bottomLeft).forEach {
                drawCircle(Color.White, radius = 9.dp.toPx(), center = it)
            }
        }
    }
}

private fun enPixels(cadre: RectF, zone: Rect) = Rect(
    zone.left + cadre.left * zone.width,
    zone.top + cadre.top * zone.height,
    zone.left + cadre.right * zone.width,
    zone.top + cadre.bottom * zone.height,
)

/** Déplace le cadre entier sans le faire sortir de l'image. */
private fun deplacer(c: RectF, dx: Float, dy: Float): RectF {
    val x = (c.left + dx).coerceIn(0f, 1f - c.width())
    val y = (c.top + dy).coerceIn(0f, 1f - c.height())
    return RectF(x, y, x + c.width(), y + c.height())
}

/**
 * Tire le coin n° [coin] (0 haut-gauche, 1 haut-droit, 2 bas-droit,
 * 3 bas-gauche) ; le coin opposé reste fixe. [ratio] : largeur / hauteur
 * du cadre en fractions, ou null pour un cadre libre.
 */
private fun tirerCoin(c: RectF, coin: Int, dx: Float, dy: Float, ratio: Float?): RectF {
    val minimum = 0.1f
    val gaucheBouge = coin == 0 || coin == 3
    val hautBouge = coin == 0 || coin == 1
    // Coin fixe (opposé à celui qu'on tire).
    val fx = if (gaucheBouge) c.right else c.left
    val fy = if (hautBouge) c.bottom else c.top
    // Largeur et hauteur visées, bornées par l'image.
    val largeurMax = if (gaucheBouge) fx else 1f - fx
    val hauteurMax = if (hautBouge) fy else 1f - fy
    var largeur = (c.width() + if (gaucheBouge) -dx else dx).coerceIn(minimum, largeurMax)
    var hauteur = (c.height() + if (hautBouge) -dy else dy).coerceIn(minimum, hauteurMax)
    if (ratio != null) {
        // On suit le mouvement le plus ample, puis on impose les proportions.
        hauteur = if (abs(dx) >= abs(dy)) largeur / ratio else hauteur
        largeur = hauteur * ratio
        if (largeur > largeurMax) {
            largeur = largeurMax
            hauteur = largeur / ratio
        }
        if (hauteur > hauteurMax) {
            hauteur = hauteurMax
            largeur = hauteur * ratio
        }
    }
    val gauche = if (gaucheBouge) fx - largeur else fx
    val haut = if (hautBouge) fy - hauteur else fy
    return RectF(gauche, haut, gauche + largeur, haut + hauteur)
}
