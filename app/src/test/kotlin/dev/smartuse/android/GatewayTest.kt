package dev.smartuse.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GatewayTest {
    private val items = listOf(Item(1, "지도", clickable = true, location = "private"),
        Item(2, "일반 입력란", true, true), Item(3, "전송", clickable = true))

    @Test fun transportIsRestricted() {
        assertEquals("https://example.org", Gateway.create("https://example.org/", "a".repeat(48)).origin)
        assertEquals("http://127.0.0.1:9000", Gateway.create("http://127.0.0.1:9000", "a".repeat(48)).origin)
        listOf("http://192.168.1.7", "http://127.0.0.1.other", "https://token@host",
            "https://host/?a=b", "https://host/#foo", "file:///opt").forEach {
            assertThrows(IllegalArgumentException::class.java) { Gateway.create(it, "a".repeat(48)) }
        }
        assertThrows(IllegalArgumentException::class.java) { Gateway.create("https://host", "a\nb") }
    }

    @Test fun rejectApiKeysAndRecognizableSensitiveData() {
        assertThrows(IllegalArgumentException::class.java) { Gateway.create("https://example.org", "sk-" + "x".repeat(48)) }
        for (value in listOf("test@example.org", "010-0000-1111", "123456", "비밀번호", "sk-" + "x".repeat(20))) {
            assertThrows(Refused::class.java) { Gateway.payload(value, items) }
            assertThrows(Refused::class.java) { Gateway.payload("도움", listOf(Item(1, value))) }
        }
    }

    @Test fun payloadExcludesLocalMetadata() {
        val body = Gateway.payload("길 찾기", items)
        assertFalse(body.contains("private"))
        assertFalse(body.contains("focused"))
        assertFalse(body.contains("clickable"))
        val request = JSONObject(body)
        assertEquals("android", request.getString("platform"))
        assertEquals(0, request.getJSONArray("history").length())
        assertEquals(3, request.getJSONArray("elements").length())
    }

    @Test fun knownTargetCanBeSuggested() {
        val step = Gateway.decode("""{"action":"tap","id":1,"message":"Open","text":""}""", items).step
        assertEquals(Step(Op.TAP, items[0]), step)
    }

    @Test fun suggestionsAreAlwaysSubjectToLocalRules() {
        for (pair in listOf("tap" to "3", "tap" to "99", "type" to "1", "tap" to "1.5",
            "tap" to "\"1\"", "shell" to "1", "install" to "1", "tap" to "null")) {
            assertThrows(Refused::class.java) {
                Gateway.decode("""{"action":"${pair.first}","id":${pair.second},"message":"ok","text":"hello"}""", items)
            }
        }
    }

    @Test fun invalidResponseCannotSmuggleAnotherAction() {
        assertThrows(Refused::class.java) {
            Gateway.decode("""{"action":"tap","id":1,"message":"go","text":"not empty"}""", items)
        }
        assertThrows(Refused::class.java) {
            Gateway.decode("""{"action":"done","message":"tap 1","text":"","id":1}""", items)
        }
    }

    @Test fun answersDoNotCarryExecutableActions() {
        val r = Gateway.decode("""{"action":"done","message":"tap 1","text":"","id":null}""", items)
        assertNull(r.step)
        assertEquals("tap 1", r.note)
    }
}
