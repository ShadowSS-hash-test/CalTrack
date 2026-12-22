package com.caltrack.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

  @Test
  fun semanticVersionComparesCorrectly() {
    assertTrue(SemanticVersion.isNewer("v1.1.0", "1.0"))
    assertTrue(SemanticVersion.isNewer("1.0.1", "1.0.0"))
    assertTrue(SemanticVersion.isNewer("v1.10.0", "1.9.0"))
    assertTrue(SemanticVersion.isNewer("2.0.0", "1.9.9"))

    assertFalse(SemanticVersion.isNewer("v1.1.0", "1.1.0"))
    assertFalse(SemanticVersion.isNewer("1.0.0", "1.0"))
    assertFalse(SemanticVersion.isNewer("v1.0.9", "1.1.0"))
  }

  @Test
  fun githubReleaseParserExtractsApkAssetAndNotes() {
    val payload =
      """
      {
        "tag_name": "v1.2.0",
        "body": "- Faster calendar\n- Improved accuracy",
        "assets": [
          {
            "name": "checksums.txt",
            "size": 120,
            "browser_download_url": "https://github.com/ShadowSS-hash-test/CalTrack/releases/download/v1.2.0/checksums.txt"
          },
          {
            "name": "CalTrack-v1.2.0.apk",
            "size": 1820000,
            "browser_download_url": "https://github.com/ShadowSS-hash-test/CalTrack/releases/download/v1.2.0/CalTrack-v1.2.0.apk"
          }
        ]
      }
      """.trimIndent()

    val release = GitHubReleaseParser.parseLatestRelease(payload)
    assertNotNull(release)
    assertEquals("1.2.0", release!!.versionName)
    assertEquals("v1.2.0", release.tagName)
    assertEquals("CalTrack-v1.2.0.apk", release.apkFileName)
    assertEquals(1820000L, release.apkSizeBytes)
    assertTrue(release.releaseNotes.contains("Faster calendar"))
  }

  @Test
  fun githubReleaseParserReturnsNullWhenNoApkPresent() {
    val payload =
      """
      {
        "tag_name": "v1.2.0",
        "body": "Source only",
        "assets": []
      }
      """.trimIndent()

    assertNull(GitHubReleaseParser.parseLatestRelease(payload))
  }
}
