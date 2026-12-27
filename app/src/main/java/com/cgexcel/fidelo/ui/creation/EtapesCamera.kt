/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.9.0
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.ui.creation

import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import android.net.Uri
import android.graphics.Bitmap
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cgexcel.fidelo.barcode.AnalyseurCode
import com.cgexcel.fidelo.barcode.FormatCode
import com.cgexcel.fidelo.barcode.versBitmapDroit
import com.cgexcel.fidelo.data.ImageStore
import com.cgexcel.fidelo.data.reduite
import com.cgexcel.fidelo.ui.camera.ApercuCamera
import com.cgexcel.fidelo.ui.camera.AvecPermissionCamera
import com.cgexcel.fidelo.ui.camera.CadreVisee
import com.cgexcel.fidelo.ui.camera.cadre
import com.cgexcel.fidelo.ui.camera.rememberControleurCamera
import com.cgexcel.fidelo.ui.camera.resolution
import com.cgexcel.fidelo.ui.theme.RougeFidelo
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

private val Voile = Color.Black.copy(alpha = 0.55f)

/** Étape 1 : la caméra cherche un code-barres en continu. */
@Composable
fun EtapeScan(onLu: (String, FormatCode) -> Unit, onManuel: () -> Unit, onImage: (Uri) -> Unit) {
    // Lire le code dans une image : galerie, Google Photos, capture d'écran…
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onImage)
    }
    val choisirImage = { galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    AvecPermissionCamera(
        alternative = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = choisirImage) { Text("Depuis une image…") }
                Button(onClick = onManuel) { Text("Saisir le numéro") }
            }
        },
    ) {
        val executeur = remember { Executors.newSingleThreadExecutor() }
        val analyseur = remember { AnalyseurCode(onLu) }
        val controleur = rememberControleurCamera {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
            // Une image assez fine pour lire les petits codes de loin.
            setImageAnalysisResolutionSelector(resolution(1920, 1080))
            setImageAnalysisAnalyzer(executeur, analyseur)
        }
        DisposableEffect(Unit) {
            onDispose {
                controleur.clearImageAnalysisAnalyzer()
                analyseur.fermer()
                executeur.shutdown()
            }
        }
        var lampe by remember { mutableStateOf(false) }
        var patience by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            delay(12_000)
            patience = true
        }

        Box(Modifier.fillMaxSize()) {
            ApercuCamera(controleur, Modifier.fillMaxSize())
            CadreVisee(ratio = 1.8f, Modifier.fillMaxSize())
            Consigne(
                "Visez le code-barres.",
                "Sur l'écran d'un autre téléphone : baissez un peu sa luminosité, inclinez-le " +
                    "légèrement ou reculez si des reflets ou des rayures (moiré) apparaissent.",
                Modifier.align(Alignment.TopCenter),
            )
            BarreActions(Modifier.align(Alignment.BottomCenter)) {
                if (patience) {
                    Text(
                        "La lecture ne vient pas ? Bougez doucement, rapprochez-vous, choisissez une image ou saisissez le numéro.",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        lampe = !lampe
                        controleur.enableTorch(lampe)
                    }) { Text(if (lampe) "Éteindre" else "Lampe") }
                    FilledTonalButton(onClick = choisirImage) { Text("Image…") }
                    Button(
                        onClick = onManuel,
                        colors = ButtonDefaults.buttonColors(containerColor = RougeFidelo),
                    ) { Text("Saisie manuelle") }
                }
            }
        }
    }
}

/**
 * Prise d'une photo (recto, ou code-barres en dernier recours). Si [ratio]
 * est donné, un cadre guide la visée et la photo est recadrée exactement sur lui.
 */
@Composable
fun EtapePhoto(
    titre: String,
    detail: String,
    ratio: Float?,
    onPhoto: (Bitmap) -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    AvecPermissionCamera(alternative = { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() } }) {
        val context = LocalContext.current
        val executeur = remember { Executors.newSingleThreadExecutor() }
        val controleur = rememberControleurCamera {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            setImageCaptureResolutionSelector(resolution(2048, 1536))
        }
        DisposableEffect(Unit) { onDispose { executeur.shutdown() } }
        var enCours by remember { mutableStateOf(false) }

        Box(Modifier.fillMaxSize()) {
            ApercuCamera(controleur, Modifier.fillMaxSize())
            if (ratio != null) CadreVisee(ratio, Modifier.fillMaxSize())
            Consigne(titre, detail, Modifier.align(Alignment.TopCenter))
            BarreActions(Modifier.align(Alignment.BottomCenter)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    actions()
                    Button(
                        enabled = !enCours,
                        colors = ButtonDefaults.buttonColors(containerColor = RougeFidelo),
                        onClick = {
                            enCours = true
                            controleur.takePicture(
                                executeur,
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val photo = try {
                                            image.versBitmapDroit()
                                        } finally {
                                            image.close()
                                        }
                                        val finale = (if (ratio != null) recadrer(photo, ratio) else photo)
                                            .reduite(ImageStore.LARGEUR_MAX)
                                        ContextCompat.getMainExecutor(context).execute {
                                            enCours = false
                                            onPhoto(finale)
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        ContextCompat.getMainExecutor(context).execute { enCours = false }
                                    }
                                },
                            )
                        },
                    ) { Text("Photographier") }
                }
            }
        }
    }
}

/** Ne garde de la photo que la partie située dans le cadre de visée. */
private fun recadrer(photo: Bitmap, ratio: Float): Bitmap {
    val r = cadre(photo.width.toFloat(), photo.height.toFloat(), ratio)
    val gauche = r.left.toInt().coerceIn(0, photo.width - 1)
    val haut = r.top.toInt().coerceIn(0, photo.height - 1)
    val largeur = r.width().toInt().coerceIn(1, photo.width - gauche)
    val hauteur = r.height().toInt().coerceIn(1, photo.height - haut)
    return Bitmap.createBitmap(photo, gauche, haut, largeur, hauteur)
}

@Composable
private fun Consigne(titre: String, detail: String, modifier: Modifier) {
    Column(modifier.fillMaxWidth().background(Voile).padding(12.dp)) {
        Text(titre, color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text(detail, color = Color.White, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BarreActions(modifier: Modifier, contenu: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().background(Voile).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { contenu() }
}
