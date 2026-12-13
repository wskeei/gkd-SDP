package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.service.LOCAL_SERVICE_PAGE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URI

class ProjectLinksTest {
    // Gradle normally runs app tests from the module directory.
    private val root = File(".").canonicalFile.let {
        if (it.resolve("app/src/main").isDirectory) it else it.parentFile
    }

    @Test
    fun projectPagesUseTheCanonicalRepository() {
        assertEquals("https://github.com/wskeei/SwipeGap", REPOSITORY_URL)
        assertEquals("$REPOSITORY_URL/issues", ISSUES_URL)
        assertEquals("$REPOSITORY_URL/releases", RELEASES_PAGE_URL)
    }

    @Test
    fun allHelpLinksHaveCheckedInFilesAndAnchors() {
        val prefix = "$REPOSITORY_URL/blob/main/"
        val links = listOf(
            ProjectLinks.GUIDE, ProjectLinks.ACCESSIBILITY, ProjectLinks.AUTHORIZATION,
            ProjectLinks.SHIZUKU, ProjectLinks.SUBSCRIPTIONS, ProjectLinks.PERFORMANCE,
            ProjectLinks.SNAPSHOTS, ProjectLinks.LOCAL_SERVICE, ProjectLinks.TERMS, ProjectLinks.PRIVACY,
        )
        for (link in links) {
            assertTrue(link, link.startsWith(prefix))
            val page = root.resolve(link.removePrefix(prefix).substringBefore('#'))
            assertTrue(link, page.isFile)
            URI(link).fragment?.let { anchor ->
                assertTrue(link, page.readText().contains("""<a name="$anchor"></a>"""))
            }
        }
    }

    @Test
    fun localConnectionCheckDoesNotLoadRemoteCodeOrData() {
        assertTrue(LOCAL_SERVICE_PAGE.contains("default-src 'none'"))
        assertTrue(LOCAL_SERVICE_PAGE.contains("name=\"referrer\" content=\"no-referrer\""))
        val remoteContent = Regex("""(?i)<(script|iframe|form|object)\b|\bsrc\s*=""")
        assertFalse(remoteContent.containsMatchIn(LOCAL_SERVICE_PAGE))
        val links = Regex("href=\"([^\"]+)\"").findAll(LOCAL_SERVICE_PAGE)
        assertEquals(listOf(ProjectLinks.LOCAL_SERVICE), links.map { it.groupValues[1] }.toList())
    }

    @Test
    fun legacyProductAndUploadDestinationsAreNotInAppCodeOrResources() {
        // Keep provenance comments and user-supplied subscription URLs out of this guard.
        val retired = Regex(
            """(?i)\bgkd\.li\b|@gkd-kit/|github\.com/gkd-kit/|github\.com/(?:_graphql|upload/policies/assets)|github_cookie""",
        )
        for (sourceSet in listOf("main", "gkd", "play")) {
            root.resolve("app/src/$sourceSet").walkTopDown()
                .filter { it.isFile && it.extension in setOf("kt", "xml", "json", "html", "js") }
                .forEach { file ->
                    file.useLines { lines ->
                        lines.forEachIndexed { index, line ->
                            val text = line.trimStart()
                            if (!text.startsWith("//") && !text.startsWith("*")) {
                                assertFalse(
                                    "${file.relativeTo(root)}:${index + 1}",
                                    retired.containsMatchIn(text.substringBefore(" //")),
                                )
                            }
                        }
                    }
                }
        }
    }
}
