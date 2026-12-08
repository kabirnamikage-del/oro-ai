package com.oro.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ChatMsg(val id: Long, val role: String, val text: String, val isSystem: Boolean = false)
data class Note(val id: Long, val text: String)
data class Task(val id: Long, val text: String, val done: Boolean)
data class Reminder(val id: Long, val text: String, val at: Long)
data class MemoryItem(val id: Long, val text: String)
data class GenImage(val id: Long, val file: String, val prompt: String)

class Store(private val ctx: Context) {
    private fun <T> load(name: String, f: (JSONObject) -> T): List<T> {
        val a = try { JSONArray(File(ctx.filesDir, name).readText()) } catch (e: Exception) { return emptyList() }
        return (0 until a.length()).mapNotNull { i -> try { f(a.getJSONObject(i)) } catch (e: Exception) { null } }
    }

    private fun <T> save(name: String, l: List<T>, f: (T) -> JSONObject) {
        try {
            val a = JSONArray()
            l.forEach { a.put(f(it)) }
            File(ctx.filesDir, name).writeText(a.toString())
        } catch (_: Exception) {
        }
    }

    fun loadChat() = load("chat.json") { ChatMsg(it.getLong("id"), it.getString("role"), it.getString("text"), it.optBoolean("sys")) }
    fun saveChat(l: List<ChatMsg>) = save("chat.json", l.takeLast(200)) {
        JSONObject().put("id", it.id).put("role", it.role).put("text", it.text).put("sys", it.isSystem)
    }

    fun loadNotes() = load("notes.json") { Note(it.getLong("id"), it.getString("text")) }
    fun saveNotes(l: List<Note>) = save("notes.json", l) { JSONObject().put("id", it.id).put("text", it.text) }

    fun loadTasks() = load("tasks.json") { Task(it.getLong("id"), it.getString("text"), it.optBoolean("done")) }
    fun saveTasks(l: List<Task>) = save("tasks.json", l) { JSONObject().put("id", it.id).put("text", it.text).put("done", it.done) }

    fun loadMemory() = load("memory.json") { MemoryItem(it.getLong("id"), it.getString("text")) }
    fun saveMemory(l: List<MemoryItem>) = save("memory.json", l) { JSONObject().put("id", it.id).put("text", it.text) }

    fun loadReminders() = load("reminders.json") { Reminder(it.getLong("id"), it.getString("text"), it.getLong("at")) }
    fun saveReminders(l: List<Reminder>) = save("reminders.json", l) { JSONObject().put("id", it.id).put("text", it.text).put("at", it.at) }

    fun loadImages() = load("images.json") { GenImage(it.getLong("id"), it.getString("file"), it.getString("prompt")) }
    fun saveImages(l: List<GenImage>) = save("images.json", l) { JSONObject().put("id", it.id).put("file", it.file).put("prompt", it.prompt) }
}
