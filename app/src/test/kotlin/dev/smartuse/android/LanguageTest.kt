package dev.smartuse.android

import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element

class LanguageTest {
    private fun catalog(folder: String): Map<String, String> {
        val source = File("src/main/res/$folder/strings.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(source)
        val entries = doc.getElementsByTagName("string")
        return (0 until entries.length).map { entries.item(it) as Element }
            .filterNot { it.getAttribute("translatable") == "false" }
            .associate { it.getAttribute("name") to it.textContent }
    }

    @Test fun everyResourceHasMatchingPlaceholders() {
        val en = catalog("values")
        assertEquals(en, catalog("values-en"))
        val ko = catalog("values-ko")
        assertEquals(en.keys, ko.keys)
        val format = Regex("""%[1-9][$][sd]""")
        en.forEach { (key, value) ->
            val localized = ko.getValue(key)
            assertTrue(key, value.isNotBlank() && localized.isNotBlank())
            assertEquals(key, format.findAll(value).map { it.value }.sorted().toList(),
                format.findAll(localized).map { it.value }.sorted().toList())
        }
    }

    @Test fun voiceAndLabelsArePaired() {
        assertEquals("en-US", catalog("values")["speech_tag"])
        assertEquals("ko-KR", catalog("values-ko")["speech_tag"])
    }

    @Test fun practiceChipsAndButtonsUseTheRealParserInBothLanguages() {
        for (folder in listOf("values", "values-ko")) {
            val table = catalog(folder)
            listOf("demo_find_light", "demo_tap_music", "demo_tap_focus").forEachIndexed { index, key ->
                val step = Commands.practice(table.getValue(key))
                assertEquals(index, step.item?.id)
                assertEquals(if (index == 0) Op.FIND else Op.TAP, step.op)
            }
            listOf("light", "music", "focus").forEachIndexed { index, key ->
                val command = String.format(Locale.ROOT, table.getValue("demo_tap_label"), table.getValue(key))
                val step = Commands.practice(command)
                assertEquals(Op.TAP, step.op)
                assertEquals(index, step.item?.id)
            }
        }
    }

    @Test fun labelsAreNeverTranslatedAcrossRealApps() {
        val search = Item(1, "검색", clickable = true)
        assertEquals(Step(Op.TAP, search), Commands.local("Tap 검색", listOf(search)))
        assertThrows(Refused::class.java) { Commands.local("Tap Search", listOf(search)) }
        assertEquals(Op.TAP, Commands.local("Search 눌러줘", listOf(search.copy(label = "Search"))).op)
    }

    @Test fun stopAndConsentRulesApplyToBothLanguages() {
        listOf("Stop now!", "End session", "멈춰 줘", "세션 종료").forEach { assertTrue(it, Commands.isStop(it)) }
        listOf("Approve", "Authorize", "승인", "예약 확정").forEach { name ->
            val item = Item(1, name, clickable = true)
            val refusal = assertThrows(Refused::class.java) { Commands.check(Step(Op.TAP, item)) }
            assertEquals(R.string.sensitive_tap, refusal.reason)
        }
        listOf("PIN number", "Recovery code", "복구 코드", "보안번호").forEach {
            assertTrue(it, Commands.privateText(it))
        }
    }
}
