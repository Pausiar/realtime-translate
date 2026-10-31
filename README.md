# Realtime Translate · Polaco → Español

App Android nativa (Kotlin + Jetpack Compose) para escuchar polaco con el micrófono, transcribirlo, traducirlo al español y leer la traducción en voz alta.

- Descarga: https://github.com/Pausiar/realtime-translate/releases/latest
- Web: https://pausiar.github.io/realtime-translate/
- Verificación de firma: https://pausiar.github.io/realtime-translate/seguridad.html

## Cómo funciona

1. `SpeechRecognizer` escucha en polaco con resultados parciales cuando Android los entrega.
2. La transcripción se traduce con Google ML Kit. El modelo polaco → español se descarga la primera vez y después la traducción se ejecuta en el teléfono.
3. `TextToSpeech` lee la traducción en español (`es-ES`).
4. El historial de la sesión vive en memoria (máximo 40 entradas) y los ajustes se guardan en `SharedPreferences`.

La app no tiene cuentas, backend ni analítica. El audio se envía al servicio de reconocimiento del sistema (normalmente Google) y no se guarda. Más detalle en la [política de privacidad](https://pausiar.github.io/realtime-translate/privacidad.html).

## Requisitos

- Android Studio Hedgehog o superior.
- Android SDK 34 y JDK 17.
- Dispositivo o emulador Android 8.0 (API 26) o posterior.
- Un servicio de reconocimiento de voz instalado en el dispositivo.

## Compilar

```bash
./gradlew clean build
./gradlew assembleDebug
```

La APK debug queda en `app/build/outputs/apk/debug/app-debug.apk`.

Para una release local hace falta un keystore. El proyecto lee primero `keystore.properties` y, si no existe, las variables de entorno:

- `KEYSTORE_PATH`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

```bash
./gradlew :app:assembleRelease
```

Ni el keystore ni `keystore.properties` se incluyen en el repositorio. No los subas nunca.

## Publicar una versión

El workflow [`.github/workflows/release.yml`](.github/workflows/release.yml) se ejecuta al empujar un tag `v*` o manualmente con `workflow_dispatch`.

1. Actualiza `versionCode` y `versionName` en `app/build.gradle.kts`.
2. Crea y empuja un tag que coincida: por ejemplo, `versionName = "1.1.0"` → `v1.1.0`.
3. El workflow compila con los secretos del repositorio, verifica la firma, calcula el SHA-256 y publica en GitHub Releases:
   - `realtime-translate-v1.1.0.apk`
   - `realtime-translate-v1.1.0.apk.sha256`
   - `realtime-translate-latest.apk`
   - `realtime-translate-latest.apk.sha256`

Secretos necesarios: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD`.

La huella del certificado de firma está publicada en [Seguridad](https://pausiar.github.io/realtime-translate/seguridad.html). Play Protect puede avisar al instalar fuera de Play Store; el aviso no demuestra que el archivo esté dañado, pero conviene verificar siempre el hash y la firma.

## Web

La web estática vive en `docs/` y se publica con [`.github/workflows/pages.yml`](.github/workflows/pages.yml) en GitHub Pages.

- `docs/index.html`: landing.
- `docs/privacidad.html`, `cookies.html`, `aviso-legal.html`, `seguridad.html`, `licencias.html`: páginas legales.
- `docs/privacy.html`: redirección desde la URL antigua que usaban versiones anteriores de la app.
- `docs/script.js`: consulta la API de GitHub para mostrar la última versión, el tamaño y el SHA-256. Si falla, se mantienen los enlaces estáticos.
- `docs/assets/`: tipografías WOFF2 autoalojadas, capturas reales del emulador y favicon.

Previsualizar en local:

```bash
python -m http.server 8000 --directory docs
```

Abre `http://localhost:8000`. La web no usa cookies, analítica ni formularios.

## Estructura

```text
app/                     App Android (Kotlin + Compose)
docs/                    Web estática de GitHub Pages
.github/workflows/       Pages y release firmada
licenses/                SIL Open Font License de las tipografías
keystore.properties      Firma local (ignorado por Git)
```

## Licencia

Código bajo licencia MIT. Las tipografías Vollkorn y Hanken Grotesk usan SIL Open Font License 1.1. Consulta [LICENSE](LICENSE), [licencias.html](docs/licencias.html) y los textos en [`licenses/`](licenses/).

Android, Google y ML Kit son marcas de Google LLC. Este proyecto no está afiliado ni respaldado por Google.

## Seguridad

Para informar de una vulnerabilidad, usa el aviso privado del repositorio. No publiques detalles explotables en un issue. Consulta [SECURITY.md](SECURITY.md).
