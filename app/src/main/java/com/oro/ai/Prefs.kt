package com.oro.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

const val DEFAULT_SYSTEM =
    "You are ORO AI, the user's personal digital assistant. You are helpful, intelligent, concise when appropriate, " +
        "capable of Bengali, Banglish and English, and you must never claim to have performed an action unless the Android system confirms it."

class ApiException(message: String, val code: Int = 0) : Exception(message)

class Prefs(ctx: Context) {
    private val sp: SharedPreferences = try {
        val key = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            ctx, "oro_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) {
        ctx.getSharedPreferences("oro_plain", Context.MODE_PRIVATE)
    }

    private fun str(key: String, def: String = "") = object : ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): String = sp.getString(key, def) ?: def
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
            sp.edit().putString(key, value).apply()
        }
    }

    private fun bool(key: String, def: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean = sp.getBoolean(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            sp.edit().putBoolean(key, value).apply()
        }
    }

    private fun int(key: String, def: Int) = object : ReadWriteProperty<Any?, Int> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Int = sp.getInt(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            sp.edit().putInt(key, value).apply()
        }
    }

    private fun flt(key: String, def: Float) = object : ReadWriteProperty<Any?, Float> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Float = sp.getFloat(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Float) {
            sp.edit().putFloat(key, value).apply()
        }
    }

    // OpenRouter
    var orKey by str("orKey")
    var orModel by str("orModel", "openai/gpt-4o-mini")
    var orFallback by str("orFallback")
    var maxTokens by int("maxTokens", 1024)
    var temperature by flt("temperature", 0.7f)
    var streaming by bool("streaming", true)
    var systemPrompt by str("systemPrompt", DEFAULT_SYSTEM)

    // Pollinations
    var polKey by str("polKey")
    var polModel by str("polModel", "flux")
    var enhance by bool("enhance", true)

    // Voice
    var elKey by str("elKey")
    var elVoice by str("elVoice")
    var elEnabled by bool("elEnabled", false)
    var autoSpeak by bool("autoSpeak", false)
    var sttLang by str("sttLang", "bn-BD")
}
