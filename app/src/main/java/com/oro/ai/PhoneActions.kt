package com.oro.ai

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.MediaStore
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File

data class OroAction(val type: String, val args: JSONObject) {
    fun s(k: String): String = args.optString(k, "")
}

object PhoneActions {
    const val PROTOCOL = """
Phone actions: if (and only if) the user clearly asks you to do something on the phone, write a short normal reply, then on a NEW final line output exactly: ORO_ACTION: {json}
Supported json forms:
{"type":"open_app","app":"app name"}
{"type":"youtube_search","query":"..."}
{"type":"call","target":"contact name or number"}
{"type":"whatsapp","target":"contact name or number","text":"message"}
{"type":"email","to":"address","subject":"...","body":"..."}
{"type":"web_search","query":"..."}
{"type":"set_reminder","text":"...","minutes":10}
{"type":"add_note","text":"..."}
{"type":"add_task","text":"..."}
{"type":"remember","text":"a durable fact about the user"}
The user must approve each action and Android performs it, so say you are preparing it, never that it is already done. Output at most one ORO_ACTION line and never output it otherwise.
"""

    private val regex = Regex("ORO_ACTION:\\s*(\\{.*\\})", RegexOption.DOT_MATCHES_ALL)

    fun parse(reply: String): Pair<String, OroAction?> {
        val m = regex.find(reply) ?: return reply.substringBefore("ORO_ACTION:").trim() to null
        val clean = reply.replace(m.value, "").trim()
        return try {
            val o = JSONObject(m.groupValues[1])
            clean to OroAction(o.getString("type"), o)
        } catch (e: Exception) {
            clean to null
        }
    }

    fun describe(a: OroAction): String = when (a.type) {
        "open_app" -> "অ্যাপ খুলবে: ${a.s("app")}"
        "youtube_search" -> "YouTube-এ খুঁজবে: ${a.s("query")}"
        "call" -> "ডায়ালার খুলবে: ${a.s("target")}"
        "whatsapp" -> "WhatsApp খুলবে: ${a.s("target")} ${a.s("text")}"
        "email" -> "Email তৈরি করবে: ${a.s("to")} — ${a.s("subject")}"
        "web_search" -> "ব্রাউজারে খুঁজবে: ${a.s("query")}"
        "set_reminder" -> "রিমাইন্ডার: ${a.s("text")} (${a.args.optInt("minutes", 10)} মিনিট পরে)"
        "add_note" -> "নোট সেভ করবে: ${a.s("text")}"
        "add_task" -> "টাস্ক যোগ করবে: ${a.s("text")}"
        "remember" -> "মনে রাখবে: ${a.s("text")}"
        else -> "অজানা action: ${a.type}"
    }

    private fun launch(ctx: Context, i: Intent, ok: String): String = try {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        "✅ $ok"
    } catch (e: ActivityNotFoundException) {
        "⚠️ এই কাজের জন্য কোনো অ্যাপ পাওয়া যায়নি"
    } catch (e: Exception) {
        "⚠️ ব্যর্থ: ${e.message}"
    }

    private fun findNumber(ctx: Context, name: String): String? {
        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        ctx.contentResolver.query(
            Phone.CONTENT_URI, arrayOf(Phone.NUMBER), "${Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$name%"), null
        )?.use { if (it.moveToFirst()) return it.getString(0) }
        return null
    }

    private fun resolveNumber(ctx: Context, target: String): String? {
        val digits = target.filter { it.isDigit() || it == '+' }
        return if (digits.length >= 6) digits else findNumber(ctx, target)
    }

    fun openApp(ctx: Context, name: String): String {
        val pm = ctx.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(main, 0)
        val n = name.trim().lowercase()
        val hit = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == n }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(n) }
            ?: return "⚠️ \"$name\" নামে কোনো অ্যাপ পাওয়া যায়নি"
        val i = pm.getLaunchIntentForPackage(hit.activityInfo.packageName)
            ?: return "⚠️ অ্যাপ খোলা যায়নি"
        return launch(ctx, i, "${hit.loadLabel(pm)} খোলা হয়েছে")
    }

    fun execute(ctx: Context, a: OroAction): String = when (a.type) {
        "open_app" -> openApp(ctx, a.s("app"))
        "youtube_search" -> launch(
            ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(a.s("query")))),
            "YouTube সার্চ খোলা হয়েছে"
        )
        "web_search" -> launch(
            ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(a.s("query")))),
            "ব্রাউজার খোলা হয়েছে"
        )
        "call" -> {
            val num = resolveNumber(ctx, a.s("target"))
            if (num == null) {
                launch(ctx, Intent(Intent.ACTION_DIAL), "ডায়ালার খোলা হয়েছে (নাম খুঁজতে Contacts permission দিন)")
            } else {
                launch(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")), "ডায়ালার খোলা হয়েছে — কল বাটন আপনি চাপুন")
            }
        }
        "whatsapp" -> {
            val num = resolveNumber(ctx, a.s("target"))
            val text = a.s("text")
            if (num != null) {
                val digits = num.filter { it.isDigit() }
                launch(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=" + Uri.encode(text))), "WhatsApp খোলা হয়েছে — Send আপনি চাপুন")
            } else {
                val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).setPackage("com.whatsapp")
                launch(ctx, i, "WhatsApp খোলা হয়েছে — কাকে পাঠাবেন বেছে নিন")
            }
        }
        "email" -> {
            val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                .putExtra(Intent.EXTRA_EMAIL, arrayOf(a.s("to")))
                .putExtra(Intent.EXTRA_SUBJECT, a.s("subject"))
                .putExtra(Intent.EXTRA_TEXT, a.s("body"))
            launch(ctx, i, "Email draft খোলা হয়েছে — Send আপনি চাপুন")
        }
        else -> "⚠️ এই action সমর্থিত নয়: ${a.type}"
    }
}

fun mimeOf(file: File): String = when (file.extension.lowercase()) {
    "png" -> "image/png"
    "webp" -> "image/webp"
    else -> "image/jpeg"
}

fun saveToGallery(ctx: Context, file: File): Boolean {
    val v = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Images.Media.MIME_TYPE, mimeOf(file))
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ORO")
    }
    val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return false
    ctx.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
    return true
}

fun shareImage(ctx: Context, file: File) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    val i = Intent(Intent.ACTION_SEND).apply {
        type = mimeOf(file)
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
