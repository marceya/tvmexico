package mx.mexicogoldtv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import mx.mexicogoldtv.app.data.CatalogFileStore
import mx.mexicogoldtv.app.sync.CatalogSyncWorker
import java.util.concurrent.TimeUnit

private val Night = Color(0xFF080D18)
private val Panel = Color(0xFF121B2B)
private val Gold = Color(0xFFD8B45A)
private val Muted = Color(0xFF9AA8BB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = OneTimeWorkRequestBuilder<CatalogSyncWorker>().build()
        WorkManager.getInstance(this).enqueueUniqueWork("gold-initial-catalog", ExistingWorkPolicy.KEEP, request)
        val periodic = PeriodicWorkRequestBuilder<CatalogSyncWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("gold-smart-refresh", ExistingPeriodicWorkPolicy.KEEP, periodic)
        setContent { GoldApp() }
    }
}

@Composable private fun GoldApp() {
    var section by remember { mutableStateOf("Inicio") }
    var ready by remember { mutableStateOf(CatalogFileStore(LocalContext.current).isReady()) }
    val context = LocalContext.current
    val sections = listOf("Inicio", "TV", "Películas", "Series", "Radio", "Cine Web", "Deportes Web", "Cuentas", "Temporizador", "Ajustes")
    LaunchedEffect(Unit) {
        while (!ready) {
            delay(1200)
            ready = CatalogFileStore(context).isReady()
        }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Night, surface = Panel)) {
        Row(Modifier.fillMaxSize().background(Night)) {
            Column(Modifier.width(204.dp).fillMaxHeight().background(Panel).padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("MÉXICO", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Text("GOLD TV", color = Gold, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(14.dp))
                sections.forEach { item ->
                    Row(Modifier.fillMaxWidth().background(if (section == item) Gold.copy(alpha=.14f) else Color.Transparent, RoundedCornerShape(12.dp)).clickable { if (ready) section = item }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(item, color = if (section == item) Gold else if (ready) Color.White else Muted, fontWeight = if (section == item) FontWeight.Bold else FontWeight.Medium)
                    }
                }
                Spacer(Modifier.weight(1f)); Text("ENTRETENIMIENTO SIN FRONTERAS", color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            Column(Modifier.weight(1f).fillMaxHeight().padding(22.dp)) {
                Text(section.uppercase(), color = Gold, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                if (!ready) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = Gold)
                            Text("Preparando el catálogo gratuito", color = Color.White, style = MaterialTheme.typography.titleLarge)
                            Text("Validando fuentes y construyendo los catálogos locales. Las secciones se habilitarán al terminar la importación inicial de México y radio.", color = Muted)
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
