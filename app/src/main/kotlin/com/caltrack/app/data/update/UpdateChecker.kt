package com.caltrack.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

data class ReleaseInfo(
  val versionName: String,
  val tagName: String,
  val releaseNotes: String,
  val apkDownloadUrl: String,
  val apkFileName: String,
  val apkSizeBytes: Long,
)

sealed interface UpdateCheckResult {
  data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult

  data object UpToDate : UpdateCheckResult

  data class Error(val message: String) : UpdateCheckResult
}

enum class InstallLaunchResult {
  LAUNCHED,
  NEEDS_INSTALL_PERMISSION,
}

object SemanticVersion {
  fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V")

  fun parseParts(raw: String): List<Int> {
    val core = normalize(raw).substringBefore("-").substringBefore("+")
    return core.split(".").map { segment -> segment.toIntOrNull() ?: 0 }
  }

  fun isNewer(remoteVersion: String, currentVersion: String): Boolean {
    val remote = parseParts(remoteVersion)
    val current = parseParts(currentVersion)
    val maxLen = maxOf(remote.size, current.size)
    for (i in 0 until maxLen) {
      val r = remote.getOrElse(i) { 0 }
      val c = current.getOrElse(i) { 0 }
      if (r != c) return r > c
    }
    return false
  }
}

object GitHubReleaseParser {
  private val json = Json { ignoreUnknownKeys = true }

  fun parseLatestRelease(responseBody: String): ReleaseInfo? {
    return runCatching {
        val root = json.parseToJsonElement(responseBody).jsonObject
        val tagName = root["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
        if (tagName.isBlank()) return null

        val notes = root["body"]?.jsonPrimitive?.content?.trim().orEmpty()
        val assets = root["assets"]?.jsonArray ?: return null

        val apkAsset =
          assets
            .map { it.jsonObject }
            .firstOrNull { asset ->
              val name = asset["name"]?.jsonPrimitive?.content.orEmpty()
              name.endsWith(".apk", ignoreCase = true)
            } ?: return null

        val downloadUrl = apkAsset["browser_download_url"]?.jsonPrimitive?.content.orEmpty()
        val fileName = apkAsset["name"]?.jsonPrimitive?.content.orEmpty()
        val sizeBytes = apkAsset["size"]?.jsonPrimitive?.longOrNull ?: 0L
        if (downloadUrl.isBlank() || fileName.isBlank()) return null

        ReleaseInfo(
          versionName = SemanticVersion.normalize(tagName),
          tagName = tagName,
          releaseNotes = notes,
          apkDownloadUrl = downloadUrl,
          apkFileName = fileName,
          apkSizeBytes = sizeBytes,
        )
      }
      .getOrNull()
  }
}

class AppUpdater(
  private val context: Context,
  private val githubRepo: String,
  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .followRedirects(true)
      .build(),
) {

  suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult =
    withContext(Dispatchers.IO) {
      val url = "https://api.github.com/repos/$githubRepo/releases/latest"
      val request =
        Request.Builder()
          .url(url)
          .addHeader("Accept", "application/vnd.github+json")
          .addHeader("User-Agent", "CalTrack-Android")
          .get()
          .build()

      try {
        httpClient.newCall(request).execute().use { response ->
          when {
            response.code == 404 -> UpdateCheckResult.UpToDate
            !response.isSuccessful ->
              UpdateCheckResult.Error("Could not check for updates (HTTP ${response.code}).")
            else -> {
              val body = response.body?.string().orEmpty()
              val release = GitHubReleaseParser.parseLatestRelease(body)
              if (release == null) {
                UpdateCheckResult.UpToDate
              } else if (SemanticVersion.isNewer(release.tagName, currentVersion)) {
                UpdateCheckResult.UpdateAvailable(release)
              } else {
                UpdateCheckResult.UpToDate
              }
            }
          }
        }
      } catch (_: IOException) {
        UpdateCheckResult.Error("No internet connection.")
      } catch (e: Exception) {
        UpdateCheckResult.Error(e.message ?: "Update check failed.")
      }
    }

  suspend fun downloadApk(
    release: ReleaseInfo,
    onProgress: (Float) -> Unit,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean previous APKs so cache stays small
        updatesDir.listFiles()?.forEach { it.delete() }

        val safeName = release.apkFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, safeName)

        val request =
          Request.Builder()
            .url(release.apkDownloadUrl)
            .addHeader("User-Agent", "CalTrack-Android")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            throw IOException("Download failed (HTTP ${response.code}).")
          }
          val body = response.body ?: throw IOException("Empty download response.")
          val totalBytes =
            body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes.coerceAtLeast(1L)

          body.byteStream().use { input ->
            targetFile.outputStream().use { output ->
              val buffer = ByteArray(16 * 1024)
              var downloaded = 0L
              var read: Int
              while (input.read(buffer).also { read = it } != -1) {
                output.write(buffer, 0, read)
                downloaded += read
                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
              }
              output.flush()
            }
          }
        }
        onProgress(1f)
        targetFile
      }
    }

  fun launchApkInstaller(apkFile: File): InstallLaunchResult {
    if (!context.packageManager.canRequestPackageInstalls()) {
      val settingsIntent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
          )
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(settingsIntent)
      return InstallLaunchResult.NEEDS_INSTALL_PERMISSION
    }

    val contentUri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)

    val installIntent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(installIntent)
    return InstallLaunchResult.LAUNCHED
  }
}
