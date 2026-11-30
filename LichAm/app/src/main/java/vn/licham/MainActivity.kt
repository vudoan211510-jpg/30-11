package vn.licham

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

private val Red = Color(0xFFB71C1C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Scheduler.rescheduleAll(this)
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Red)) { App() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val ctx = LocalContext.current
    val todayJd = remember { LocalDate.now().let { LunarCalendar.jdFromDate(it.dayOfMonth, it.monthValue, it.year) } }
    val todayL = remember { LunarCalendar.fromJd(todayJd) }
    var start by remember { mutableIntStateOf(todayJd - todayL.day + 1) }
    var selected by remember { mutableIntStateOf(todayJd) }
    var events by remember { mutableStateOf(Store.events(ctx)) }
    var showAdd by remember { mutableStateOf(false) }
    var motRam by remember { mutableStateOf(Store.flag(ctx, "motram")) }
    var holidays by remember { mutableStateOf(Store.flag(ctx, "holidays")) }

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) perm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val k = LunarCalendar.monthIndex(start)
    val next = LunarCalendar.newMoonDay(k + 1)
    val len = next - start
    val info = remember(start) { LunarCalendar.fromJd(start) }
    val offset = (start + 1) % 7
    val leapTxt = if (info.leap) " nhuận" else ""

    fun marked(d: Int) = !info.leap && (
        Holidays.list.any { it.day == d && it.month == info.month } ||
            events.any { it.day == d && it.month == info.month })

    fun persist() {
        Store.saveEvents(ctx, events)
        Scheduler.rescheduleAll(ctx)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lịch Âm") },
                actions = {
                    TextButton(onClick = { start = todayJd - todayL.day + 1; selected = todayJd }) { Text("Hôm nay") }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showAdd = true }) { Text("+ Sự kiện") }
        }
    ) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 12.dp).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { start = LunarCalendar.newMoonDay(k - 1); selected = start }) { Text("‹", fontSize = 24.sp) }
                Text("Tháng ${info.month}$leapTxt · ${LunarCalendar.canChiYear(info.year)}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                TextButton(onClick = { start = next; selected = start }) { Text("›", fontSize = 24.sp) }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = Color.Gray)
                }
            }
            val cells: List<Int?> = List(offset) { null } + (1..len).toList()
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0 until 7) {
                        val d = week.getOrNull(i)
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                            if (d != null) {
                                val jd = start + d - 1
                                val c = when {
                                    jd == todayJd -> Color.White
                                    d == 1 || d == 15 -> Red
                                    else -> Color.Unspecified
                                }
                                Column(
                                    Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                jd == todayJd -> Red
                                                jd == selected -> Red.copy(alpha = 0.15f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable { selected = jd },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text("$d", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = c)
                                    Text(
                                        if (d == 1) "Th.${info.month}" else if (marked(d)) "●" else " ",
                                        fontSize = 9.sp, color = c
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val sd = selected - start + 1
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Ngày $sd tháng ${info.month}$leapTxt năm ${LunarCalendar.canChiYear(info.year)}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Ngày ${LunarCalendar.canChiDay(selected)} · Tháng ${LunarCalendar.canChiMonth(info.month, info.year)}")
                    if (!info.leap) {
                        Holidays.list.filter { it.day == sd && it.month == info.month }.forEach { Text("🎑 ${it.name}", color = Red) }
                        events.filter { it.day == sd && it.month == info.month }.forEach { Text("🔔 ${it.title}") }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = motRam, onCheckedChange = { motRam = it; Store.setFlag(ctx, "motram", it); Scheduler.rescheduleAll(ctx) })
                Spacer(Modifier.width(8.dp)); Text("Nhắc mùng 1 và rằm hằng tháng")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = holidays, onCheckedChange = { holidays = it; Store.setFlag(ctx, "holidays", it); Scheduler.rescheduleAll(ctx) })
                Spacer(Modifier.width(8.dp)); Text("Nhắc các ngày lễ âm lịch")
            }

            Text("Sự kiện của bạn", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            if (events.isEmpty()) Text("Chưa có sự kiện nào (vd: giỗ, kỵ nhật).", color = Color.Gray)
            events.forEach { e ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.title)
                        Text(
                            "${e.day}/${e.month} âm · nhắc ${if (e.daysBefore == 0) "đúng ngày" else "trước ${e.daysBefore} ngày"} lúc ${e.hour}:00",
                            fontSize = 12.sp, color = Color.Gray
                        )
                    }
                    TextButton(onClick = { events = events - e; persist() }) { Text("Xóa") }
                }
            }
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showAdd) AddDialog(onDismiss = { showAdd = false }) { e ->
        events = events + e
        persist()
        showAdd = false
    }
}

@Composable
fun AddDialog(onDismiss: () -> Unit, onSave: (UserEvent) -> Unit) {
    var title by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("") }
    var month by remember { mutableStateOf("") }
    var before by remember { mutableStateOf("1") }
    var hour by remember { mutableStateOf("7") }
    val d = day.toIntOrNull()
    val m = month.toIntOrNull()
    val b = before.toIntOrNull()
    val h = hour.toIntOrNull()
    val ok = title.isNotBlank() && d != null && d in 1..30 && m != null && m in 1..12 &&
        b != null && b in 0..30 && h != null && h in 0..23
    val num = KeyboardOptions(keyboardType = KeyboardType.Number)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm sự kiện (ngày âm)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Tên (vd: Giỗ ông nội)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(day, { day = it }, Modifier.weight(1f), label = { Text("Ngày") }, singleLine = true, keyboardOptions = num)
                    OutlinedTextField(month, { month = it }, Modifier.weight(1f), label = { Text("Tháng") }, singleLine = true, keyboardOptions = num)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(before, { before = it }, Modifier.weight(1f), label = { Text("Nhắc trước (ngày)") }, singleLine = true, keyboardOptions = num)
                    OutlinedTextField(hour, { hour = it }, Modifier.weight(1f), label = { Text("Giờ nhắc") }, singleLine = true, keyboardOptions = num)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = {
                onSave(UserEvent(System.currentTimeMillis(), title.trim(), d!!, m!!, b!!, h!!))
            }) { Text("Lưu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}
