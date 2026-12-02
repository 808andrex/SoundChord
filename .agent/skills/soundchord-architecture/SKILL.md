---
name: soundchord-architecture
description: Arquitectura modular real de SoundChord (:app, :shared, :sharedUi, :soundchord:features), desacoplamiento de UI en Compose (límite JVM de 64 KB en MainActivity) y convenciones para crear features.
---

# Arquitectura Modular y Desacoplamiento de UI en SoundChord

Guía técnica obligatoria sobre la arquitectura modular del repositorio, el patrón de estado para evitar `MethodTooLargeException` en Jetpack Compose y las convenciones para incorporar nuevas funciones sin romper la estabilidad del código.

---

## 1. Mapa Exacto de Módulos y Responsabilidades

SoundChord utiliza una arquitectura desacoplada estructurada en cuatro módulos principales:

```
┌────────────────────────────────────────────────────────┐
│                          :app                          │
│ (Application, MainActivity, Services, Player, Widgets) │
└───────┬────────────────────────┬───────────────┬───────┘
        │                        │               │
        ▼                        ▼               │
┌───────────────────────┐ ┌─────────────┐        │
│ :soundchord:features  │ │  :sharedUi  │        │
│ (Radio, Recognition)  │ │ (Themes, UI)│        │
└───────┬───────────────┘ └──────┬──────┘        │
        │                        │               │
        ▼                        ▼               ▼
┌────────────────────────────────────────────────────────┐
│                        :shared                         │
│       (commonMain: Modelos | jvmSharedMain: APIs)      │
└────────────────────────────────────────────────────────┘
```

### `:shared` (Lógica de Negocio y Modelos Multiplataforma)
Módulo Kotlin Multiplatform (KMP) con las reglas de negocio, parsers y persistencia agnóstica:
- **`src/commonMain/kotlin`**: Código Kotlin puro sin APIs de Android ni dependencias JVM específicas.
  - Modelos globales de dominio: `Song`, `BrowseType`, `HomeShelf`, `SearchResult`, `ServerConnectionState`.
  - Interfaces de reproducción inteligente (`smart/`) y configuraciones de usuario (`AppSettings`).
- **`src/jvmSharedMain/kotlin`**: Implementaciones compartidas que requieren JVM/Ktor/Criptografía.
  - Parsers de YouTube/InnerTube (`InnertubeParser`, `poToken`).
  - Integraciones externas: Spotify API, Discord RPC (`Kizzy`), proveedores de letras (LRCLIB, Genius) y WebDAV.

### `:sharedUi` (Componentes Visuales y Recursos Multiplataforma)
Módulo Compose Multiplatform enfocado exclusivamente en la capa de presentación reutilizable:
- **Temas y Estilos**: `SoundChordTheme`, tokens de diseño, paletas dinámicas (`ArtworkPalette`).
- **Componentes base**: Sliders, barras de progreso, badges, haptics bridges y efectos visuales/festivos.
- **Recursos Localizados**: Cadenas (`composeResources/values*`), tipografías e iconografía común.
- *Regla*: No debe depender de `:app` ni de `:soundchord:features`.

### `:soundchord:features` (Módulo Aislado de Características Propias)
Librería Android (`com.android.library`) exclusiva de SoundChord para mantener el código base original de BitChord limpio y facilitar merges upstream:
- **Radio en Vivo (`com.soundchord.features.radio`)**:
  - API cliente RadioBrowser, `RadioRepository`.
  - Persistencia local: `PreferencesRadioFavoritesStore`, `RadioHistoryStore`.
  - UI: `RadioScreen.kt`, `RadioFavoritesScreen.kt`, `RadioHistoryScreen.kt`, `RadioViewModel.kt`.
- **Reconocimiento Musical / Shazam (`com.soundchord.features.recognition`)**:
  - Captura y buffer de micrófono: `AudioRecord`, `VibraState`.
  - Algoritmo de huella y API Shazam: `MusicRecognitionService`, `ShazamApiService`.
  - UI: `RecognitionScreen.kt`, `RecognitionFab.kt`, `RecognitionHistoryScreen.kt`, `RecognitionViewModel.kt`.
- **Salidas de Audio y Escucha Conjunta**: `RemoteAudioReceiver.kt`, `SoundChordAudioOutputSelector.kt`.
- **Recursos propios**: `features/src/main/res/values/strings.xml` y `values-es/strings.xml`, `ic_soundchord_logo.xml`.

