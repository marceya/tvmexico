# México Gold TV

Aplicación Android nueva e independiente: `mx.mexicogoldtv.app` · versión inicial `1.0.0`.

## Principios
- Código de aplicación creado desde cero; no reutiliza clases, pantallas ni base de datos de México TV.
- Catálogo local basado en snapshots JSONL por fuente, con escritura temporal y sustitución atómica; no usa SQLite.
- Importación separada por fuente; un error no invalida los snapshots válidos de otras fuentes.
- Actualización automática inteligente programada cada 12 horas; conserva la última copia válida cuando falla una consulta.
- Secciones independientes: TV, películas, series, radio, Cine Web, Deportes Web, cuentas, temporizador y ajustes.

## Fuentes incluidas inicialmente
- IPTV-org México y mundial.
- CuautlaWeb M3U aportada por el usuario.
- Radio-Browser México.
- Radio Cuautla Web: `https://stream9.mexiserver.com/8332/stream`.
- Maussan Televisión: `https://maussantelevision.com/tv-en-vivo/` (página oficial externa localizada en el historial; no se presenta como URL HLS directa).
- Directorios TV Garden, FAMELACK, Nexonic, LegalFree, IPTV Nexus y Free-TV quedan identificados para validación de acceso, formato y licencia antes de incorporarlos como proveedores de señales.

## Compilación
Abrir en Android Studio con JDK 17 y Android SDK 35. El workflow `México Gold TV - Build` compila APK debug y publica un artefacto.

## Limitaciones de esta primera base
Esta es la cimentación inicial, no una versión lista para distribución: el importador M3U y la persistencia por fuente están implementados como primera etapa; faltan la consulta paginada del catálogo en UI, integración completa de Radio-Browser, cuentas Xtream/M3U, reproductor, Cine Web, Deportes Web y pruebas de estrés. No se debe considerar terminada ni estable hasta completar esas etapas y validar las señales.
