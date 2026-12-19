package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.URISyntaxException

private const val RELEASE_API_URL = "https://api.github.com/repos/wskeei/SwipeGap/releases?per_page=100"
private const val RELEASE_REPOSITORY_PATH = "/wskeei/SwipeGap/releases/download/"
private const val RELEASE_HOST = "github.com"
const val RELEASES_PAGE_URL = "https://github.com/wskeei/SwipeGap/releases"

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAsset> = emptyList(),
)

@Serializable
data class GitHubReleaseAsset(
    val name: String,
    val size: Long,
    @SerialName("browser_download_url") val browserDownloadUrl: String? = null,
    val digest: String? = null,
)

@Serializable
data class NewVersion(
    val versionCode: Int,
    val versionName: String,
    val changelog: String,
    val downloadUrl: String,
    val fileSize: Long,
    val sha256: String,
    val versionLogs: List<VersionLog> = emptyList(),
    val localizedChangelog: Map<String, String> = emptyMap(),
    @Transient val releaseTag: String = "",
)

internal fun NewVersion.notesFor(language: String, installedCode: Int): String {
    val key = if (language.equals("zh", ignoreCase = true)) "zh" else "en"
    localizedChangelog[key]?.takeIf { it.isNotBlank() }?.let { return it }
    localizedChangelog["en"]?.takeIf { it.isNotBlank() }?.let { return it }
    val logs = versionLogs.takeWhile { it.code > installedCode }
    return when (logs.size) {
        0 -> changelog
        1 -> logs.first().desc
        else -> logs.joinToString("\n\n") { "v${it.name}\n${it.desc}" }
    }
}

@Serializable
data class VersionLog(
    val name: String,
    val code: Int,
    val desc: String,
)

object GitHubReleaseUpdateSource {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    suspend fun fetchLatest(httpClient: HttpClient, beta: Boolean): NewVersion? {
        val response = httpClient.get(RELEASE_API_URL) {
            header("Accept", "application/vnd.github+json")
            header("User-Agent", "SwipeGap-Updater")
        }
        require(response.status.value in 200..299) { apiErrorMessage(response.status.value) }
        val releases = parseReleasesJson(response.bodyAsText())
        for (release in eligibleReleases(releases, beta)) {
            val manifestAsset = findManifestAsset(release) ?: continue
            val manifestUrl = runCatching {
                requireReleaseAssetUrl(
                    manifestAsset.browserDownloadUrl,
                    release.tagName,
                    manifestAsset.name,
                )
            }.getOrNull() ?: continue
            val parsedManifest = try {
                val manifestResponse = httpClient.get(manifestUrl) {
                    header("Accept", "application/octet-stream")
                    header("User-Agent", "SwipeGap-Updater")
                }
                require(manifestResponse.status.value in 200..299) {
                    "GitHub update manifest request failed: HTTP ${manifestResponse.status.value}"
                }
                parseManifest(manifestResponse.bodyAsText(), release)
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: SerializationException) {
                null
            }
            parsedManifest?.let { return it }
        }
        return null
    }

    fun parseReleasesJson(raw: String): List<GitHubRelease> =
        json.decodeFromString(raw)

    fun selectLatest(releases: List<GitHubRelease>, beta: Boolean): GitHubRelease? =
        eligibleReleases(releases, beta).firstOrNull()

    private fun eligibleReleases(releases: List<GitHubRelease>, beta: Boolean): List<GitHubRelease> =
        releases
            .asSequence()
            .filter { !it.draft && (beta || !it.prerelease) }
            .filter { it.tagName.toReleaseVersion() != null }
            .sortedWith(releaseComparator.reversed())
            .toList()

    fun findManifestAsset(release: GitHubRelease): GitHubReleaseAsset? =
        release.assets.singleOrNull { it.name == "swipegap-update.json" }

    fun parseManifest(raw: String, release: GitHubRelease): NewVersion {
        val manifest = json.decodeFromString<NewVersion>(raw)
        require(manifest.versionCode > 0) { "swipegap-update.json versionCode must be positive" }
        require(manifest.versionName.matches(SEMVER_REGEX)) {
            "swipegap-update.json versionName is not valid SemVer"
        }
        require(release.tagName == "v${manifest.versionName}") {
            "swipegap-update.json versionName does not match release tag ${release.tagName}"
        }
        require(manifest.fileSize > 0) { "swipegap-update.json fileSize must be positive" }
        require(manifest.sha256.matches(SHA256_REGEX)) {
            "swipegap-update.json sha256 must be 64 hexadecimal characters"
        }

        val apkAsset = release.assets.singleOrNull { asset ->
            asset.name.endsWith(".apk") && asset.browserDownloadUrl == manifest.downloadUrl
        } ?: throw IllegalArgumentException("swipegap-update.json downloadUrl does not identify one APK asset")
        requireReleaseAssetUrl(manifest.downloadUrl, release.tagName, apkAsset.name)
        require(apkAsset.size == manifest.fileSize) {
            "swipegap-update.json fileSize does not match GitHub asset metadata"
        }
        apkAsset.digest?.let { digest ->
            val normalizedDigest = digest.removePrefix("sha256:").lowercase()
            require(normalizedDigest == manifest.sha256.lowercase()) {
                "swipegap-update.json sha256 does not match GitHub asset digest"
            }
        }
        return manifest.copy(releaseTag = release.tagName)
    }

