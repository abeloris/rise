# Rise

App Android para convertir «algún día» en un plan concreto («el sábado, contigo») y
guardar el recuerdo cuando se cumple. Un solo usuario, sin cuentas y sin conexión.

Desarrollada con Claude Code.

## Cómo está organizada

Un solo módulo, `app` (Kotlin, Jetpack Compose y Material 3 Expressive), con los
paquetes al estilo de Now in Android:

- `core/model`: el modelo (`Plan`, `Progress`) y las fechas.
- `core/database`: Room (el esquema se exporta a `app/schemas/`).
- `core/data`: repositorios (planes, preferencias con DataStore, copia de
  seguridad en `.zip` con `rise.json` y `media/`; formato 2 desde las fotos y enlaces) y la copia de las fotos dentro de la app.
- `core/designsystem`: tema, tipografía (Roboto Flex) y componentes.
- `core/ui`: lo que une el modelo con la interfaz (textos, iconos, calendario, compartir).
- `feature/*`: inicio, plan, editor, historia, dumps y ajustes. Cada pantalla tiene su ViewModel
  con un `UiState` y se parte en `…Route` (con el ViewModel) y `…Screen` (sin estado).
- `widget/`: los widgets del corcho y de un plan (Glance).
- `navigation/`: Navigation 3. Las dependencias se crean a mano en `AppContainer`.

Pruebas: `./gradlew testDebugUnitTest`. APK de pruebas: `./gradlew assembleDebug`.

La tipografía Roboto Flex se distribuye con la licencia
SIL Open Font License 1.1 (`app/src/main/assets/licences/`).
