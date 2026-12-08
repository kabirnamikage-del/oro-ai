package com.oro.ai

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import android.content.Context

object Net {
    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .build()
    }
    val JSON = "application/json".toMediaType()
}

class OpenRouterClient(private val prefs: Prefs) {
    private val url = "https://openrouter.ai/api/v1/chat/completions"

    private fun friendly(code: Int, raw: String): String {
        val msg = try {
            JSONObject(raw).optJSONObject("error")?.optString("message")
        } catch (e: Exception) {
            null
        } ?: raw.take(200)
        return when (code) {
            401 -> "OpenRouter API key সঠিক নয় বা নেই। Settings-এ key দিন।"
            402 -> "OpenRouter credit শেষ। Credit যোগ করুন বা free model ব্যবহার করুন।"
            404 -> "Model পাওয়া যায়নি বা এখন available নয়: $msg"
            429 -> "Rate limit: কিছুক্ষণ পর আবার চেষ্টা করুন। $msg"
            else -> "OpenRouter error $code: $msg"
        }
    }

    suspend fun chat(
        model: String,
        messages: List<Pair<String, String>>,
        stream: Boolean,
        maxTokens: Int,
        temperature: Float,
        onPartial: (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        if (prefs.orKey.isBlank()) throw ApiException("OpenRouter API key দেওয়া হয়নি। Settings থেকে key দিন।", 401)
        if (model.isBlank()) throw ApiException("Model ID দেওয়া হয়নি।")
        val msgs = JSONArray()
        messages.forEach { msgs.put(JSONObject().put("role", it.first).put("content", it.second)) }
        val body = JSONObject()
            .put("model", model)
            .put("messages", msgs)
            .put("max_tokens", maxTokens)
            .put("temperature", temperature.toDouble())
            .put("stream", stream)
        val req = Request.Builder().url(url)
            .header("Authorization", "Bearer ${prefs.orKey}")
            .header("HTTP-Referer", "https://github.com/oro-ai")
            .header("X-Title", "ORO AI")
            .post(body.toString().toRequestBody(Net.JSON))
            .build()
        try {
            Net.http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw ApiException(friendly(resp.code, resp.body?.string() ?: ""), resp.code)
                val result: String
                if (!stream) {
                    val raw = resp.body?.string() ?: throw ApiException("খালি উত্তর এসেছে")
                    val o = JSONObject(raw)
                    if (o.has("error")) throw ApiException(friendly(o.optJSONObject("error")?.optInt("code", 0) ?: 0, raw))
                    result = o.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "")
                } else {
                    val src = resp.body?.source() ?: throw ApiException("খালি উত্তর এসেছে")
                    val sb = StringBuilder()
                    while (!src.exhausted()) {
                        val line = src.readUtf8Line() ?: break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data == "[DONE]") break
                        val o = try { JSONObject(data) } catch (e: Exception) { continue }
                        if (o.has("error")) throw ApiException(friendly(o.optJSONObject("error")?.optInt("code", 0) ?: 0, data))
                        val delta = o.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")
                            ?.optString("content", "") ?: ""
                        if (delta.isNotEmpty() && delta != "null") {
                            sb.append(delta)
                            onPartial(sb.toString())
                        }
                    }
                    result = sb.toString()
                }
                if (result.isBlank()) throw ApiException("মডেল কোনো উত্তর দেয়নি। অন্য model চেষ্টা করুন।")
                result
            }
        } catch (e: IOException) {
            throw ApiException("ইন্টারনেট/নেটওয়ার্ক সমস্যা: ${e.message}")
        }
    }
}

class PollinationsClient(private val ctx: Context, private val prefs: Prefs) {
    suspend fun generate(prompt: String, w: Int, h: Int, seed: Long): File = withContext(Dispatchers.IO) {
        val p = prompt.take(1500)
        val model = prefs.polModel.ifBlank { "flux" }
        val url = "https://gen.pollinations.ai/image/" + Uri.encode(p) +
            "?model=" + Uri.encode(model) + "&width=$w&height=$h&seed=$seed"
        val rb = Request.Builder().url(url)
        if (prefs.polKey.isNotBlank()) rb.header("Authorization", "Bearer ${prefs.polKey}")
        try {
            Net.http.newCall(rb.build()).execute().use { resp ->
                val ct = resp.header("Content-Type") ?: ""
                if (!resp.isSuccessful || !ct.startsWith("image")) {
                    val raw = try { resp.body?.string() ?: "" } catch (e: Exception) { "" }
                    val detail = try {
                        JSONObject(raw).optJSONObject("error")?.optString("message") ?: raw.take(160)
                    } catch (e: Exception) {
                        raw.take(160)
                    }
                    val msg = when (resp.code) {
                        401, 403 -> "Pollinations API key লাগবে বা সঠিক নয় (enter.pollinations.ai থেকে key নিন)।"
                        402 -> "Pollinations credit (pollen) শেষ।"
                        429 -> "Pollinations rate limit। একটু পরে আবার চেষ্টা করুন।"
                        else -> "Pollinations error ${resp.code}: $detail"
                    }
                    throw ApiException(msg, resp.code)
                }
                val ext = when {
                    ct.contains("png") -> "png"
                    ct.contains("webp") -> "webp"
                    else -> "jpg"
                }
                val bytes = resp.body?.bytes() ?: throw ApiException("খালি ছবি এসেছে")
                val dir = File(ctx.filesDir, "images").apply { mkdirs() }
                val f = File(dir, "img_${System.currentTimeMillis()}_$seed.$ext")
                f.writeBytes(bytes)
                f
            }
        } catch (e: IOException) {
            throw ApiException("ইন্টারনেট/নেটওয়ার্ক সমস্যা: ${e.message}")
        }
    }
}
