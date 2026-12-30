# AGENTS.md — Guía técnica para agentes de código

Este documento recoge las invariantes, arquitectura, comandos y convenciones de **TurboDNS**.

## Invariantes estrictas

1. **Cero VPN**: TurboDNS NO usa `VpnService`, permisos de VPN, túneles locales ni servicios en primer plano. Funciona exclusivamente modificando los ajustes nativos de DNS Privado de Android (`Settings.Global`: `private_dns_mode` y `private_dns_specifier`) mediante `android.permission.WRITE_SECURE_SETTINGS` concedido vía **Shizuku**.
2. **Solo hostnames DoT (puerto 853)**: Android Private DNS (`hostname`) solo acepta nombres de dominio válidos (DoT/TLS en puerto 853), nunca IPs numéricas ni puertos personalizados. `DnsValidator.normalizeHostname()` elimina esquemas (`https://`, `http://`, `tls://`), rutas y el sufijo `:853`, pero mantiene cualquier otro puerto para que `isValidDotHostname()` lo rechace.
3. **Permiso `INTERNET` acotado**: solo se utiliza para (a) sincronizar el catálogo web desde `AdGuard DNS Knowledge Base` o la URL personalizada del usuario, y (b) ejecutar comprobaciones opcionales de latencia DoT en el puerto 853.
4. **Idioma de usuario en español**: todos los textos visibles, etiquetas, chips, mensajes Toast, errores de validación, resúmenes del catálogo y `README.md` deben redactarse en español natural.
5. **Espejo Maven de Google**: `settings.gradle.kts` usa `https://maven-central.storage-download.googleapis.com/maven2/` para evitar errores HTTP 429 de Maven Central en entornos cloud/CI. No revertirlo sin comprobar disponibilidad.

## Mapa de paquetes (`app/src/main/java/com/turbodns/app/`)

| Archivo / Paquete | Responsabilidad |
| --- | --- |
| `MainActivity.kt` | Interfaz principal Material 3 con 2 pestañas (`Mis DNS` y `Catálogo`), Hero card animada, lanzadores SAF de backup JSON, listener de permisos Shizuku y gestión de estado Compose. |
| `QuickTilePickerActivity.kt` | Actividad translúcida lanzada con pulsación larga en el Tile de Ajustes Rápidos (`QS_TILE_PREFERENCES`) para cambiar de DNS al instante o encender/apagar. |
| `data/DnsProfile.kt` | Modelo `DnsProfile`, colores `DnsAccent`, presets iniciales y `DnsValidator`. |
| `data/DnsProfileRepository.kt` | Persistencia de perfiles guardados y perfil activo en `SharedPreferences`. |
| `data/AppSettings.kt` | Preferencias (`OffDnsMode`: `off` vs `opportunistic`, URL del catálogo, filtro de servidores comunitarios, marca de última sincronización). |
| `data/ProfileBackupCodec.kt` | Exportación/importación JSON (`version: 3` o array plano) con validación y deduplicación por hostname. |
| `catalog/CatalogModels.kt` | Modelos `CatalogTier`, `DnsFeature` y `CatalogDnsEntry`. |
| `catalog/DnsCatalogClassifier.kt` | Clasificador automático con manejo seguro de negaciones (`unfiltered` evaluado primero), insignias de **Privacy Guides** y resúmenes curados/dinámicos en español. |
| `catalog/AdGuardCatalogParser.kt` | Parser híbrido Markdown (AdGuard `KnowledgeBaseDNS`) y JSON personalizado; descarta IPs puras y puertos no-853, deduplica por hostname y extrae `Provider:` en filas de *DNS Privacy*. |
| `catalog/BuiltInCatalog.kt` | Semilla offline de ~30 servidores DoT globales y europeos para que el catálogo funcione antes de la primera sincronización. |
| `catalog/CatalogRepository.kt` | Caché local en `SharedPreferences` y descarga HTTP (`HttpURLConnection`) en `Dispatchers.IO`. |
| `network/DotLatencyTester.kt` | `DotWireCodec` (RFC 7858 TCP/TLS framing) y cliente `SSLSocket` en puerto 853 con SNI y verificación TLS para medir latencia real en `ms`. |
| `system/SystemPrivateDnsManager.kt` | Lectura/escritura de `Settings.Global` (`private_dns_mode`, `private_dns_specifier`) y `StateFlow` reactivo; respeta `OffDnsMode` al desactivar. |
| `shizuku/ShizukuGrantManager.kt` + `PrivilegedHelperService.kt` + `aidl/.../IPrivilegedHelper.aidl` | `UserService` de Shizuku que ejecuta `pm grant <pkg> android.permission.WRITE_SECURE_SETTINGS`. |
| `tile/DnsTileService.kt` | Tile de Ajustes Rápidos (`Activa` / `Automático` / `Desactivada`). |
| `ui/` | `Theme.kt`, `CatalogTab.kt`, `DnsDetailSheet.kt`, `DnsDialogs.kt`, `SettingsSheet.kt`. |

## Reglas de ProGuard / R8

En `app/proguard-rules.pro` se mantienen intactas las clases de `com.turbodns.app.**` y `rikka.shizuku.**` para evitar que R8 elimine el stub AIDL de Shizuku o las actividades exportadas.

## Comandos de compilación y verificación

```bash
# Limpiar, ejecutar tests unitarios y compilar APK release firmada (R8)
gradle clean testDebugUnitTest assembleRelease --no-daemon

# Verificar firma APK v2
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --verbose app/build/outputs/apk/release/app-release.apk

# Auditar permisos (debe incluir únicamente INTERNET, WRITE_SECURE_SETTINGS, API_V23 de Shizuku y el permiso dinámico de AndroidX)
$ANDROID_HOME/build-tools/35.0.0/aapt2 dump permissions app/build/outputs/apk/release/app-release.apk
```

## Pruebas unitarias (`app/src/test/java/com/turbodns/app/`)

- `data/DnsProfileTest.kt`: normalización (incluyendo `:853`), validación DoT y round-trip JSON.
- `data/ProfileBackupCodecTest.kt`: exportación/importación JSON, deduplicación por hostname y soporte de arrays planos.
- `catalog/AdGuardCatalogParserTest.kt`: parseo multi-sección de Markdown de AdGuard, seguridad ante negaciones (`Non-filtering`), `Provider:` inline, JSON personalizado y validación de `BuiltInCatalog`.
- `network/DotWireCodecTest.kt`: trama RFC 7858 y validación de respuesta DNS (ID de transacción, bit QR, longitud mínima).
