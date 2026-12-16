/*
 * CGExcel — Fidélo
 * Auteur : Cyrille Gindre — © 2026 — version 0.4.1
 * Licence MIT + BAL 1.0 — Bonne Action License (voir LICENSE).
 * En échange, une seule chose vous est demandée, sur l'honneur : faire une bonne
 * action chaque jour. Aider un voisin, sourire à un inconnu, ramasser un papier…
 * c'est vous qui voyez.
 */

package com.cgexcel.fidelo.reseau

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Une version publiée sur GitHub. */
data class VersionPubliee(val numero: String, val notes: String, val adresseApk: String, val taille: Long)

/** Où en est la mise à jour. */
sealed interface EtatMaj {
    data object Rien : EtatMaj
    data object Verification : EtatMaj
    data class Disponible(val version: VersionPubliee, val installee: String) : EtatMaj

    /** Android doit d'abord autoriser Fidélo à installer des applications. */
    data class AutorisationRequise(val version: VersionPubliee, val installee: String) : EtatMaj
    data class Telechargement(val progression: Float) : EtatMaj

    /** Message simple : « Fidélo est à jour », erreur réseau… */
    data class Information(val message: String) : EtatMaj
}

/**
 * Recherche, téléchargement et installation des nouvelles versions de Fidélo.
 *
 * Chaque version est publiée par le workflow GitHub Actions comme « Release »
 * du dépôt public Cyrille31/fidelo, avec l'APK en pièce jointe. Fidélo
 * consulte la dernière Release au plus une fois par jour (ou sur demande),
 * compare son numéro au sien, et propose l'installation. L'APK étant signé
 * avec la même clé, il s'installe par-dessus sans perte de données.
 */
class MiseAJour(private val context: Context) {

    private val portee = MainScope()
    private var travail: Job? = null
    private val preferences = context.getSharedPreferences("fidelo", Context.MODE_PRIVATE)

    private val _etat = MutableStateFlow<EtatMaj>(EtatMaj.Rien)
    val etat: StateFlow<EtatMaj> = _etat

    val versionInstallee: String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "0"

    /** Vérification automatique, au plus une fois par 24 heures. */
    fun verifierSiBesoin() {
        val derniere = preferences.getLong(CLE_DERNIERE, 0)
        if (System.currentTimeMillis() - derniere < 24 * 3600_000L) return
        verifier(manuelle = false)
    }

    /** Vérifie maintenant. En mode [manuelle], on dit aussi quand tout est à jour. */
    fun verifier(manuelle: Boolean) {
        if (travail?.isActive == true) return
        if (manuelle) _etat.value = EtatMaj.Verification
        travail = portee.launch {
            _etat.value = try {
                val version = derniereVersion()
                preferences.edit().putLong(CLE_DERNIERE, System.currentTimeMillis()).apply()
                when {
                    version != null && plusRecente(version.numero, versionInstallee) ->
                        EtatMaj.Disponible(version, versionInstallee)
                    manuelle -> EtatMaj.Information("Fidélo est à jour (version $versionInstallee).")
                    else -> EtatMaj.Rien
                }
            } catch (e: Exception) {
                if (manuelle) EtatMaj.Information("Vérification impossible : vérifiez la connexion Internet.") else EtatMaj.Rien
            }
        }
    }

    fun fermer() {
        if (_etat.value !is EtatMaj.Telechargement) _etat.value = EtatMaj.Rien
    }

    /** Télécharge puis lance l'installateur d'Android. */
    fun installer() {
        val (version, installee) = when (val e = _etat.value) {
            is EtatMaj.Disponible -> e.version to e.installee
            is EtatMaj.AutorisationRequise -> e.version to e.installee
            else -> return
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            _etat.value = EtatMaj.AutorisationRequise(version, installee)
            return
        }
        travail = portee.launch {
            _etat.value = EtatMaj.Telechargement(0f)
            try {
                val apk = telecharger(version) { _etat.value = EtatMaj.Telechargement(it) }
                _etat.value = EtatMaj.Rien
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fichiers", apk)
                context.startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (e: Exception) {
                _etat.value = EtatMaj.Information("Téléchargement interrompu : vérifiez la connexion Internet et réessayez.")
            }
        }
    }

    /** Ouvre le réglage Android « Installer des applications inconnues » pour Fidélo. */
    fun ouvrirReglageInstallation() {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private suspend fun derniereVersion(): VersionPubliee? = withContext(Dispatchers.IO) {
        val connexion = ouvrir(API)
        connexion.setRequestProperty("Accept", "application/vnd.github+json")
        val json = try {
            JSONObject(connexion.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connexion.disconnect()
        }
        val pieces = json.optJSONArray("assets") ?: return@withContext null
        val apk = (0 until pieces.length()).map { pieces.getJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk") } ?: return@withContext null
        VersionPubliee(
            numero = json.optString("tag_name").removePrefix("v"),
            notes = json.optString("body").take(3000),
            adresseApk = apk.getString("browser_download_url"),
            taille = apk.optLong("size", 0),
        )
    }

    private suspend fun telecharger(version: VersionPubliee, progression: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dossier = File(context.cacheDir, "maj").apply {
                deleteRecursively()
                mkdirs()
            }
            val fichier = File(dossier, "fidelo-${version.numero}.apk")
            val connexion = ouvrir(version.adresseApk)
            try {
                val total = version.taille.takeIf { it > 0 } ?: connexion.contentLengthLong
                connexion.inputStream.use { entree ->
                    fichier.outputStream().use { sortie ->
                        val tampon = ByteArray(64 * 1024)
                        var lus = 0L
                        while (true) {
                            val n = entree.read(tampon)
                            if (n < 0) break
                            sortie.write(tampon, 0, n)
                            lus += n
                            if (total > 0) withContext(Dispatchers.Main) { progression(lus.toFloat() / total) }
                        }
                    }
                }
            } finally {
                connexion.disconnect()
            }
            fichier
        }

    private fun ouvrir(adresse: String): HttpURLConnection =
        (URL(adresse).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "Fidelo/$versionInstallee")
        }

    companion object {
        private const val API = "https://api.github.com/repos/Cyrille31/fidelo/releases/latest"
        private const val CLE_DERNIERE = "derniere_verification_maj"

        /** Compare deux numéros « 0.4.1 » et « 0.5.0 » nombre par nombre. */
        fun plusRecente(candidate: String, actuelle: String): Boolean {
            val a = candidate.split('.').map { it.toIntOrNull() ?: 0 }
            val b = actuelle.split('.').map { it.toIntOrNull() ?: 0 }
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }
    }
}
