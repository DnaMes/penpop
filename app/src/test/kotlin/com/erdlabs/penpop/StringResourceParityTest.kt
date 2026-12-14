// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * Every key exists in both languages, with the same placeholders.
 *
 * The label's rule is that German and English ship together from the first
 * screen onwards, never as a retrofit: a key present in one file and missing
 * from the other is a bug. `scripts/preflight.sh` checks it before a release,
 * which is late — this fails in the ordinary test run instead, in the same
 * minute the key was forgotten.
 *
 * It also compares placeholders, which preflight does not. `%1$s` in one
 * language and none in the other is not a translation problem but a crash:
 * `getString` with an argument the format does not consume throws at runtime,
 * on that language only, and English is not the one this app is used in.
 *
 * Deliberately reads the XML as text rather than through Robolectric's
 * resource loader: the loader resolves one locale at a time and silently falls
 * back to the default, which is the exact failure this test exists to catch.
 */
class StringResourceParityTest {

    @Test
    fun both_languages_declare_the_same_keys() {
        val english = keysOf(EN)
        val german = keysOf(DE)

        assertThat(english).isNotEmpty()
        assertThat(german - english).isEmpty()
        assertThat(english - german).isEmpty()
    }

    @Test
    fun a_key_uses_the_same_placeholders_in_both_languages() {
        val english = stringsOf(EN)
        val german = stringsOf(DE)

        val mismatched = english.keys
            .filter { it in german }
            .filter { placeholders(english.getValue(it)) != placeholders(german.getValue(it)) }

        assertThat(mismatched).isEmpty()
    }

    @Test
    fun the_brand_names_are_not_translated() {
        // They are resources so a translator meets them as values rather than
        // finding them inline later and "fixing" them — but a product name
        // that changes between languages is a different product.
        val english = stringsOf(EN)
        val german = stringsOf(DE)

        for (key in listOf("app_name", "brand_name")) {
            assertThat(german[key]).isEqualTo(english[key])
        }
    }

    private fun keysOf(file: File): Set<String> = stringsOf(file).keys

    private fun stringsOf(file: File): Map<String, String> {
        assertThat(file.exists()).isTrue()
        return NAME_AND_BODY.findAll(file.readText())
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    /** `%1$s`, `%2$d`, `%s` — whatever the format actually consumes. */
    private fun placeholders(value: String): List<String> =
        PLACEHOLDER.findAll(value).map { it.value }.toList().sorted()

    private companion object {
        val EN = File("src/main/res/values/strings.xml")
        val DE = File("src/main/res/values-de/strings.xml")

        val NAME_AND_BODY = Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)

        // Deliberately not matching a bare "%%", which is an escaped percent
        // sign and consumes no argument.
        val PLACEHOLDER = Regex("""%(?:\d+\$)?[sd]""")
    }
}
