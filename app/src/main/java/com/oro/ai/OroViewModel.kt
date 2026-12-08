package com.oro.ai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

class OroViewModel(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    private val store = Store(app)
    private val or = OpenRouterClient(prefs)
    private val pol = PollinationsClient(app, prefs)
    val speech = SpeechManager(app, prefs)
    private val ids = AtomicLong(System.currentTimeMillis())
    private fun nextId() = ids.incrementAndGet()

    val notice = MutableStateFlow<String?>(null)

    // Chat
    val messages = MutableStateFlow(store.loadChat())
    val busy = MutableStateFlow(false)
    val pending = MutableStateFlow<OroAction?>(null)
    val listening = MutableStateFlow(false)
    val autoSpeak = MutableStateFlow(prefs.autoSpeak)
    private var chatJob: Job? = null

    // Tools
    val notes = MutableStateFlow(store.loadNotes())
    val tasks = MutableStateFlow(store.loadTasks())
    val memory = MutableStateFlow(store.loadMemory())
    val reminders = MutableStateFlow(store.loadReminders())

    // Images
    val images = MutableStateFlow(store.loadImages())
    val imgBusy = MutableStateFlow(false)
    val imgError = MutableStateFlow<String?>(null)
    val imgProgress = MutableStateFlow("")
    private var lastImg: List<Any>? = null

    // Settings status
    val orStatus = MutableStateFlow("")

    private fun addMsg(m: ChatMsg) = messages.update { it + m }
    private fun updateMsg(id: Long, text: String, sys: Boolean = false) =
        messages.update { l -> l.map { if (it.id == id) it.copy(text = text, isSystem = sys) else it } }
    private fun persistChat() = store.saveChat(messages.value)

    private fun systemPrompt(): String {
        val now = SimpleDateFormat("EEEE, dd MMM yyyy HH:mm", Locale.US).format(Date())
        val mem = memory.value
        return prefs.systemPrompt.ifBlank { DEFAULT_SYSTEM } +
            "\n\nCurrent date/time: $now\nReply in the same language/style the user uses (Bengali, Banglish or English)." +
            (if (mem.isNotEmpty()) "\n\nThings to remember about the user:\n- " + mem.joinToString("\n- ") { it.text } else "") +
            "\n" + PhoneActions.PROTOCOL
    }

    fun setAutoSpeak(v: Boolean) {
        autoSpeak.value = v
        prefs.autoSpeak = v
        if (!v) speech.stopSpeaking()
    }

    fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty() || busy.value) return
        speech.stopSpeaking()
        pending.value = null
        addMsg(ChatMsg(nextId(), "user", t))
        val aid = nextId()
        addMsg(ChatMsg(aid, "assistant", ""))
        busy.value = true
        chatJob = viewModelScope.launch {
            val hist = ArrayList<Pair<String, String>>()
            hist.add("system" to systemPrompt())
            messages.value.filter { !it.isSystem && it.id != aid && it.text.isNotBlank() }
                .takeLast(20).forEach { hist.add(it.role to it.text) }
            try {
                val reply = runChat(hist) { partial -> updateMsg(aid, PhoneActions.parse(partial).first) }
                val (clean, action) = PhoneActions.parse(reply)
                updateMsg(aid, clean.ifBlank { "…" })
                if (action != null) pending.value = action
                if (autoSpeak.value && clean.isNotBlank()) speak(clean)
            } catch (e: ApiException) {
                updateMsg(aid, "⚠️ ${e.message}", true)
            } catch (e: kotlinx.coroutines.CancellationException) {
                updateMsg(aid, messages.value.firstOrNull { it.id == aid }?.text?.ifBlank { "⏹ থামানো হয়েছে" } ?: "⏹", true)
                throw e
            } catch (e: Exception) {
                updateMsg(aid, "⚠️ অপ্রত্যাশিত সমস্যা: ${e.message}", true)
            } finally {
                busy.value = false
                persistChat()
            }
        }
    }

    private suspend fun runChat(hist: List<Pair<String, String>>, onPartial: (String) -> Unit): String {
        val primary = prefs.orModel
        val fb = prefs.orFallback
        try {
            return or.chat(primary, hist, prefs.streaming, prefs.maxTokens, prefs.temperature, onPartial)
        } catch (e: ApiException) {
            if (fb.isBlank() || fb == primary || e.code == 401) throw e
            addMsg(ChatMsg(nextId(), "assistant", "ℹ️ $primary ব্যর্থ: ${e.message}\nফলব্যাক model ($fb) ব্যবহার করা হচ্ছে।", true))
            return or.chat(fb, hist, prefs.streaming, prefs.maxTokens, prefs.temperature, onPartial)
        }
    }

    fun stopChat() {
        chatJob?.cancel()
    }

    fun clearChat() {
        chatJob?.cancel()
        messages.value = emptyList()
        pending.value = null
        persistChat()
    }

    fun approve() {
        val a = pending.value ?: return
        pending.value = null
        val result = when (a.type) {
            "set_reminder" -> addReminder(a.s("text"), a.args.optInt("minutes", 10).toLong())
            "add_note" -> { addNote(a.s("text")); "✅ নোট সেভ হয়েছে" }
            "add_task" -> { addTask(a.s("text")); "✅ টাস্ক যোগ হয়েছে" }
            "remember" -> { addMemory(a.s("text")); "✅ মনে রাখা হয়েছে" }
            else -> PhoneActions.execute(getApplication(), a)
        }
        addMsg(ChatMsg(nextId(), "assistant", result, true))
        persistChat()
    }

    fun reject() {
        pending.value = null
        addMsg(ChatMsg(nextId(), "assistant", "❌ action বাতিল করা হয়েছে", true))
        persistChat()
    }

    // Voice
    fun speak(text: String) {
        viewModelScope.launch { speech.speak(text)?.let { notice.value = it } }
    }

    fun startListening(onPartial: (String) -> Unit) {
        speech.stopSpeaking()
        listening.value = true
        speech.startListening(
            onPart = onPartial,
            onFin = { t -> listening.value = false; onPartial(""); send(t) },
            onErr = { m -> listening.value = false; notice.value = m }
        )
    }

    fun stopListening() {
        speech.stopListening()
        listening.value = false
    }

    // Tools
    fun addTask(t: String) {
        if (t.isBlank()) return
        tasks.update { listOf(Task(nextId(), t.trim(), false)) + it }
        store.saveTasks(tasks.value)
    }

    fun toggleTask(id: Long) {
        tasks.update { l -> l.map { if (it.id == id) it.copy(done = !it.done) else it } }
        store.saveTasks(tasks.value)
    }

    fun deleteTask(id: Long) {
        tasks.update { l -> l.filter { it.id != id } }
        store.saveTasks(tasks.value)
    }

    fun addNote(t: String) {
        if (t.isBlank()) return
        notes.update { listOf(Note(nextId(), t.trim())) + it }
        store.saveNotes(notes.value)
    }

    fun deleteNote(id: Long) {
        notes.update { l -> l.filter { it.id != id } }
        store.saveNotes(notes.value)
    }

    fun addMemory(t: String) {
        if (t.isBlank()) return
        memory.update { listOf(MemoryItem(nextId(), t.trim())) + it }
        store.saveMemory(memory.value)
    }

    fun deleteMemory(id: Long) {
        memory.update { l -> l.filter { it.id != id } }
        store.saveMemory(memory.value)
    }

    fun addReminder(text: String, minutes: Long): String {
        if (text.isBlank()) return "⚠️ রিমাইন্ডারের লেখা নেই"
        val r = Reminder(nextId(), text.trim(), System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L)
        return try {
            Reminders.schedule(getApplication(), r)
            reminders.update { listOf(r) + it }
            store.saveReminders(reminders.value)
            "✅ রিমাইন্ডার সেট হয়েছে: $minutes মিনিট পরে (Notification permission লাগবে)"
        } catch (e: Exception) {
            "⚠️ রিমাইন্ডার সেট হয়নি: ${e.message}"
        }
    }

    fun deleteReminder(r: Reminder) {
        try { Reminders.cancel(getApplication(), r) } catch (_: Exception) {}
        reminders.update { l -> l.filter { it.id != r.id } }
        store.saveReminders(reminders.value)
    }

    // OpenRouter test
    fun testOpenRouter() {
        viewModelScope.launch {
            orStatus.value = "⏳ পরীক্ষা চলছে..."
            orStatus.value = try {
                val r = or.chat(prefs.orModel, listOf("user" to "Reply with exactly: OK"), false, 16, 0f)
                "✅ সংযোগ সফল • ${prefs.orModel} → ${r.trim().take(40)}"
            } catch (e: ApiException) {
                "❌ ${e.message}"
            } catch (e: Exception) {
                "❌ ${e.message}"
            }
        }
    }

    // Images
    private suspend fun enhancePrompt(p: String): String = or.chat(
        prefs.orModel,
        listOf(
            "system" to "Rewrite the user's idea (may be Bengali, Banglish or English) as one detailed English text-to-image prompt. " +
                "Keep the original intention exactly. Add style, lighting, composition. Output only the prompt.",
            "user" to p
        ),
        false, 300, 0.7f
    ).trim()

    fun generateImages(prompt: String, w: Int, h: Int, count: Int, enhance: Boolean) {
        if (prompt.isBlank() || imgBusy.value) return
        lastImg = listOf(prompt, w, h, count, enhance)
        prefs.enhance = enhance
        viewModelScope.launch {
            imgBusy.value = true
            imgError.value = null
            try {
                var p = prompt.trim()
                if (enhance) {
                    imgProgress.value = "Prompt উন্নত করা হচ্ছে..."
                    try {
                        p = enhancePrompt(p)
                    } catch (e: ApiException) {
                        notice.value = "Prompt enhance হয়নি (${e.message}) — মূল prompt ব্যবহার হচ্ছে"
                    }
                }
                repeat(count) { i ->
                    imgProgress.value = "ছবি ${i + 1}/$count তৈরি হচ্ছে..."
                    val f = pol.generate(p, w, h, Random.nextLong(1, 999_999))
                    images.update { listOf(GenImage(nextId(), f.name, p)) + it }
                    store.saveImages(images.value)
                }
            } catch (e: ApiException) {
                imgError.value = e.message
            } catch (e: Exception) {
                imgError.value = "সমস্যা: ${e.message}"
            } finally {
                imgBusy.value = false
                imgProgress.value = ""
            }
        }
    }

    fun retryImage() {
        val l = lastImg ?: return
        generateImages(l[0] as String, l[1] as Int, l[2] as Int, l[3] as Int, l[4] as Boolean)
    }

    fun deleteImage(g: GenImage) {
        try { File(getApplication<Application>().filesDir, "images/${g.file}").delete() } catch (_: Exception) {}
        images.update { l -> l.filter { it.id != g.id } }
        store.saveImages(images.value)
    }

    override fun onCleared() {
        speech.release()
    }
}
