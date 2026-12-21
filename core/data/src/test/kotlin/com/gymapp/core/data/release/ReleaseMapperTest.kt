package com.gymapp.core.data.release

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class ReleaseMapperTest {
    private fun parse(text: String) = ReleaseMapper.fromJson(Json.parseToJsonElement(text).jsonObject)

    @Test
    fun readsAnAppReleaseRow() {
        val r = parse(
            """{"version_code":10203,"version_name":"1.2.3","min_supported_code":100,"apk_url":"https://x/a.apk",
               "sha256":"${"b".repeat(64)}","changelog_es":"Arreglos","published_at":"2026-12-21T10:00:00+00:00"}""",
        )!!
        assertEquals(10203, r.versionCode)
        assertEquals("1.2.3", r.versionName)
        assertEquals(100, r.minSupportedCode)
        assertEquals("Arreglos", r.changelogEs)
    }

    @Test
    fun missingOrMistypedFieldsGiveNull() {
        assertNull(parse("""{"version_name":"1.0.0","min_supported_code":1,"apk_url":"https://x","sha256":"a"}"""))
        assertNull(parse("""{"version_code":"100","version_name":"1.0.0","min_supported_code":1,"apk_url":"https://x","sha256":"a"}"""))
        val noChangelog = parse("""{"version_code":1,"version_name":"0.0.1","min_supported_code":1,"apk_url":"https://x","sha256":"a","changelog_es":null}""")
        assertNull(noChangelog!!.changelogEs)
    }
}