### `:app` (Orquestador de Aplicación Android)
Módulo raíz de Android donde convergen todos los módulos:
- Android Manifest, ciclo de vida del sistema, Services (`PlaybackService`, MediaSession, Audio Engine Oboe/ExoPlayer, `CrossfadeController`).
- Widgets de pantalla de inicio (`widget/`).
- Integración con WearOS (`wear/`).
- ViewModels principales de pantalla (`MainViewModel`).
- Orquestación de UI y navegación en Compose (`MainActivity.kt` y sub-hosts en `ui/app/` y `ui/player/`).

---

## 2. Patrón de Estado y Separación de UI en Compose (Límite JVM de 64 KB)

### El Problema de `MethodTooLargeException`
En la JVM, el bytecode de un método compilado no puede exceder los 64 KB. En Jetpack Compose, las funciones `@Composable` con docenas de variables `remember`, `collectAsState`, lambdas anidadas o bloques gigantescos de UI generan métodos sintéticos (`$1`, etc.) que sobrepasan con facilidad este límite (`GenericSignatureFormatError` o `MethodTooLargeException`).

Por este motivo, **`MainActivity.kt` debe mantenerse por debajo de las 950 líneas** y no puede alojar árboles directos de UI ni estados sueltos.

### Arquitectura de Delegación en Hosts Especializados

```
MainActivity.kt
 ├── BitChordApp (Entry point, tema, insets)
 │    ├── BitChordAppEffects (Efectos LaunchedEffect y sincronización reactiva)
 │    └── BitChordAppContent (Estructura visual principal)
 │         ├── BitChordBackHandlers (Gestión de botón atrás para navegación y hojas)
 │         ├── AppNavigationHost (Routing de pantallas y tabs principales)
 │         ├── BitChordChrome (TopBar, FloatingTabBar, menús glaseados/frosted)
 │         ├── BitChordPlayerUi (Miniplayer inferior y Player expandido)
 │         └── BitChordGlobalSheetsUi (Modales globales, menús de canciones, diálogos)
```

### Holders `@Immutable` (`BitChordAppHolders.kt`)
Para evitar recomposiciones masivas y simplificar firmas kilométricas:
1. **`BitChordNavState`**: Estado inmutable de rutas, tabs (`TAB_HOME`, `TAB_RADIO`, etc.), historial y vistas detalladas.
2. **`BitChordPlayerUiState`**: Estado inmutable del reproductor, carátulas, letras, canvas y playback.
3. **`BitChordSheetsUiState`**: Flags y datos de diálogos y sheets abiertos.
4. **`BitChordAppState`**: Contenedor maestro que agrupa `nav`, `player` y `sheets`.
5. **`BitChordAppActions`**: Contenedor inmutable de callbacks y lambdas de acción.

### Flujo de Conexión de Nuevas Pantallas y Modales

#### A. Conectar una nueva pantalla (Ruta de Navegación):
1. **Declarar la ruta en `AppNavigator.kt`**:
   ```kotlin
   sealed interface AppRoute {
       // Si no recibe parámetros:
       data object MiNuevaFeature : AppRoute
       // Si recibe parámetros:
       data class MiNuevaFeature(val id: String) : AppRoute
   }
   ```
2. **Exponer el estado o acción en `AppNavigationHost.kt`**:
   - Si la pantalla requiere comunicarse con el host, añade las propiedades necesarias a `AppNavigationScreenStates` y `AppNavigationScreenActions` (construidas con `rememberAppNavigationScreenStates` y `rememberAppNavigationScreenActions`).
   - Si el estado es autocontenido de la pantalla, instáncialo dentro de la pantalla vía `viewModel()`.
3. **Mapear la ruta dentro de `AppNavigationHost`**:
   ```kotlin
   // En AppNavigationHost.kt dentro de AnimatedContent -> pageContent
   } else if (pageRoute == AppRoute.MiNuevaFeature) {
       MiNuevaFeatureScreen(
           // Pasar dependencias o lambdas desde actions
           onBack = { navigator.pop() }
       )
   }
   ```
4. **Disparar la navegación**:
   ```kotlin
   navigator.push(AppRoute.MiNuevaFeature)
   ```

#### B. Conectar un nuevo Modal o BottomSheet:
- No lo agregues en `MainActivity.kt`.
- Ubícalo en `GlobalSheetsHost.kt` bajo `BitChordGlobalSheetsUi` o en su propia función delegada.
- Agrega el flag de visibilidad al contenedor de estado en `BitChordAppHolders.kt` (`BitChordSheetsUiState` / `BitChordSheetStateHolder`).

---

## 3. Arquitectura Visual Dual v1.4 (`AppVisualTheme`) y Regla Estricta de Aislamiento

