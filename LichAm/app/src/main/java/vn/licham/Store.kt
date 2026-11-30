package vn.licham

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Holiday(val day: Int, val month: Int, val name: String)

object Holidays {
    val list = listOf(
        Holiday(1, 1, "Tết Nguyên Đán"),
        Holiday(15, 1, "Rằm tháng Giêng"),
        Holiday(3, 3, "Tết Hàn Thực"),
        Holiday(10, 3, "Giỗ Tổ Hùng Vương"),
        Holiday(15, 4, "Phật Đản"),
        Holiday(5, 5, "Tết Đoan Ngọ"),
        Holiday(15, 7, "Vu Lan"),
        Holiday(15, 8, "Tết Trung Thu"),
        Holiday(23, 12, "Ông Táo chầu trời"),
    )
}

data class UserEvent(val id: Long, val title: String, val day: Int, val month: Int, val daysBefore: Int, val hour: Int)

/** month = 0 nghĩa là lặp mỗi tháng. */
data class Reminder(val key: String, val title: String, val day: Int, val month: Int, val before: Int, val hour: Int)

object Store {
    private fun p(c: Context) = c.getSharedPreferences("licham", Context.MODE_PRIVATE)

    fun events(c: Context): List<UserEvent> {
        val a = JSONArray(p(c).getString("events", "[]"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            UserEvent(o.getLong("id"), o.getString("title"), o.getInt("day"), o.getInt("month"), o.getInt("before"), o.getInt("hour"))
        }
    }

    fun saveEvents(c: Context, l: List<UserEvent>) {
        val a = JSONArray()
        l.forEach {
            a.put(JSONObject().put("id", it.id).put("title", it.title).put("day", it.day)
                .put("month", it.month).put("before", it.daysBefore).put("hour", it.hour))
        }
        p(c).edit().putString("events", a.toString()).apply()
    }

    fun flag(c: Context, k: String) = p(c).getBoolean(k, true)
    fun setFlag(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean(k, v).apply()

    fun keys(c: Context): Set<String> = HashSet(p(c).getStringSet("keys", emptySet()) ?: emptySet())
    fun setKeys(c: Context, s: Set<String>) = p(c).edit().putStringSet("keys", HashSet(s)).apply()
}
