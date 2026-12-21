package com.rcx.driverassistant

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

private val Red = Color(0xFFE53935)
private val Black = Color(0xFF101114)
private val SurfaceDark = Color(0xFF1B1D22)
private val Muted = Color(0xFF9DA3AE)
private val White = Color(0xFFF5F5F5)

data class RideOrder(
    val id: Long,
    val fare: Int,
    val distanceKm: Double,
    val pickupKm: Double,
    val pickup: String,
    val destination: String,
    val note: String,
    val createdAt: Long
) {
    val perKm: Double get() = if (distanceKm > 0) fare / distanceKm else 0.0
}

private object LocalStore {
    private const val PREF = "rcx_local_data"
    private const val ORDERS = "orders"
    private const val MIN_PER_KM = "min_per_km"
    private const val MAX_PICKUP = "max_pickup"

    fun orders(context: Context): List<RideOrder> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(ORDERS, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                RideOrder(
                    o.optLong("id"), o.optInt("fare"), o.optDouble("distanceKm"),
                    o.optDouble("pickupKm"), o.optString("pickup"), o.optString("destination"),
                    o.optString("note"), o.optLong("createdAt")
                )
            }.sortedByDescending { it.createdAt }
        } catch (_: Exception) { emptyList() }
    }

    fun saveOrder(context: Context, order: RideOrder) {
        val all = orders(context).toMutableList()
        all.add(0, order)
        val arr = JSONArray()
        all.take(500).forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id); put("fare", item.fare); put("distanceKm", item.distanceKm)
                put("pickupKm", item.pickupKm); put("pickup", item.pickup)
                put("destination", item.destination); put("note", item.note); put("createdAt", item.createdAt)
            })
        }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(ORDERS, arr.toString()).apply()
    }

    fun clearOrders(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove(ORDERS).apply()
    }

    fun minPerKm(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt(MIN_PER_KM, 3000)
    fun maxPickup(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt(MAX_PICKUP, 5)
    fun saveFilters(context: Context, min: Int, pickup: Int) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt(MIN_PER_KM, min).putInt(MAX_PICKUP, pickup).apply()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RCXTheme { RCXApp() } }
    }
}

@Composable
private fun RCXTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Red, background = Black, surface = SurfaceDark, onSurface = White), content = content)
}

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Beranda", Icons.Default.Home), ASSISTANT("Assistant", Icons.Default.Tune),
    ORDER("Input Order", Icons.Default.AddCircle), HISTORY("Riwayat", Icons.Default.History),
    SETTINGS("Pengaturan", Icons.Default.Settings)
}

@Composable
private fun RCXApp() {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(Tab.HOME) }
    var active by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var minPerKm by remember { mutableIntStateOf(LocalStore.minPerKm(context)) }
    var maxPickup by remember { mutableIntStateOf(LocalStore.maxPickup(context)) }
    val orders = remember(refresh) { LocalStore.orders(context) }

    fun toggle(enable: Boolean) {
        if (enable) {
            val allowed = android.os.Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context)
            if (allowed) {
                context.startService(Intent(context, FloatingAssistantService::class.java))
                active = true
            } else {
                Toast.makeText(context, "Aktifkan izin tampil di atas aplikasi lain, lalu tekan aktifkan lagi.", Toast.LENGTH_LONG).show()
                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
            }
        } else {
            context.stopService(Intent(context, FloatingAssistantService::class.java))
            active = false
        }
    }

    Scaffold(
        containerColor = Black,
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark) {
                Tab.values().forEach { item ->
                    NavigationBarItem(
                        selected = tab == item, onClick = { tab = item },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label, fontSize = 9.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Red, selectedTextColor = White,
                            indicatorColor = Red.copy(alpha = .16f), unselectedIconColor = Muted, unselectedTextColor = Muted)
                    )
                }
            }
        }
    ) { padding ->
        when (tab) {
            Tab.HOME -> HomeScreen(active, { toggle(it) }, orders.size, padding)
            Tab.ASSISTANT -> AssistantScreen(active, { toggle(it) }, padding)
            Tab.ORDER -> OrderScreen(minPerKm, maxPickup, { LocalStore.saveOrder(context, it); refresh++ }, padding)
            Tab.HISTORY -> HistoryScreen(orders, { LocalStore.clearOrders(context); refresh++ }, padding)
            Tab.SETTINGS -> SettingsScreen(minPerKm, maxPickup, { min, max ->
                minPerKm = min; maxPickup = max; LocalStore.saveFilters(context, min, max)
            }, padding)
        }
    }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(Red, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("RCX", color = White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                Text("DRIVER ASSISTANT", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp)
            }
        }
        Text("V 1.0.0", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp), content = content)
}

