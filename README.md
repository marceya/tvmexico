# México Gold TV

Aplicación Android nueva e independiente: `mx.mexicogoldtv.app` · versión inicial `1.0.0`.

## Principios
- Código de aplicación creado desde cero; no reutiliza clases, pantallas ni base de datos de México TV.
- Catálogo local basado en snapshots JSONL por fuente, con escritura temporal y sustitución segura; no usa SQLite.
- Importación separada por fuente; un error no invalida los snapshots válidos de otras fuentes.
- Actualización automática inteligente programada cada 12 horas; conserva la última copia válida cuando falla una consulta.
- Secciones: TV, películas, series, radio, Cine Web, Deportes Web, cuentas, temporizador y ajustes.

## Fuentes y elementos especiales
- IPTV-org México y mundial.
- CuautlaWeb M3U aportada por el usuario.
- Radio-Browser México (importación JSON y normalización de géneros).
- Radio Cuautla Web: `https://stream9.mexiserver.com/8332/stream`, conservada como estación especial de Morelos/Cuautla.
- Maussan Televisión: `https://maussantelevision.com/tv-en-vivo/`, conservada como acceso especial externo. El historial disponible contiene la página oficial, no una URL HLS directa.
- TV Garden, FAMELACK, Nexonic, LegalFree, IPTV Nexus y Free-TV quedan identificados para validar acceso, formato y licencia antes de tratarlos como proveedores directos.

## Compilación
Abrir en Android Studio con JDK 17 y Android SDK 35. El workflow `México Gold TV - Build` compila APK debug y publica un artefacto.

## Estado
Esta es la primera cimentación, no una versión lista para distribución. Ya existe el proyecto independiente, la interfaz inicial, el almacenamiento por archivos, el importador M3U, la importación inicial de Radio-Browser y los registros especiales de Maussan TV y Radio Cuautla Web. Faltan la consulta paginada y visualización de registros reales en UI, reproducción, importación de Xtream y M3U privadas, Cine Web, Deportes Web, ajustes funcionales, temporizador, pruebas de estrés y validación de señales. No debe considerarse estable hasta completar esas etapas y probar la compilación.
