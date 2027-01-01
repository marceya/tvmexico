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


## Cuentas IPTV independientes
- Súper Latino se registra como cuenta privada separada de las fuentes gratuitas.
- El formulario acepta la URL Xtream `get.php`; extrae servidor y usuario, y cifra la contraseña con AES-GCM usando una clave protegida por Android Keystore.
- Las credenciales no están escritas en el código ni se suben a GitHub. Se capturan una sola vez en la pantalla Cuentas y se conservan localmente; Android backup está desactivado.
- El sincronizador consulta la API Xtream y crea particiones independientes para TV, películas (VOD) y series. La importación es por lotes y conserva cada última generación válida por tipo.
- Si la API Xtream no está disponible, intenta importar la lista M3U Plus como respaldo.
- El acceso HTTP sin TLS se permite únicamente para el dominio del proveedor indicado por el usuario. El tráfico HTTP no cifra las credenciales durante el transporte; se recomienda HTTPS si el proveedor lo ofrece.
- El catálogo gratuito usa el filtro de fuente `free`; la cuenta se consulta por su identificador, evitando mezclar sus registros con el catálogo gratuito.

El alta y la importación de la cuenta ya están implementadas en el código. La reproducción de los elementos Xtream y la conexión de todas las pantallas de catálogo al repositorio siguen pendientes de integración y pruebas.
