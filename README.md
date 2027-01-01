# México Gold TV

Aplicación Android nueva e independiente: \`mx.mexicogoldtv.app\` · versión inicial \`1.0.0\`.

## Arquitectura de datos
- Room sobre SQLite como almacenamiento local principal.
- Tabla de catálogo unificada para TV, radio y accesos especiales; películas y series podrán incorporarse con el mismo modelo sin listas globales en memoria.
- Índices por tipo, país, categoría, idioma, región, ciudad y fuente.
- Importación en lotes de 500 registros mediante inserciones Room; las consultas devuelven páginas limitadas.
- Cada importación usa un identificador de generación: los registros nuevos se cargan sin tocar el catálogo activo. La generación se activa en una transacción y solo entonces se elimina la anterior.
- Si una fuente falla o entrega cero registros, se conserva su última generación válida.
- Tablas separadas para estado de fuentes, historial de importaciones, favoritos y cuentas.
- No se cargan catálogos completos en memoria. Los límites de consulta se aplican por página y no representan un límite artificial de catálogo.

## Fuentes y elementos especiales
- IPTV-org México y mundial.
- CuautlaWeb M3U aportada por el usuario.
- Radio-Browser México mediante lectura JSON incremental.
- Radio Cuautla Web: \`https://stream9.mexiserver.com/8332/stream\`, conservada como estación especial de Morelos/Cuautla.
- Maussan Televisión: \`https://maussantelevision.com/tv-en-vivo/\`, conservada como acceso especial externo. No se inventa una URL HLS directa.
- TV Garden, FAMELACK, Nexonic, LegalFree, IPTV Nexus y Free-TV quedan pendientes de validar como fuentes directas.

## Compilación
Abrir en Android Studio con JDK 17 y Android SDK 35. El workflow \`México Gold TV - Build\` compila APK debug y publica un artefacto.

## Estado
Se ha sustituido el almacenamiento JSONL como vía principal por Room/SQLite. Esta es todavía una cimentación técnica, no una versión lista para distribución: faltan interfaz conectada al catálogo real, reproducción, importación de cuentas M3U/Xtream, módulos Cine Web y Deportes Web, temporizador funcional, filtros completos, pruebas de volumen y validación real de señales. La compilación debe verificarse antes de considerar válida esta etapa.