    fun isNewer(version: NewVersion, currentVersionCode: Int): Boolean =
        version.versionCode > currentVersionCode

    fun apiErrorMessage(statusCode: Int): String = when (statusCode) {
        403, 429 -> localizedCoreText(R.string.i18n_core_github_rate_limit_reached_http_try_again_later_or_open, statusCode, RELEASES_PAGE_URL)
        404 -> localizedCoreText(R.string.i18n_core_update_endpoint_not_found_http_404_check_releases_at, RELEASES_PAGE_URL)
        else -> localizedCoreText(R.string.i18n_core_github_releases_request_failed_http_try_again_later_or_open, statusCode, RELEASES_PAGE_URL)
    }

    fun validateDownloadUrl(url: String, releaseTag: String) {
        val uri = parseUri(url)
        require(uri.scheme == "https") { "Release APK URL must use HTTPS" }
        require(uri.host == RELEASE_HOST) { "Release APK URL must use github.com" }
        require(releaseTag.isNotBlank() && uri.path.startsWith("$RELEASE_REPOSITORY_PATH$releaseTag/")) {
            "Release APK URL must belong to wskeei/SwipeGap and its release tag"
        }
        require(uri.path.endsWith(".apk")) { "Release download must be an APK" }
    }

    private fun requireReleaseAssetUrl(url: String?, tagName: String, assetName: String): String {
        require(!url.isNullOrBlank()) { "GitHub release asset has no browser download URL" }
        val uri = parseUri(url)
        require(uri.scheme == "https") { "Release asset URL must use HTTPS" }
        require(uri.host == RELEASE_HOST) { "Release asset URL must use github.com" }
        val expectedPath = "$RELEASE_REPOSITORY_PATH$tagName/$assetName"
        require(uri.path == expectedPath) {
            "Release asset URL must belong to wskeei/SwipeGap and its release tag"
        }
        return url
    }

    private fun parseUri(url: String): URI = try {
        URI(url)
    } catch (error: URISyntaxException) {
        throw IllegalArgumentException("Release asset URL is malformed", error)
    }

    private data class ReleaseVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val prerelease: List<PreReleaseIdentifier>,
    ) : Comparable<ReleaseVersion> {
        override fun compareTo(other: ReleaseVersion): Int {
            compareValuesBy(this, other, ReleaseVersion::major, ReleaseVersion::minor, ReleaseVersion::patch)
                .takeIf { it != 0 }
                ?.let { return it }
            if (prerelease.isEmpty() && other.prerelease.isNotEmpty()) return 1
            if (prerelease.isNotEmpty() && other.prerelease.isEmpty()) return -1
            for (index in 0 until maxOf(prerelease.size, other.prerelease.size)) {
                val left = prerelease.getOrNull(index)
                val right = other.prerelease.getOrNull(index)
                if (left == null) return -1
                if (right == null) return 1
                val result = left.compareTo(right)
                if (result != 0) return result
            }
            return 0
        }
    }

    private sealed interface PreReleaseIdentifier : Comparable<PreReleaseIdentifier> {
        data class Numeric(val value: Int) : PreReleaseIdentifier
        data class Text(val value: String) : PreReleaseIdentifier

        override fun compareTo(other: PreReleaseIdentifier): Int = when {
            this is Numeric && other is Numeric -> value.compareTo(other.value)
            this is Numeric && other is Text -> -1
            this is Text && other is Numeric -> 1
            this is Text && other is Text -> value.compareTo(other.value)
            else -> 0
        }
    }

    private fun String.toReleaseVersion(): ReleaseVersion? {
        val match = RELEASE_TAG_REGEX.matchEntire(this) ?: return null
        val major = match.groups[1]?.value?.toIntOrNull() ?: return null
        val minor = match.groups[2]?.value?.toIntOrNull() ?: return null
        val patch = match.groups[3]?.value?.toIntOrNull() ?: return null
        val identifiers = match.groups[4]?.value?.split('.')?.map { part ->
            part.toIntOrNull()?.let(PreReleaseIdentifier::Numeric)
                ?: PreReleaseIdentifier.Text(part)
        } ?: emptyList()
        return ReleaseVersion(
            major = major,
            minor = minor,
            patch = patch,
            prerelease = identifiers,
        )
    }

    private val releaseComparator = Comparator<GitHubRelease> { left, right ->
        left.tagName.toReleaseVersion()!!.compareTo(right.tagName.toReleaseVersion()!!)
    }

    private val RELEASE_TAG_REGEX =
        Regex("^v(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(?:-((?:alpha|beta|rc)\\.(0|[1-9][0-9]*)))?$")
    private val SEMVER_REGEX =
        Regex("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(-(alpha|beta|rc)\\.(0|[1-9][0-9]*))?$")
    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")
}
