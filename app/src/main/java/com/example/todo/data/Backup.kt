package com.example.todo.data

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

object Backup {
    private fun JSONArray.objs(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.str(k: String): String? = if (has(k) && !isNull(k)) getString(k) else null

    suspend fun export(db: TodoDatabase, s: Settings): String {
        val dao = db.dao()
        val cats = dao.getCategories()
        val tasks = dao.getTasks()
        val memos = dao.getMemos()
        val subs = dao.getSubTasks()
        val comps = dao.getCompletions()

        val root = JSONObject()
        root.put("version", 1)

        val so = JSONObject()
        so.put("name", s.name)
        so.put("theme", s.theme)
        so.put("customColor", s.customColor)
        so.put("bgColor", s.bgColor)
        so.put("footerColor", s.footerColor)
        so.put("buttonColor", s.buttonColor)
        so.put("textColor", s.textColor)
        so.put("pointColor", s.pointColor)
        so.put("notifOn", s.notifOn)
        so.put("sound", s.sound)
        so.put("vibrate", s.vibrate)
        so.put("soundKind", s.soundKind)
        so.put("lead", s.lead)
        so.put("minPriority", s.minPriority)
        so.put("snooze", s.snooze)
        so.put("morningOn", s.morningOn)
        so.put("morningTime", s.morningTime)
        so.put("eveningOn", s.eveningOn)
        so.put("eveningTime", s.eveningTime)
        so.put("dndOn", s.dndOn)
        so.put("dndStart", s.dndStart)
        so.put("dndEnd", s.dndEnd)
        root.put("settings", so)

        val ca = JSONArray()
        for (c in cats) ca.put(JSONObject().put("id", c.id).put("name", c.name).put("color", c.color))
        root.put("categories", ca)

        val ta = JSONArray()
        for (t in tasks) {
            val o = JSONObject()
            o.put("id", t.id)
            o.put("title", t.title)
            o.put("priority", t.priority)
            o.put("categoryId", t.categoryId)
            o.put("unit", t.unit)
            o.put("mode", t.mode)
            o.put("weekdays", t.weekdays)
            o.put("dayOfMonth", t.dayOfMonth)
            o.put("startDate", t.startDate ?: JSONObject.NULL)
            o.put("endDate", t.endDate ?: JSONObject.NULL)
            o.put("time", t.time ?: JSONObject.NULL)
            o.put("createdAt", t.createdAt)
            o.put("lastDoneAt", t.lastDoneAt)
            ta.put(o)
        }
        root.put("tasks", ta)

        val ma = JSONArray()
        for (m in memos) ma.put(JSONObject().put("id", m.id).put("taskId", m.taskId).put("text", m.text).put("position", m.position))
        root.put("memos", ma)

        val sa = JSONArray()
        for (x in subs) sa.put(JSONObject().put("id", x.id).put("taskId", x.taskId).put("text", x.text).put("done", x.done).put("position", x.position))
        root.put("subtasks", sa)

        val cpa = JSONArray()
        for (x in comps) cpa.put(JSONObject().put("taskId", x.taskId).put("dateKey", x.dateKey).put("doneAt", x.doneAt))
        root.put("completions", cpa)

        return root.toString(2)
    }

    /** 파싱에 실패하면 예외를 던지고 기존 데이터는 건드리지 않습니다. */
    suspend fun import(db: TodoDatabase, text: String): Settings {
        val root = JSONObject(text)
        val cats = root.getJSONArray("categories").objs().map {
            Category(it.getLong("id"), it.getString("name"), it.getLong("color"))
        }
        if (cats.isEmpty()) throw IllegalArgumentException("no categories")
        val tasks = root.getJSONArray("tasks").objs().map {
            Task(
                id = it.getLong("id"),
                title = it.getString("title"),
                priority = it.optInt("priority", 1),
                categoryId = it.optLong("categoryId", cats.first().id),
                unit = it.optString("unit", "DAY"),
                mode = it.optString("mode", "DATE"),
                weekdays = it.optInt("weekdays", 0),
                dayOfMonth = it.optInt("dayOfMonth", 0),
                startDate = it.str("startDate"),
                endDate = it.str("endDate"),
                time = it.str("time"),
                createdAt = it.optLong("createdAt", System.currentTimeMillis()),
                lastDoneAt = it.optLong("lastDoneAt", 0)
            )
        }
        val memos = root.getJSONArray("memos").objs().map {
            Memo(it.getLong("id"), it.getLong("taskId"), it.getString("text"), it.optInt("position", 0))
        }
        val subs = root.getJSONArray("subtasks").objs().map {
            SubTask(it.getLong("id"), it.getLong("taskId"), it.getString("text"), it.optBoolean("done", false), it.optInt("position", 0))
        }
        val comps = root.getJSONArray("completions").objs().map {
            Completion(it.getLong("taskId"), it.getString("dateKey"), it.optLong("doneAt", 0))
        }
        val d = Settings()
        val so = root.optJSONObject("settings")
        val s = if (so == null) d else Settings(
            name = so.optString("name", d.name),
            theme = so.optString("theme", d.theme),
            customColor = so.optLong("customColor", d.customColor),
            bgColor = so.optLong("bgColor", d.bgColor),
            footerColor = so.optLong("footerColor", d.footerColor),
            buttonColor = so.optLong("buttonColor", d.buttonColor),
            textColor = so.optLong("textColor", d.textColor),
            pointColor = so.optLong("pointColor", d.pointColor),
            notifOn = so.optBoolean("notifOn", d.notifOn),
            sound = so.optBoolean("sound", d.sound),
            vibrate = so.optBoolean("vibrate", d.vibrate),
            soundKind = so.optString("soundKind", d.soundKind),
            lead = so.optInt("lead", d.lead),
            minPriority = so.optInt("minPriority", d.minPriority),
            snooze = so.optInt("snooze", d.snooze),
            morningOn = so.optBoolean("morningOn", d.morningOn),
            morningTime = so.optString("morningTime", d.morningTime),
            eveningOn = so.optBoolean("eveningOn", d.eveningOn),
            eveningTime = so.optString("eveningTime", d.eveningTime),
            dndOn = so.optBoolean("dndOn", d.dndOn),
            dndStart = so.optString("dndStart", d.dndStart),
            dndEnd = so.optString("dndEnd", d.dndEnd)
        )

        val dao = db.dao()
        db.withTransaction {
            dao.clearTasks()
            dao.clearCategories()
            dao.insertCategories(cats)
            dao.insertTasks(tasks)
            dao.insertMemos(memos)
            dao.insertSubTasks(subs)
            dao.insertCompletions(comps)
        }
        return s
    }
}