@Composable
private fun HomeScreen(active: Boolean, toggle: (Boolean) -> Unit, count: Int, padding: PaddingValues) {
    Page(Modifier.padding(padding)) {
        Header()
        Text("DASHBOARD", color = Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Siap di jalan?", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Pusat kendali assistant pengemudi Anda.", color = Muted, fontSize = 13.sp)
        StatusCard(active, toggle)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("Riwayat tersimpan", count.toString(), Icons.Default.History, Modifier.weight(1f))
            MetricCard("Mode", "Lokal", Icons.Default.PhoneAndroid, Modifier.weight(1f))
        }
        InfoCard("Privasi lokal", "Data order dan preferensi disimpan di perangkat ini. Aplikasi tidak mengakses akun atau menerima order dari inDrive.")
    }
}

@Composable
private fun StatusCard(active: Boolean, toggle: (Boolean) -> Unit) {
    Surface(color = SurfaceDark, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("STATUS ASSISTANT", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(if (active) Color(0xFF45C486) else Muted, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(if (active) "AKTIF" else "NONAKTIF", color = if (active) Color(0xFF45C486) else Muted, fontSize = 11.sp)
                }
            }
            Text(if (active) "Floating control berjalan" else "Assistant nonaktif", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { toggle(!active) }, modifier = Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = if (active) Color(0xFF3A3D44) else Red)) {
                Icon(if (active) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(7.dp)); Text(if (active) "MATIKAN" else "AKTIFKAN", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Surface(modifier, color = SurfaceDark, shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = Red)
            Text(value, color = White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(title, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Surface(color = SurfaceDark, shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.padding(15.dp)) {
            Text(title, color = White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(body, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun AssistantScreen(active: Boolean, toggle: (Boolean) -> Unit, padding: PaddingValues) {
    Page(Modifier.padding(padding)) {
        Header()
        Text("ASSISTANT", color = Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Kontrol floating", color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        StatusCard(active, toggle)
        InfoCard("Cara menggunakan", "Aktifkan assistant untuk menampilkan tombol RCX di atas aplikasi lain. Geser tombol untuk memindahkan posisinya. Ketuk tombol untuk membuka panel mini.")
        InfoCard("Batas fungsi", "Floating control hanya menampilkan panel RCX. Tidak membaca layar aplikasi lain, tidak menekan tombol inDrive, dan tidak mengambil atau menerima order otomatis.")
    }
}

@Composable
private fun Field(label: String, value: String, onValue: (String) -> Unit, hint: String, numeric: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = value, onValueChange = onValue, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(hint, color = Muted) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Red, unfocusedBorderColor = Color(0xFF454952),
                focusedTextColor = White, unfocusedTextColor = White, cursorColor = Red
            )
        )
    }
}

@Composable
private fun OrderScreen(minPerKm: Int, maxPickup: Int, onSave: (RideOrder) -> Unit, padding: PaddingValues) {
    var fare by remember { mutableStateOf("") }
    var distance by remember { mutableStateOf("") }
    var pickupKm by remember { mutableStateOf("") }
    var pickup by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val fareValue = fare.toIntOrNull() ?: 0
    val distanceValue = distance.replace(",", ".").toDoubleOrNull() ?: 0.0
    val pickupValue = pickupKm.replace(",", ".").toDoubleOrNull() ?: 0.0
    val rate = if (distanceValue > 0) fareValue / distanceValue else 0.0
    val acceptedByFilter = rate >= minPerKm && pickupValue <= maxPickup

    Page(Modifier.padding(padding)) {
        Header()
        Text("INPUT ORDER", color = Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Catat informasi perjalanan", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text("Isi berdasarkan detail order yang kamu lihat sendiri.", color = Muted, fontSize = 12.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            item { Field("Harga (Rp)", fare, { fare = it.filter(Char::isDigit) }, "Contoh: 25000", true) }
            item { Field("Jarak perjalanan (km)", distance, { distance = it }, "Contoh: 8.5", true) }
            item { Field("Jarak ke penjemputan (km)", pickupKm, { pickupKm = it }, "Contoh: 2", true) }
            item { Field("Lokasi penjemputan", pickup, { pickup = it }, "Contoh: Jalan A") }
            item { Field("Tujuan", destination, { destination = it }, "Contoh: Jalan B") }
            item { Field("Catatan (opsional)", note, { note = it }, "Catatan tambahan") }
            item {
                InfoCard("Hasil perhitungan", "Tarif sekitar ${rupiah(rate.toInt())}/km. Filter: ${if (acceptedByFilter) "MEMENUHI preferensi saat ini" else "DI LUAR preferensi saat ini"}.")
            }
            item {
                Button(
                    onClick = {
                        if (fareValue > 0 && distanceValue > 0 && pickupKm.isNotBlank()) {
                            onSave(RideOrder(System.currentTimeMillis(), fareValue, distanceValue, pickupValue, pickup, destination, note, System.currentTimeMillis()))
                            fare = ""; distance = ""; pickupKm = ""; pickup = ""; destination = ""; note = ""
                            message = "Order tersimpan di perangkat."
                        } else message = "Isi harga, jarak perjalanan, dan jarak penjemputan dengan benar."
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Red)
                ) { Icon(Icons.Default.Save, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("SIMPAN ORDER") }
            }
            if (message.isNotBlank()) item { Text(message, color = White, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun HistoryScreen(orders: List<RideOrder>, onClear: () -> Unit, padding: PaddingValues) {
    var confirm by remember { mutableStateOf(false) }
    Page(Modifier.padding(padding)) {
        Header()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text("RIWAYAT", color = Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Order tersimpan", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { confirm = true }, enabled = orders.isNotEmpty()) { Text("Hapus semua", color = Red) }
        }
        if (orders.isEmpty()) {
            InfoCard("Belum ada riwayat", "Order yang kamu catat akan muncul di sini.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(orders, key = { it.id }) { order ->
                    Surface(color = SurfaceDark, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("${rupiah(order.fare)}  •  ${fmt(order.distanceKm)} km", color = White, fontWeight = FontWeight.Bold)
                            Text("${order.pickup.ifBlank { "Penjemputan tidak diisi" }} → ${order.destination.ifBlank { "Tujuan tidak diisi" }}", color = Muted, fontSize = 12.sp)
                            Text("${rupiah(order.perKm.toInt())}/km  •  Jemput ${fmt(order.pickupKm)} km", color = Red, fontSize = 11.sp)
                            if (order.note.isNotBlank()) Text(order.note, color = Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Hapus semua riwayat?") },
        text = { Text("Tindakan ini tidak dapat dibatalkan.") },
        confirmButton = { TextButton(onClick = { onClear(); confirm = false }) { Text("Hapus", color = Red) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal") } },
        containerColor = SurfaceDark, titleContentColor = White, textContentColor = Muted
    )
}

@Composable
private fun SettingsScreen(minPerKm: Int, maxPickup: Int, onSave: (Int, Int) -> Unit, padding: PaddingValues) {
    var minText by remember(minPerKm) { mutableStateOf(minPerKm.toString()) }
    var pickupText by remember(maxPickup) { mutableStateOf(maxPickup.toString()) }
    var saved by remember { mutableStateOf(false) }
    Page(Modifier.padding(padding)) {
        Header()
        Text("PREFERENSI", color = Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Filter perjalanan", color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Field("Tarif minimum per km (Rp)", minText, { minText = it.filter(Char::isDigit); saved = false }, "3000", true)
        Field("Jarak maksimum ke penjemputan (km)", pickupText, { pickupText = it.filter(Char::isDigit); saved = false }, "5", true)
        Button(
            onClick = {
                val min = minText.toIntOrNull()
                val max = pickupText.toIntOrNull()
                if (min != null && max != null) { onSave(min.coerceAtLeast(0), max.coerceAtLeast(0)); saved = true }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Red)
        ) { Icon(Icons.Default.Save, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("SIMPAN PREFERENSI") }
        if (saved) Text("Preferensi tersimpan.", color = Color(0xFF45C486), fontSize = 12.sp)
        InfoCard("Cara kerja filter", "Filter hanya memberi label pada catatan order yang kamu masukkan. Aplikasi tidak memantau atau memilih order secara otomatis.")
        InfoCard("Penyimpanan", "Semua data tersimpan lokal pada aplikasi ini. Menghapus data aplikasi atau uninstall dapat menghapus riwayat.")
    }
}

private fun rupiah(value: Int): String = NumberFormat.getCurrencyInstance(Locale("in", "ID")).format(value).replace(",00", "")
private fun fmt(value: Double): String = String.format(Locale.US, "%.1f", value)
