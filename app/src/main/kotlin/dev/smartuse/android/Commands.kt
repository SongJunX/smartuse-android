package dev.smartuse.android

import java.text.Normalizer
import java.util.Locale

/** Identifiers are meaningful only within one immutable, visible screen. */
internal data class Item(
    val id: Int,
    val label: String,
    val editable: Boolean = false,
    val focused: Boolean = false,
    val clickable: Boolean = false,
    val location: String = "",
)

internal enum class Op { FIND, TAP, TYPE, DOWN, UP, BACK, STOP }
internal data class Step(val op: Op, val item: Item? = null, val text: String = "")

internal class Refused(val reason: Int, val values: Array<out Any>) : Exception()
internal fun block(reason: Int, vararg values: Any): Nothing = throw Refused(reason, values)

internal object Commands {
    private val sensitive = Regex(
        "결제|지불|입금|구매|구독|주문|송금|이체|전송|발송|보내|공유|게시|삭제|지우|탈퇴|초기화|제출|허용|동의|로그인|로그아웃|승인|결재|예약확정|비밀|인증|비번|비밀번호|통화|" +
            "pay|buy|purchase|order|checkout|transfer|subscribe|send|post|share|publish|erase|remove|delete|reset|submit|allow|permission|agree|sign(in|out)|log(in|out)|password|passcode|unlock|confirm|accept|call|authorize|approve|booknow"
    )
    private val credentials = Regex(
        "비밀번호|비번|일회용|인증번호|인증코드|보안코드|카드번호|주민등록번호|password|passcode|verificationcode|securitycode|creditcard|cardnumber|onetimecode|^pin$|^otp$|pin번호|^핀번호$|일회용암호|복구코드|보안번호|recoverycode|passphrase|onetimepassword|^pin(number|code)$"
    )

    private val privatePattern = Regex("""(?i)sk-[\w-]{8,}|bearer\s+\S+|[\w.%+-]+@[\w.-]+\.[a-z]{2,}|(?:\d[\s.\-]?){6,}""")
    fun privateText(label: String) = restricted(label) || privatePattern.containsMatchIn(
        Normalizer.normalize(label, Normalizer.Form.NFKC)
    )

    private val punctuation = Regex("[^\\p{L}\\p{N}]")
    private fun norm(s: String) = Normalizer.normalize(s, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT).replace(punctuation, "")

    fun restricted(label: String) = credentials.containsMatchIn(norm(label))
    fun risky(label: String) = sensitive.containsMatchIn(norm(label))
    fun forbidden(pkg: String) = pkg.lowercase(Locale.ROOT).let {
        it == "android" || listOf("systemui", "settings", "permissioncontroller", "packageinstaller",
            "keyguard", "password", "authenticator", "wallet", "bank", "pay", "keychain",
            "keyguard", "credential", "launcher", "devicepolicy").any(it::contains)
    }

    fun check(step: Step): Step {
        when (step.op) {
            Op.FIND -> if (step.item == null) block(R.string.no_highlight)
            Op.TAP -> {
                val item = step.item ?: block(R.string.no_target)
                if (!item.clickable) block(R.string.cannot_tap)
                if (risky(item.label)) block(R.string.sensitive_tap)
            }
            Op.TYPE -> {
                val item = step.item ?: block(R.string.select_field)
                if (!item.editable || !item.focused || restricted(item.label)) {
                    block(R.string.plain_field)
                }
                if (privateText(step.text)) block(R.string.sensitive_type)
                if (step.text.isBlank() || step.text.length > 240 || step.text.any { it.isISOControl() }) {
                    block(R.string.one_line)
                }
            }
            else -> Unit
        }
        return step
    }

    private fun match(key: String, items: List<Item>, partial: Boolean): Item {
        val name = norm(key)
        if (name.isBlank()) block(R.string.need_name)
        val exact = items.filter { norm(it.label) == name }
        val matches = if (partial && exact.isEmpty()) items.filter { norm(it.label).contains(name) } else exact
        return when (matches.size) {
            0 -> block(R.string.not_found, key)
            1 -> matches.first()
            else -> block(R.string.ambiguous, matches.size)
        }
    }

    // Practice recognizes either language regardless of the interface selection.
    private val demoItems = listOf("Lights", "Music", "Focus", "조명", "음악", "집중")
        .mapIndexed { index, name -> Item(index % 3, name, clickable = true) }
    fun practice(command: String) = local(command, demoItems)

    private val verbLast = Regex("^(.+?)(?:을|를)?\\s*(찾아줘|찾아 줘|찾기|어디야|보여줘|눌러줘|눌러 줘|눌러|누르기|클릭|입력해줘|입력해 줘|입력)$")
    private val verbFirst = Regex("^(tap|click|find|show|type)\\s+(.+)$", RegexOption.IGNORE_CASE)

    fun isStop(command: String) = norm(command) in setOf("끝", "정지", "멈춰", "중지", "종료", "멈춰줘", "세션종료", "중단", "stop", "stopnow", "endsession", "stoplistening")

    fun local(command: String, items: List<Item>): Step {
        val input = command.trim().trimEnd('.', '?', '!', '。').trim()
        if (isStop(command)) return Step(Op.STOP)
        val simple = when (norm(input)) {
            "아래", "아래로", "내려", "내려줘", "아래로스크롤", "아래로내려줘", "scrolldown", "down" -> Op.DOWN
            "위", "위로", "올려", "올려줘", "위로스크롤", "위로올려줘", "scrollup", "up" -> Op.UP
            "뒤로", "뒤로가기", "뒤로가", "이전", "goback", "back" -> Op.BACK
            else -> null
        }
        if (simple != null) return Step(simple)

        val first = verbFirst.matchEntire(input)
        val last = verbLast.matchEntire(input)
        val verb = first?.groupValues?.get(1)?.lowercase(Locale.ROOT) ?: last?.groupValues?.get(2)
        val value = (first?.groupValues?.get(2) ?: last?.groupValues?.get(1) ?: input)
            .trim().trim('‘', '’', '"', '“', '”', '\'')
        if (verb == "type" || verb?.startsWith("입력") == true) {
            val text = if (first != null) command.trim().substringAfter(' ').trim()
                else last!!.groupValues[1].trim().trim('‘', '’', '"', '“', '”', '\'')
            return check(Step(Op.TYPE, items.singleOrNull { it.editable && it.focused }, text))
        }

        val op = when {
            verb == "tap" || verb == "click" || verb == "클릭" || verb == "누르기" || verb?.startsWith("눌러") == true -> Op.TAP
            else -> Op.FIND
        }
        return check(Step(op, match(value, items, partial = op == Op.FIND)))
    }
}
