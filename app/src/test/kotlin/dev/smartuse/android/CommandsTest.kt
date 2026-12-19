package dev.smartuse.android

import org.junit.Assert.*
import org.junit.Test

class CommandsTest {
    private val music = Item(1, "음악", clickable = true)
    private val list = listOf(music, Item(2, "음악 설정", clickable = false), Item(3, "Text", true, true))
    private fun parse(value: String) = Commands.local(value, list)

    @Test fun particlesAndSpacing() {
        assertEquals(Step(Op.TAP, music), parse("음악을 눌러 줘!"))
        assertEquals(Step(Op.FIND, music), parse("음악 찾아줘"))
        assertEquals(Step(Op.FIND, music), parse("음악"))
        assertEquals(Step(Op.TAP, music), parse("tap 음악"))
    }

    @Test fun exactMatchBeatsPartial() {
        assertEquals(music, parse("음악 눌러줘").item)
        assertEquals(2, parse("설정 찾아줘").item?.id)
    }

    @Test fun ambiguousLabelsCannotTap() {
        assertThrows(Refused::class.java) { parse("음 눌러") }
        assertThrows(Refused::class.java) { Commands.local("음악 눌러", list + music.copy(id = 4)) }
    }

    @Test fun unseenOrDisabledCannotTap() {
        assertThrows(Refused::class.java) { parse("음악 설정 눌러") }
        assertThrows(Refused::class.java) { parse("게임 눌러") }
        assertThrows(Refused::class.java) { Commands.local("음 눌러", listOf(music)) }
    }

    @Test fun namesAndEmojiInText() {
        assertEquals("안녕 🐳", parse("안녕 🐳 입력").text)
        assertEquals("Meet me at 8!", parse("Type Meet me at 8!").text)
    }

    @Test fun inputRequiresSingleFocusedField() {
        assertThrows(Refused::class.java) { Commands.local("안녕 입력", listOf(music)) }
        assertThrows(Refused::class.java) { Commands.local("안녕 입력", list + Item(4, "More", true, true)) }
        assertThrows(Refused::class.java) { Commands.check(Step(Op.TYPE, Item(1, "핀", true), "text")) }
        assertThrows(Refused::class.java) { Commands.check(Step(Op.TYPE, list.last(), "a\nb")) }
        assertThrows(Refused::class.java) { Commands.check(Step(Op.TYPE, list.last(), "a".repeat(241))) }
    }

    @Test fun policyCatchesUntrustedLabels() {
        listOf("결 제", "보내기", "지금 구매", "구독 시작", "삭\u200b제", "allow", "ＰＡＹ", "Send", "Delete").forEach {
            assertThrows(Refused::class.java) { Commands.check(Step(Op.TAP, music.copy(label = it))) }
        }
    }

    @Test fun protectedInputsStayBlocked() {
        listOf("비밀번호", "pass code", "인증 번호", "Credit card", "OTP").forEach {
            assertThrows(Refused::class.java) { Commands.check(Step(Op.TYPE, list.last().copy(label = it), "test")) }
        }
    }

    @Test fun filtering() {
        listOf("com.android.settings", "android", "test.wallet", "test.bank", "app.authenticator").forEach {
            assertTrue(Commands.forbidden(it))
        }
        assertFalse(Commands.forbidden("dev.smartuse.example"))
    }

    @Test fun reservedCommands() {
        assertEquals(Op.STOP, parse("멈춰!").op)
        assertEquals(Op.STOP, parse("STOP").op)
        assertEquals(Op.BACK, parse("뒤로 가기").op)
        assertEquals(Op.DOWN, parse("아래로 내려줘").op)
        assertEquals(Op.UP, parse("Scroll up").op)
    }
}
