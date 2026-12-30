# TurboDNS v3.0.0

Aplicación Android nativa (Kotlin + Jetpack Compose + Material 3) pensada para dispositivos **Google Pixel** y Android 8+ (`minSdk 26`, `targetSdk 35`) que permite **activar, desactivar, probar, guardar y cambiar al instante** el **DNS Privado nativo del sistema (DNS-over-TLS / DoT)**.

- **Cero VPN**: no crea túneles locales ni ocupa el espacio de VPN de Android.
- **Permiso en 1 toque con Shizuku**: concede `WRITE_SECURE_SETTINGS` desde el propio móvil, sin PC ni root.
- **Catálogo en vivo**: sincroniza la lista oficial de **AdGuard DNS Knowledge Base** y la clasifica automáticamente con explicaciones en español y sello **Privacy Guides**.

## Descarga directa (APK compilada)

La APK release firmada (2.2 MB, optimizada con R8) está incluida en este repositorio:

- [`releases/TurboDNS-v3.0.0.apk`](releases/TurboDNS-v3.0.0.apk)

## Novedades y funcionalidades

### 1. Dos pestañas claras: **Mis DNS** y **Catálogo**
- **Mis DNS**: pantalla limpia con tarjeta *Hero* animada (indica **DNS ACTIVA**, **AUTOMÁTICO** o **DESACTIVADA**), lista de tus DNS guardadas con colores e iconos, acceso rápido al test de velocidad y botón para añadir el Tile a los Ajustes Rápidos.
- **Catálogo**: semilla integrada de 30 DNS DoT globales y europeas + botón **Actualizar lista** para descargar los servidores actualizados desde [AdGuard DNS Knowledge Base](https://adguard-dns.io/kb/es/general/dns-providers/) (o desde cualquier URL Markdown/JSON personalizada).
  - Buscador en tiempo real y filtros por categoría: **Sin anuncios**, **Antimalware**, **Control parental**, **Privacidad**, **Sin filtros**, **Europa / UE** y **Privacy Guides**.
  - **Interruptor de servidores comunitarios**: oculta por defecto los resolvers personales pequeños (HaGeZi, FFMUC, Hostux, etc.) y permite mostrarlos cuando quieras.
  - **Clasificación automática en español**: analiza cada entrada evitando falsos positivos por negaciones (`Non-filtering` / `Unfiltered`) y muestra un resumen claro en español de para qué sirve.

### 2. Ficha explicativa **"¿Para qué sirve?"**
Al tocar cualquier DNS del catálogo (o el icono de información `i` en una guardada) se abre una hoja inferior con:
- Etiquetas de filtrado, nivel (*Global* / *Regional* / *Comunitario*) e insignia de **Privacy Guides** cuando corresponde.
- Hostname DoT en monoespaciado con **copia en 1 toque**.
- Explicación en español + descripción original de la fuente.
- Botón para **probar su velocidad real (puerto 853)**, **Guardar en Mis DNS**, **Activar** al instante o **Abrir web de referencia**.

### 3. Test real de velocidad y estado (DoT puerto 853)
Mide la latencia real de respuesta DNS sobre TLS (`SSLSocket` con SNI y verificación de certificado en el puerto `853`, trama RFC 7858) desde tu conexión Wi-Fi o datos móviles, mostrando los **`ms` reales** (o si tu red bloquea el puerto 853) y permitiendo ordenar por **"Más rápidas"**.

### 4. Ajustes Rápidos (toque + pulsación larga)
- **Toque normal** en el botón de **Ajustes Rápidos**: enciende o apaga la DNS seleccionada (muestra `DNS activa`, `Automático` o `Desactivada`).
- **Pulsación larga** sobre el botón: abre un selector rápido translúcido (`QuickTilePickerActivity`) para cambiar entre tus DNS guardadas en 2 segundos o abrir la app completa.

### 5. Elegir qué hacer al desactivar (`Desactivado` vs `Automático`)
Desde el icono de **Ajustes** (arriba a la derecha) puedes elegir si al apagar prefieres:
- **Desactivado (`off`)**: usa la DNS de tu Wi-Fi u operadora.
- **Automático (`opportunistic`)**: vuelve al modo por defecto del Pixel (cifra el DNS si la red lo soporta).

### 6. Copia de seguridad (Exportar / Importar `.json`) y fuente editable
- Exporta e importa todas tus DNS guardadas y preferencias mediante el selector de archivos de Android (SAF), con validación y deduplicación automática por hostname.
- Permite configurar una **URL personalizada** (Markdown de AdGuard o JSON propio) para el catálogo y restaurar la oficial cuando quieras.

## Configuración inicial en tu Pixel (Shizuku)

1. Instala [`releases/TurboDNS-v3.0.0.apk`](releases/TurboDNS-v3.0.0.apk).
2. Abre **Shizuku** y asegúrate de que el servicio esté activo.
3. Abre **TurboDNS** y pulsa **Autorizar con Shizuku**.
4. Acepta el diálogo de permiso. Shizuku ejecutará una única vez:
   ```sh
   pm grant com.turbodns.app android.permission.WRITE_SECURE_SETTINGS
   ```
5. Listo: el permiso persiste aunque cierres Shizuku o reinicies el Pixel.

## Permisos de la app

Verificados mediante `aapt2 dump permissions`:
- `android.permission.WRITE_SECURE_SETTINGS` — cambiar `private_dns_mode` y `private_dns_specifier`.
- `android.permission.INTERNET` — únicamente para actualizar el catálogo web y ejecutar los tests opcionales de latencia DoT (puerto 853).
- `moe.shizuku.manager.permission.API_V23` — solicitar la concesión inicial vía Shizuku.
- `com.turbodns.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` — permiso interno estándar de AndroidX.

*(No solicita permisos de VPN, ubicación, notificaciones ni almacenamiento).*

## Compilar y ejecutar tests

Requisitos: JDK 17+, Android SDK (`compileSdk 35`, `build-tools 35.0.0`), Gradle 8.8+.

```bash
# Limpiar, ejecutar tests unitarios y compilar APK release firmada con R8
gradle clean testDebugUnitTest assembleRelease --no-daemon

# Verificar firma APK v2
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --verbose app/build/outputs/apk/release/app-release.apk

# Comprobar permisos incluidos en la APK
$ANDROID_HOME/build-tools/35.0.0/aapt2 dump permissions app/build/outputs/apk/release/app-release.apk
```

### Resultados de verificación (`v3.0.0`)
- **Tests unitarios:** 12/12 superados (`0` fallos, `0` errores) en:
  - `AdGuardCatalogParserTest` (3 tests)
  - `DnsProfileTest` (4 tests)
  - `ProfileBackupCodecTest` (3 tests)
  - `DotWireCodecTest` (2 tests)
- **Firma APK:** esquema APK Signature Scheme v2 verificado.
- **Documentación para agentes:** consulta [`AGENTS.md`](AGENTS.md).

## Créditos y fuentes

- Catálogo de referencia: [AdGuard DNS Knowledge Base](https://adguard-dns.io/kb/es/general/dns-providers/) ([`AdguardTeam/KnowledgeBaseDNS`](https://github.com/AdguardTeam/KnowledgeBaseDNS)).
- Criterios de recomendación de privacidad: [Privacy Guides — DNS Resolvers](https://www.privacyguides.org/en/dns/).
- Integración privilegiada sin root: [Shizuku](https://github.com/RikkaApps/Shizuku).