Desde `release/v1.4`, SoundChord implementa una **Arquitectura Visual Dual** controlada globalmente desde `LocalSoundChordVisualConfig` (`sharedUi/.../ui/theme/SoundChordVisualConfig.kt`), que separa por completo ambos modos visuales sin parches cruzados ni sobreescrituras:

### A. `AppVisualTheme.EDITORIAL_MINIMAL` (Modo por defecto — 0 % GPU/Blur/Shaders)
Diseñado desde cero para máximo rendimiento y fluidez en dispositivos de gama baja/media (como Honor X7c), con fondos sólidos puros (`#FFFFFF` claro / `#000000` AMOLED oscuro) y separadores de `0.5.dp`:
- **Paquete aislado exclusivo en `:app`:** `app/src/main/java/com/music/bitchord/ui/editorial/`
  - `EditorialBottomChrome.kt` (`EditorialNavBar` + `EditorialMiniPlayerBar` con progreso superior de `1.5.dp`).
  - `EditorialTopHeader.kt` (cabecera limpia con acceso integrado a Reconocimiento Musical/Shazam, Historial y Perfil).
  - `EditorialHomeScreen.kt`, `EditorialExploreScreen.kt`, `EditorialRadioScreen.kt`, `EditorialLibraryScreen.kt`, `EditorialSearchScreen.kt` (conectados a los mismos ViewModels y datos de SoundChord sin heredar ni parchar componentes de Liquid Glass).
- **Reproductor dedicado en `:sharedUi`:** `sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/player/EditorialMinimalPlayer.kt`.
- **Invariante obligatorio:** **0 % de nodos GPU `Haze` / `RuntimeShader` AGSL / `LayerBackdrop` / `glassJelly`** activos cuando `visualTheme == AppVisualTheme.EDITORIAL_MINIMAL`. Nunca introducir lógica ni modificadores de cristal dentro de `ui/editorial/` ni parchar pantallas de `LIQUID_GLASS` con condicionales para simular el tema Editorial.

### B. `AppVisualTheme.LIQUID_GLASS` (Motor Óptico AGSL Portado de Zenith)
Activado **estrictamente** cuando `LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.LIQUID_GLASS`, calibrado mediante `LiquidGlassClarity` (`CRYSTAL`, `BALANCED`, `FROSTED`) y con fallback ligero automático para Android 10–12 (API 29–32):
- **Núcleo óptico KMP (`:sharedUi`):**
  - `OpticalLiquidGlassLens.kt` / `OpticalLiquidGlassLens.android.kt` / `OpticalLiquidGlassLens.jvm.kt`: shader AGSL de doble estado (reposo `0.45f` ↔ elevado `1.0f`, dispersión cromática perimetral y presets `FLOATING_BAR`, `SELECTION_PILL`, `MENU_PANEL`, `PLAYER_CONTROL`).
  - `LyricsGlassHook.kt`: puentes públicos `LocalLyricsGlassDisc` y `LocalLyricsGlassSource` para los discos flotantes de `PlayerLyrics.kt` (provistos por `PlayerSheetContainer.kt` sin añadir código a `MainActivity.kt`).
- **Componentes ópticos en `:app` (`ui/components/`):**
  - `OpticalGlassBottomBar.kt` (lente de navegación arrastrable con estiramiento por velocidad, zoom de icono y colapso en 3 piezas al hacer scroll + `opticalGlassBackdropSurface`).
  - `LiquidGlass.kt` & `backdrop/effects/Lens.kt` (captura de `LocalAppBackdrop` con aberración cromática calibrada).
  - `LiquidThemeSelector.kt` & `GlassSegmentedControl.kt` (selectores segmentados con lente refractiva deslizante para Ajustes).
  - `IosSlider.kt`, `IosSwitch.kt` & `DampedDragAnimation.kt` (sliders y switches con pulgar/lente de cristal).
  - `GlassJelly.kt` (respuesta táctil elástica en botones circulares y cápsulas de cristal).
  - `LyricsGlassDisc.kt` (discos circulares translúcidos que refractan la lista de letras en vivo).
  - `FrostedTopBar.kt`, `FrostedMenus.kt`, `IosMenu.kt`, `AccountProfileSelector.kt` y `RecognitionFab.kt` (`:soundchord:features`) integrados con contenedores ópticos solo bajo `LIQUID_GLASS`.

### Regla de Enrutamiento Limpio
El cambio entre ambos temas ocurre únicamente en los hosts de nivel superior (`AppNavigationHost.kt`, `PlayerSheetContainer.kt`, `FrostedMenus.kt` y controles atómicos de `SettingsSheet.kt`), nunca mezclando árboles de `ui/editorial/` con shaders de `LIQUID_GLASS`.

