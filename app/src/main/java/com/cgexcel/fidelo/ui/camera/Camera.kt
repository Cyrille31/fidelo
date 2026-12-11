/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.3.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.RectF
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as TailleCompose
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * N'affiche [contenu] que si la caméra est autorisée ; sinon demande
 * l'autorisation, et en cas de refus propose [alternative].
 */
@Composable
fun AvecPermissionCamera(
    alternative: @Composable () -> Unit,
    contenu: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var autorisee by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var demandee by rememberSaveable { mutableStateOf(false) }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        autorisee = it
        demandee = true
    }
    LaunchedEffect(Unit) { if (!autorisee && !demandee) demande.launch(Manifest.permission.CAMERA) }

    if (autorisee) {
        contenu()
    } else if (demandee) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Fidélo n'a pas accès à la caméra.",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Button(onClick = { demande.launch(Manifest.permission.CAMERA) }) { Text("Autoriser la caméra") }
            OutlinedButton(onClick = {
                // Si l'autorisation a été refusée définitivement, seul l'écran
                // des réglages Android permet de revenir dessus.
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }) { Text("Ouvrir les réglages") }
            alternative()
        }
    }
}

/**
 * Crée un contrôleur de caméra lié à la durée de vie de l'écran : la caméra
 * s'allume quand l'écran apparaît et s'éteint dès qu'on le quitte.
 */
@Composable
fun rememberControleurCamera(configurer: LifecycleCameraController.() -> Unit): LifecycleCameraController {
    val context = LocalContext.current
    val cycleDeVie = LocalLifecycleOwner.current
    val controleur = remember { LifecycleCameraController(context).apply(configurer) }
    DisposableEffect(cycleDeVie) {
        controleur.bindToLifecycle(cycleDeVie)
        onDispose { controleur.unbind() }
    }
    return controleur
}

/** Sélecteur de résolution : la plus proche de [largeur] × [hauteur]. */
fun resolution(largeur: Int, hauteur: Int): ResolutionSelector =
    ResolutionSelector.Builder()
        .setResolutionStrategy(
            ResolutionStrategy(Size(largeur, hauteur), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
        )
        .build()

/** L'image de la caméra en direct. Toucher l'écran fait la mise au point ; pincer zoome. */
@Composable
fun ApercuCamera(controleur: LifecycleCameraController, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                controller = controleur
            }
        },
        modifier = modifier,
    )
}

/**
 * Cadre de visée centré, de proportions [ratio] (largeur / hauteur), dans une
 * zone [largeur] × [hauteur]. Sert à la fois à dessiner le cadre à l'écran et
 * à recadrer la photo prise : les deux coïncident donc exactement.
 */
fun cadre(largeur: Float, hauteur: Float, ratio: Float): RectF {
    var l = largeur * 0.88f
    var h = l / ratio
    if (h > hauteur * 0.8f) {
        h = hauteur * 0.8f
        l = h * ratio
    }
    val gauche = (largeur - l) / 2
    val haut = (hauteur - h) / 2
    return RectF(gauche, haut, gauche + l, haut + h)
}

/** Assombrit l'image autour du cadre de visée et trace son contour. */
@Composable
fun CadreVisee(ratio: Float, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth()) {
        val r = cadre(size.width, size.height, ratio)
        val trou = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    r.left, r.top, r.right, r.bottom, CornerRadius(16.dp.toPx()),
                ),
            )
        }
        clipPath(trou, clipOp = ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = 0.45f))
        }
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(r.left, r.top),
            size = TailleCompose(r.width(), r.height()),
            cornerRadius = CornerRadius(16.dp.toPx()),
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}
