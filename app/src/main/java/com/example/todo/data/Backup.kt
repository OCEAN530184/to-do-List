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
        root.put("version", 6)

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
        so.put("fontScale", s.fontScale)
        so.put("weekMonday", s.weekMonday)
        so.put("doneToBottom", s.doneToBottom)
        root.put("settings", so)

        val ca = JSONArray()
        for (c in cats) ca.put(JSONObject().put("id", c.id).put("name", c.name).put("color", c.color).put("position", c.position))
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
            o.put("alarm", t.alarm)
            ta.put(o)
        }
        root.put("tasks", ta)

        val ma = JSONArray()
        for (m in memos) ma.put(JSONObject().put("id", m.id).put("taskId", m.taskId).put("text", m.text).put("position", m.position))
        root.put("memos", ma)

        val sa = JSONArray()
        for (x in subs) sa.put(JSONObject().put("id", x.id).put("taskId", x.taskId).put("text", x.text).put("done", x.done).put("position", x.position))
        root.put("subtasks", sa)

        val sda = JSONArray()
        for (x in dao.getSubDone()) sda.put(JSONObject().put("subId", x.subId).put("dateKey", x.dateKey))
        root.put("subDone", sda)

        val cpa = JSONArray()
        for (x in comps) cpa.put(JSONObject().put("taskId", x.taskId).put("dateKey", x.dateKey).put("doneAt", x.doneAt))
        root.put("completions", cpa)

        val fa = JSONArray()
        for (f in dao.getNoteFolders()) fa.put(JSONObject().put("id", f.id).put("name", f.name).put("color", f.color).put("parentId", f.parentId).put("position", f.position))
        root.put("noteFolders", fa)

        val na = JSONArray()
        for (n in dao.getNotes()) na.put(
            JSONObject().put("id", n.id).put("folderId", n.folderId).put("title", n.title).put("body", n.body)
                .put("createdAt", n.createdAt).put("updatedAt", n.updatedAt)
        )
        root.put("notes", na)

        return root.toString(2)
    }

    /** 파싱에 실패하면 예외를 던지고 기존 데이터는 건드리지 않습니다. */
    suspend fun import(db: TodoDatabase, text: String): Settings {
        val root = JSONObject(text)
        val cats = root.getJSONArray("categories").objs().map {
            Category(it.getLong("id"), it.getString("name"), it.optLong("color", 0), it.optInt("position", 0))
        }
        // 버전 3부터 2번과 3번 칸의 자리가 바뀌어서, 이전 백업은 뜻에 맞게 옮겨 읽습니다.
        val swap = root.optInt("version", 1) < 3
        // 버전 6부터 우선순위 네 칸 대신 중요도(0~2)를 씁니다.
        val oldPrio = root.optInt("version", 1) < 6
        val tasks = root.getJSONArray("tasks").objs().map {
            Task(
                id = it.getLong("id"),
                title = it.getString("title"),
                priority = it.optInt("priority", 0).let { p -> if (swap && (p == 2 || p == 3)) 5 - p else p }
                    .let { p -> if (oldPrio) TodoDatabase.importanceOf(p) else p.coerceIn(0, 2) },
                categoryId = it.optLong("categoryId", 0).takeIf { c -> cats.any { x -> x.id == c } } ?: 0L,
                unit = it.optString("unit", "DAY"),
                mode = it.optString("mode", "DATE"),
                weekdays = it.optInt("weekdays", 0),
                dayOfMonth = it.optInt("dayOfMonth", 0),
                startDate = it.str("startDate"),
                endDate = it.str("endDate"),
                time = it.str("time"),
                createdAt = it.optLong("createdAt", System.currentTimeMillis()),
                lastDoneAt = it.optLong("lastDoneAt", 0),
                alarm = it.optInt("alarm", -1)
            )
        }
        val memos = root.getJSONArray("memos").objs().map {
            Memo(it.getLong("id"), it.getLong("taskId"), it.getString("text"), it.optInt("position", 0))
        }
        val subs = root.getJSONArray("subtasks").objs().map {
            SubTask(it.getLong("id"), it.getLong("taskId"), it.getString("text"), it.optBoolean("done", false), it.optInt("position", 0))
        }
        val subIds = subs.map { it.id }.toSet()
        val subDone = root.optJSONArray("subDone")?.objs()?.map { SubDone(it.getLong("subId"), it.getString("dateKey")) }
            ?.filter { it.subId in subIds }.orEmpty()
        val comps = root.getJSONArray("completions").objs().map {
            Completion(it.getLong("taskId"), it.getString("dateKey"), it.optLong("doneAt", 0))
        }
        // 메모장이 생기기 전의 백업 파일에는 이 항목이 없습니다. 그때는 지금 메모를 그대로 둡니다.
        val folders = root.optJSONArray("noteFolders")?.objs()?.map {
            NoteFolder(it.getLong("id"), it.getString("name"), it.optLong("color", 0), it.optLong("parentId", 0), it.optInt("position", 0))
        }?.let { l ->
            // 들어 있던 폴더가 파일에 없으면 맨 바깥으로
            l.map { f -> if (l.any { it.id == f.parentId && it.id != f.id }) f else f.copy(parentId = 0) }
        }
        val folderIds = folders.orEmpty().map { it.id }.toSet()
        val notes = root.optJSONArray("notes")?.objs()?.map {
            val created = it.optLong("createdAt", System.currentTimeMillis())
            Note(
                id = it.getLong("id"),
                folderId = it.optLong("folderId", 0).takeIf { f -> f in folderIds } ?: 0L,
                title = it.optString("title", ""),
                body = it.optString("body", ""),
                createdAt = created,
                updatedAt = it.optLong("updatedAt", created)
            )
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
            dndEnd = so.optString("dndEnd", d.dndEnd),
            fontScale = so.optInt("fontScale", d.fontScale),
            weekMonday = so.optBoolean("weekMonday", d.weekMonday),
            doneToBottom = so.optBoolean("doneToBottom", d.doneToBottom)
        )

        // 텃밭 색이 기본이던 때(2~3)의 백업은 지금 기본인 토마토 가든으로 불러옵니다.
        val result = if (root.optInt("version", 1) < 4 && s.theme == "GARDEN") s.copy(theme = "TOMATO") else s

        val dao = db.dao()
        db.withTransaction {
            dao.clearTasks()
            dao.clearCategories()
            dao.insertCategories(cats)
            dao.insertTasks(tasks)
            dao.insertMemos(memos)
            dao.insertSubTasks(subs)
            dao.insertSubDones(subDone)
            dao.insertCompletions(comps)
            if (folders != null && notes != null) {
                dao.clearNotes()
                dao.clearNoteFolders()
                dao.insertNoteFolders(folders)
                dao.insertNotes(notes)
            }
        }
        return result
    }
}
