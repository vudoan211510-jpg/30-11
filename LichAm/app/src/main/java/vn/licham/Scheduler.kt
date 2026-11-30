package vn.licham

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.ZoneId

object Scheduler {
    const val CH = "licham"
    private val cache = HashMap<Int, Lunar>()

    fun ensureChannel(c: Context) {
        c.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CH, "Nhắc lịch âm", NotificationManager.IMPORTANCE_HIGH))
    }

    private fun lunarOf(jd: Int) = cache.getOrPut(jd) { LunarCalendar.fromJd(jd) }

    private fun all(c: Context): List<Reminder> {
        val l = mutableListOf<Reminder>()
        if (Store.flag(c, "motram")) {
            l += Reminder("b1", "Mùng 1 âm lịch", 1, 0, 0, 7)
            l += Reminder("b15", "Rằm (15 âm lịch)", 15, 0, 0, 7)
        }
        if (Store.flag(c, "holidays")) {
            Holidays.list.forEachIndexed { i, h -> l += Reminder("h$i", h.name, h.day, h.month, 0, 7) }
        }
        Store.events(c).forEach { l += Reminder("u${it.id}", it.title, it.day, it.month, it.daysBefore, it.hour) }
        return l
    }

    private fun next(r: Reminder, now: Long): Long? {
        val today = LocalDate.now()
        for (i in 0..400) {
            val d = today.plusDays(i.toLong())
            val jd = LunarCalendar.jdFromDate(d.dayOfMonth, d.monthValue, d.year)
            val l = lunarOf(jd)
            val hit = !l.leap && (r.month == 0 || r.month == l.month) &&
                (l.day == r.day || (r.day == 30 && l.day == 29 && lunarOf(jd + 1).day == 1))
            if (!hit) continue
            val t = d.minusDays(r.before.toLong()).atTime(r.hour, 0)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (t > now + 60_000) return t
        }
        return null
    }

    private fun pi(c: Context, key: String, title: String, body: String): PendingIntent =
        PendingIntent.getBroadcast(
            c, key.hashCode(),
            Intent(c, AlarmReceiver::class.java)
                .putExtra("title", title).putExtra("body", body).putExtra("id", key.hashCode()),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    @Synchronized
    fun rescheduleAll(c: Context) {
        ensureChannel(c)
        cache.clear()
        val am = c.getSystemService(AlarmManager::class.java)
        Store.keys(c).forEach { am.cancel(pi(c, it, "", "")) }
        val now = System.currentTimeMillis()
        val keys = mutableSetOf<String>()
        for (r in all(c)) {
            val t = next(r, now) ?: continue
            val body = (if (r.before == 0) "Hôm nay" else "Còn ${r.before} ngày nữa") +
                (if (r.month > 0) " · ${r.day}/${r.month} âm lịch" else "")
            val p = pi(c, r.key, r.title, body)
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p)
            } catch (e: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p)
            }
            keys += r.key
        }
        Store.setKeys(c, keys)
    }
}
