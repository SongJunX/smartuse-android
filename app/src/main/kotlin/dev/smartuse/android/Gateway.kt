package dev.smartuse.android

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI

internal class Gateway private constructor(private val url: URI, private val token: String) {
    val origin: String get() = url.toString().removeSuffix("/v1/plan")

    companion object {
        fun create(base: String, token: String): Gateway {
            val uri = URI(base.trim().trimEnd('/'))
            require(!uri.host.isNullOrEmpty() && uri.rawUserInfo == null && uri.query == null && uri.fragment == null)
            require(uri.scheme == "https" || (uri.scheme == "http" && uri.host == "127.0.0.1"))
            require(uri.rawPath.isEmpty() && uri.port in -1..65535 && uri.port != 0)
            require(!token.startsWith("sk-", ignoreCase = true))
            require(token.matches(Regex("[a-zA-Z0-9._~-]{32,128}")))
            return Gateway(URI("$uri/v1/plan"), token)
        }

        fun payload(goal: String, items: List<Item>): String {
            require(goal.isNotBlank() && goal.length <= 400 && items.size <= 60)
            if (Commands.privateText(goal) || items.any { Commands.privateText(it.label) }) {
                block(R.string.ai_private)
            }
            val elements = JSONArray()
            items.forEach {
                elements.put(JSONObject().put("id", it.id).put("label", it.label).put("editable", it.editable))
            }
            return JSONObject().put("platform", "android").put("goal", goal)
                .put("elements", elements).put("history", JSONArray()).toString()
        }

        fun decode(body: String, items: List<Item>): Suggestion {
            val obj = JSONObject(body)
            if (obj.length() != 4 || !obj.has("id") || obj.opt("action") !is String ||
                obj.opt("text") !is String || obj.opt("message") !is String) block(R.string.ai_invalid)
            val action = obj.getString("action")
            if (action != "type" && obj.getString("text").isNotEmpty()) block(R.string.ai_extra_text)
            if (action !in setOf("find", "tap", "type") && !obj.isNull("id")) block(R.string.ai_extra_target)
            val op = when (action) {
                "ask", "done" -> return Suggestion(null, obj.getString("message").take(500))
                "tap" -> Op.TAP
                "find" -> Op.FIND
                "type" -> Op.TYPE
                "scrollDown" -> Op.DOWN
                "scrollUp" -> Op.UP
                "back" -> Op.BACK
                else -> block(R.string.ai_unsupported)
            }
            val item = if (op in setOf(Op.FIND, Op.TAP, Op.TYPE)) {
                val id = obj.opt("id") as? Int ?: block(R.string.ai_bad_id)
                items.singleOrNull { it.id == id } ?: block(R.string.ai_missing_item)
            } else null
            val text = if (op == Op.TYPE) obj.getString("text") else ""
            return Suggestion(Commands.check(Step(op, item, text)), obj.getString("message").take(500))
        }
    }

    fun suggest(payload: String, items: List<Item>): Suggestion {
        val http = url.toURL().openConnection() as HttpURLConnection
        try {
            http.instanceFollowRedirects = false
            http.requestMethod = "POST"
            http.doOutput = true
            http.doInput = true
            http.useCaches = false
            http.connectTimeout = 6000
            http.readTimeout = 22000
            http.setRequestProperty("Authorization", "Bearer $token")
            http.setRequestProperty("Content-Type", "application/json")
            http.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            if (http.responseCode != 200) block(R.string.ai_server_error, http.responseCode)
            val body = http.inputStream.bufferedReader().use { reader ->
                buildString {
                    val chunk = CharArray(1024)
                    while (true) {
                        val n = reader.read(chunk)
                        if (n < 0) break
                        if (length + n > 8192) block(R.string.ai_long)
                        append(chunk, 0, n)
                    }
                }
            }
            return decode(body, items)
        } finally {
            http.disconnect()
        }
    }
}

internal data class Suggestion(val step: Step?, val note: String)