---

## 4. Convenciones de Nombres, Capas y Checklists al Crear una Feature

### Dónde Ubicar los Archivos

| Tipo de Feature | Ubicación Obligatoria | Paquete Base |
| :--- | :--- | :--- |
| **Exclusiva de SoundChord** (Radio, IA/Audio, Reconocimiento, Herramientas) | `:soundchord:features` | `com.soundchord.features.<nombre>` |
| **Pantalla estándar o flujo core de BitChord** | `:app` | `com.music.bitchord.ui.screens.<nombre>` |
| **Modelo de datos o servicio de red KMP** | `:shared` (`commonMain` o `jvmSharedMain`) | `com.music.bitchord.data.<nombre>` |
| **Widget UI o tema reutilizable** | `:sharedUi` | `com.music.bitchord.ui.components` |

### Estructura Interna dentro de `:soundchord:features`
Para cada feature `<feature_name>`:
```
soundchord/features/src/main/java/com/soundchord/features/<feature_name>/
 ├── data/
 │    ├── <Feature>Item.kt            // Modelos de datos / entidades
 │    ├── <Feature>ApiClient.kt       // Clientes Ktor / APIs HTTP
 │    ├── <Feature>Repository.kt      // Fuente única de verdad
 │    └── Preferences<Feature>Store.kt // Persistencia DataStore / SharedPreferences
 ├── ui/
 │    ├── <Feature>Screen.kt          // Composable principal de la pantalla
 │    ├── <Feature>Components.kt      // Sub-componentes visuales reutilizables
 │    └── <Feature>ViewModel.kt       // ViewModel con StateFlow<UiState>
 └── model/ (Opcional si hay DTOs específicos)
```

### Convenciones de Nombres
- **Pantalla Composable:** `<Feature>Screen.kt` (ej. `RadioScreen.kt`, `RecognitionHistoryScreen.kt`).
- **Diálogos / Sheets:** `<Feature><Propósito>Dialog.kt` o `*Sheet.kt` (ej. `PersonalStationDialog.kt`).
- **ViewModel:** `<Feature>ViewModel.kt` (heredando de `androidx.lifecycle.ViewModel`).
- **Almacenamiento Local:** `<Prefijo><Feature>Store.kt` (ej. `PreferencesRadioFavoritesStore.kt`, `RecognitionHistoryStore.kt`).
- **Repositorio:** `<Feature>Repository.kt`.
- **Ruta:** `AppRoute.<Feature>` en PascalCase.

---

## Checklist de Verificación para Nuevas Features

Antes de dar por finalizada la creación de una feature, verificar cada punto:

- [ ] **Módulo correcto:** ¿Se colocó la lógica exclusiva en `:soundchord:features` para proteger el núcleo del proyecto y mantener limpios los merges upstream?
- [ ] **Localización doble obligatoria:** ¿Todas las cadenas visibles están añadidas a la vez en `strings.xml` (inglés) y `values-es/strings.xml` (español) en el módulo donde reside la UI?
- [ ] **Ruta en AppNavigator:** ¿La nueva pantalla hereda de `AppRoute` en `AppNavigator.kt`?
- [ ] **Desacoplamiento de UI en AppNavigationHost:** ¿La pantalla se ensambla dentro de `AppNavigationHost.kt` (o `GlobalSheetsHost.kt` para modales) y **NO** dentro de `MainActivity.kt`?
- [ ] **Protección del límite JVM de 64 KB:** ¿`MainActivity.kt` permanece por debajo de 950 líneas sin bloques extensos de UI ni estados sueltos añadidos a `BitChordApp`?
- [ ] **Inmutabilidad en Holders:** Si se transmiten estados entre hosts, ¿están empaquetados en clases `@Immutable` en `BitChordAppHolders.kt`?
- [ ] **Aislamiento Dual v1.4:** ¿Todo efecto AGSL/Haze/Backdrop/Jelly está estrictamente condicionado a `LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.LIQUID_GLASS`, dejando `ui/editorial/` y `EditorialMinimalPlayer.kt` con 0 % de sobrecarga GPU?
- [ ] **Visibilidad entre módulos (`:sharedUi` ↔ `:app`):** ¿Los hooks/constantes usados desde `:app` en `:sharedUi` están declarados como `public` (nunca `internal`)?
- [ ] **Compilación:** Nunca ejecutar `./gradlew` desde scripts de terminal; el usuario compila directamente desde Android Studio.
