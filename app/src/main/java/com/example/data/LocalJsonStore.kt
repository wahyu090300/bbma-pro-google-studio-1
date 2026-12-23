package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.engine.JournalTrade
import com.example.engine.SavedView
import org.json.JSONArray
import org.json.JSONObject

class LocalJsonStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadTrades(): List<JournalTrade> {
        val raw = prefs.getString(KEY_TRADES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        JournalTrade(
                            id = o.getString("id"),
                            timeMs = o.getLong("timeMs"),
                            symbol = o.getString("symbol"),
                            tf = o.getString("tf"),
                            setup = o.getString("setup"),
                            dir = o.getString("dir"),
                            entry = o.getDouble("entry"),
                            sl = o.getDouble("sl"),
                            exitPrice = o.getDouble("exitPrice"),
                            rResult = o.getDouble("rResult"),
                            status = o.getString("status"),
                            emotion = o.getString("emotion"),
                            followed = o.getBoolean("followed"),
                            notes = o.optString("notes", ""),
                            src = o.optString("src", "manual"),
                            displayOrder = o.optInt("displayOrder", i)
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveTrades(trades: List<JournalTrade>) {
        val arr = JSONArray()
        for (t in trades) {
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("timeMs", t.timeMs)
                    put("symbol", t.symbol)
                    put("tf", t.tf)
                    put("setup", t.setup)
                    put("dir", t.dir)
                    put("entry", t.entry)
                    put("sl", t.sl)
                    put("exitPrice", t.exitPrice)
                    put("rResult", t.rResult)
                    put("status", t.status)
                    put("emotion", t.emotion)
                    put("followed", t.followed)
                    put("notes", t.notes)
                    put("src", t.src)
                    put("displayOrder", t.displayOrder)
                }
            )
        }
        prefs.edit().putString(KEY_TRADES, arr.toString()).apply()
    }

    fun loadSavedViews(): List<SavedView> {
        val raw = prefs.getString(KEY_VIEWS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedView(
                            id = o.getInt("id"),
                            name = o.getString("name"),
                            query = o.optString("query", ""),
                            setupFilter = o.optString("setupFilter", ""),
                            dirFilter = o.optString("dirFilter", ""),
                            statusFilter = o.optString("statusFilter", ""),
                            followFilter = o.optString("followFilter", ""),
                            sortKey = o.optString("sortKey", "time"),
                            sortDir = o.optInt("sortDir", -1)
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveViews(views: List<SavedView>) {
        val arr = JSONArray()
        for (v in views) {
            arr.put(
                JSONObject().apply {
                    put("id", v.id)
                    put("name", v.name)
                    put("query", v.query)
                    put("setupFilter", v.setupFilter)
                    put("dirFilter", v.dirFilter)
                    put("statusFilter", v.statusFilter)
                    put("followFilter", v.followFilter)
                    put("sortKey", v.sortKey)
                    put("sortDir", v.sortDir)
                }
            )
        }
        prefs.edit().putString(KEY_VIEWS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "bbma_cockpit_store"
        private const val KEY_TRADES = "journal_trades_json"
        private const val KEY_VIEWS = "saved_views_json"
    }
}
