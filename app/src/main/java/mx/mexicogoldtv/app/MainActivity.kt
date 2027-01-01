package mx.mexicogoldtv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mx.mexicogoldtv.app.data.CatalogRepository
import mx.mexicogoldtv.app.data.AccountRepository
import mx.mexicogoldtv.app.sync.CatalogSyncWorker
import java.util.concurrent.TimeUnit

private val Night = Color(0xFF080D18)
private val Panel = Color(0xFF121B2B)
private val Gold = Color(0xFFD8B45A)
private val Muted = Color(0xFF9AA8BB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            // Register the bundled Súper Latino account before the first catalog sync.
            runCatching { AccountRepository(applicationContext).ensureBundledSuperLatino() }
            val request = OneTimeWorkRequestBuilder<CatalogSyncWorker>().build()
            WorkManager.getInstance(applicationContext).enqueueUniqueWork("gold-initial-catalog", ExistingWorkPolicy.KEEP, request)
            val periodic = PeriodicWorkRequestBuilder<CatalogSyncWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork("gold-smart-refresh", ExistingPeriodicWorkPolicy.KEEP, periodic)
        }
        setContent { GoldApp() }
    }
}

@Composable private fun GoldApp() {
    val context = LocalContext.current
    val repository = remember(context) { CatalogRepository(context) }
    var section by remember { mutableStateOf("Inicio") }
    var ready by remember { mutableStateOf(false) }
    val sections = listOf("Inicio", "TV", "Películas", "Series", "Radio", "Cine Web", "Deportes Web", "Cuentas", "Temporizador", "Ajustes")
    LaunchedEffect(repository) {
        while (!ready) {
            ready = repository.isReady()
            if (!ready) delay(1200)
        }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Night, surface = Panel)) {
        Row(Modifier.fillMaxSize().background(Night)) {
            Column(Modifier.width(204.dp).fillMaxHeight().background(Panel).padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("MÉXICO", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Text("GOLD TV", color = Gold, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(14.dp))
                sections.forEach { item ->
                    Row(Modifier.fillMaxWidth().background(if (section == item) Gold.copy(alpha=.14f) else Color.Transparent, RoundedCornerShape(12.dp)).clickable { if (ready || item == "Cuentas") section = item }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(item, color = if (section == item) Gold else if (ready || item == "Cuentas") Color.White else Muted, fontWeight = if (section == item) FontWeight.Bold else FontWeight.Medium)
                    }
                }
                Spacer(Modifier.weight(1f)); Text("ENTRETENIMIENTO SIN FRONTERAS", color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            Column(Modifier.weight(1f).fillMaxHeight().padding(22.dp)) {
                Text(section.uppercase(), color = Gold, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                if (section == "Cuentas") AccountsContent() else if (!ready) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = Gold)
                            Text("Preparando el catálogo gratuito", color = Color.White, style = MaterialTheme.typography.titleLarge)
                            Text("Importando por lotes a SQLite y validando las fuentes iniciales de México y radio.", color = Muted)
                        }
                    }
                } else GoldContent(section)
            }
        }
    }
}

@Composable private fun GoldContent(section: String) {
    val cards = when(section) {
        "Inicio" -> listOf("Continuar viendo", "México primero", "Canales del mundo", "Cine y series", "Radio internacional")
        "TV" -> listOf("México", "Latinoamérica", "España", "Estados Unidos", "Europa", "Asia", "África", "Otros países")
        "Películas" -> listOf("Acción", "Comedia", "Drama", "Documentales", "Infantil")
        "Series" -> listOf("Series", "Temporadas", "Episodios")
        "Radio" -> listOf("Regional Mexicano", "Cumbia", "Banda", "Salsa", "Rock", "Pop", "Noticias", "Por estado y ciudad")
        "Cine Web" -> listOf("Cine Web", "Sección preparada para integrar fuentes autorizadas")
        "Deportes Web" -> listOf("Deportes Web", "Sección preparada para integrar fuentes autorizadas")
        "Cuentas" -> listOf("Agregar cuenta M3U", "Agregar cuenta Xtream", "Administrar cuentas")
        "Temporizador" -> listOf("Temporizador de apagado", "Detener reproducción")
        else -> listOf("Actualización automática inteligente", "Fuentes del catálogo", "Estado de importación", "Preferencias de reproducción")
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().height(180.dp).background(Brush.linearGradient(listOf(Color(0xFF18283D), Color(0xFF49391D), Night)), RoundedCornerShape(22.dp)).padding(22.dp), contentAlignment = Alignment.BottomStart) {
            Column { Text("ENTRETENIMIENTO SIN FRONTERAS", color = Gold, style = MaterialTheme.typography.labelLarge); Text("Tu mundo, en una pantalla.", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        }
        Text(if(section == "Radio") "Explora por música, país y ubicación" else "Explora el catálogo", color = Color.White, style = MaterialTheme.typography.titleLarge)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(cards) { title ->
                Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).clickable { }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PlayCircle, contentDescription = null, tint = Gold)
                    Spacer(Modifier.width(12.dp)); Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f)); Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Muted)
                }
            }
        }
    }
}


@Composable private fun AccountsContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accountsRepository = remember(context) { AccountRepository(context) }
    var playlistUrl by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var accountNames by remember { mutableStateOf(listOf<String>()) }

    LaunchedEffect(accountsRepository) {
        accountNames = accountsRepository.accounts().map { it.name }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Tus cuentas, separadas del catálogo gratuito", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Agregar Súper Latino", color = Gold, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Pega la dirección M3U Plus que te proporcionó tu servicio. La contraseña se cifra en este dispositivo y no se guarda en el repositorio.", color = Muted)
                OutlinedTextField(
                    value = playlistUrl,
                    onValueChange = { playlistUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Dirección M3U Plus") },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Gold, unfocusedBorderColor = Muted,
                        focusedLabelColor = Gold, unfocusedLabelColor = Muted
                    )
                )
                Button(
                    onClick = {
                        scope.launch {
                            saving = true
                            status = ""
                            try {
                                accountsRepository.addSuperLatino(playlistUrl)
                                accountNames = accountsRepository.accounts().map { it.name }
                                status = "Cuenta guardada. Iniciando importación de TV, películas y series disponibles en la lista."
                                val request = OneTimeWorkRequestBuilder<CatalogSyncWorker>().build()
                                WorkManager.getInstance(context).enqueue(request)
                            } catch (e: Exception) {
                                status = e.message ?: "No se pudo guardar la cuenta."
                            } finally { saving = false }
                        }
                    },
                    enabled = playlistUrl.isNotBlank() && !saving,
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)
                ) {
                    if (saving) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Guardar cuenta e importar")
                }
                if (status.isNotBlank()) Text(status, color = if (status.startsWith("Cuenta guardada")) Gold else Color(0xFFFF8A80))
            }
        }
        Text("Cuentas registradas", color = Color.White, style = MaterialTheme.typography.titleMedium)
        if (accountNames.isEmpty()) {
            Text("Todavía no hay cuentas agregadas.", color = Muted)
        } else {
            accountNames.forEach { name ->
                Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Gold)
                    Spacer(Modifier.width(12.dp))
                    Text(name, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("IPTV", color = Gold, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
