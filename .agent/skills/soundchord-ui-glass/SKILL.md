---
name: soundchord-ui-glass
description: Estética Apple Music/iOS, modo Liquid Glass, menús esmerilados, alertas estilo iOS, reproductor NowPlayingScreen, cabeceras DetailScreen, contraste de controles, navegación inferior, paleta de Radio y badges NUEVO en Ajustes. Usar al editar pantallas Compose, modales, temas o SettingsSheet.
---

# Guía de Diseño UI/UX, Liquid Glass y Estética iOS/Apple Music en SoundChord

Reglas y patrones visuales obligatorios para el desarrollo y diseño de cualquier pantalla, modal, menú contextual, alerta o acción dentro de SoundChord.

## Escala Universal y Tokenización Visual (Melodic Dark)

Regla obligatoria para toda pantalla Melodic Dark: reutilizar `MelodicScale` (`sharedUi/.../ui/melodic/MelodicScale.kt`) y mantener Inicio, Buscar, Artista, Álbum y Playlist en la misma escala. Esta sección aplica solo a Melodic Dark; no ajustar `LIQUID_GLASS` por estos valores.

- **Tipografía:** título de detalle (Álbum/Playlist) `24.sp` Bold, `lineHeight = 28.sp`, máximo 2 líneas; encabezados de sección `20.sp` Bold; título de canción `16.sp` Medium/SemiBold, `lineHeight = 20.sp`, una línea con ellipsis; subtítulo de artista `14.sp` Normal, `lineHeight = 18.sp`, `Color.White.copy(alpha = 0.65f)`, una línea; título de tarjeta en carrusel `14.sp` SemiBold y subtítulo `12.sp` Normal.
- **Filas de canciones con miniatura (Inicio, Playlist, Artista y Buscar):** portada cuadrada `48.dp`, `RoundedCornerShape(8.dp)`, `6.dp` de padding vertical y altura total uniforme de aproximadamente `60.dp`.
- **Filas numeradas de Álbum:** altura uniforme de aproximadamente `56.dp`–`60.dp`, columna de número `28.dp` y `6.dp` de padding vertical.
- **Píldoras secundarias:** altura `36.dp`, texto `13.sp` Medium. La píldora Guardado en detalle mide `40.dp`.
- **Píldora «Más» de encabezado (Inicio y Artista):** reutilizar `MelodicSectionMorePill`, altura exacta `30.dp`, `CircleShape`, padding horizontal `12.dp` y vertical `0.dp`, contenido en `Alignment.Center`; texto `12.sp`–`13.sp` Medium centrado y sin `includeFontPadding` adicional.
- **Acciones de detalle (Álbum/Playlist):** Guardado `40.dp`; Descargar y Shuffle con icono `24.dp` en área táctil `40.dp`; Play circular rojo de `52.dp`.
- **Carátula principal del detalle (Álbum/Playlist):** `240.dp` cuadrada con `RoundedCornerShape(12.dp)`.
- **Hero de Artista en Melodic Dark:** usar una altura de `350.dp`, `ContentScale.Crop` con `BiasAlignment(0f, -0.25f)` y un degradado superior transparente hasta el `60%`; oscurecer gradualmente solo el `40%` inferior para mantener visible el rostro y legibles el título y los controles.
- **Badge explícito en Melodic Dark:** reutilizar `MelodicExplicitBadge` en filas de Artista, Álbum, Playlist, Inicio y Buscar. Medidas `16.dp × 14.dp`, `RoundedCornerShape(3.dp)`, fondo `Color.White.copy(alpha = 0.72f)` y letra `E` oscura (`#0D0D0D`), `9.sp` Bold. No crear variantes locales por pantalla. Esta regla no modifica los badges de otros temas.
- **Área segura superior:** cabeceras y controles fijados deben aplicar `statusBarsPadding()` y el contenido desplazable debe mantener su inset; al desplazarse nunca deben quedar bajo la status bar.
- **Icono estándar de Descargar en Melodic Dark:** usar el vector de trazo de `ic_melodic_download` (círculo `M22 12...` con flecha hacia abajo `M16 12.5...`) en controles de Playlist/Álbum, menús Mochy y accesos rápidos del reproductor. Mantener los estados de progreso y descarga completada con sus indicadores específicos; no sustituir iconos de Liquid Glass ni pantallas de otros temas.
- **Estado visual de descarga en detalles Melodic Dark:** reutilizar `MelodicDownloadActionButton` y `MelodicTrackDownloadBadge` en Álbum y Playlist, conectados a `Downloads.active`, `Downloads.requested`, `Downloads.collections` y `Downloads.saved`. Mostrar anillo/progreso y animar la flecha durante la descarga; identificar pistas en cola, activas y guardadas sin reservar espacio cuando no hay estado.
- **Badge de descarga por canción:** en todas las filas de canción de Inicio, Buscar, Artista, Álbum y Playlist, ubicar el indicador en la segunda línea antes del badge `E` y del nombre del artista (sin ocupar espacio si no hay estado). Usar `MelodicTrackStatusBadge`, diámetro `12.dp`, anillo de progreso `1.5.dp` y separación horizontal de `4.dp`–`5.dp`.
- **Color de acento dinámico:** toda acción activa de Melodic Dark (Shuffle activo, botón Play, descarga completada/en progreso, badge descargado e iconos/píldoras de acción resaltados) debe usar `MaterialTheme.colorScheme.primary`, nunca un rojo hardcodeado. Los iconos dentro de superficies rellenas de acento usan `MaterialTheme.colorScheme.onPrimary` para mantener contraste incluso con acentos claros. Esta regla no cambia Liquid Glass.
- **Icono estándar de Compartir en Melodic Dark:** usar el vector lineal `MelodicMenuIcons.Share` / `MelodicNowPlayingIcons.Share` (nodo de compartir superior `M8 7...` y bandeja `M8 11...`) en cabeceras, pantallas, botones del reproductor y hojas Mochy. Mantener intactos los iconos de Liquid Glass.
- **Barra de acciones de Álbum Melodic Dark:** la barra superior muestra Atrás a la izquierda y solo Más a la derecha. En la fila principal, el grupo izquierdo contiene Corazón (SVG `M2 8.69444...`; contorno blanco sin guardar y relleno `MaterialTheme.colorScheme.primary` al guardar), Descargar animado y Compartir conectado a la hoja de compartir; a la derecha quedan Shuffle y Play/Pausa. Liquid Glass conserva su barra y acciones propias.
- **Fondo superior de Playlist Melodic Dark:** no renderizar `PageBackground`, portada/collage duplicado ni copia desenfocada detrás de la lista. El fondo dinámico debe empezar en `y = 0.dp`, por detrás de la status bar, con el color dominante de la carátula; mantener ese mismo tono en el borde de overscroll y desvanecerlo a `#0D0D0D` antes de las canciones. Aplicar `statusBarsPadding()` al contenido desplazable, nunca al fondo.

No variar estos tokens por pantalla. Si un componente compartido necesita otro tamaño por su función (p. ej. portada de carrusel o avatar), no tratarlo como fila de canción.

---

## 0. Arquitectura Visual Dual v1.4 (`EDITORIAL_MINIMAL` vs `LIQUID_GLASS`)

SoundChord opera dos temas visuales completamente independientes controlados por `LocalSoundChordVisualConfig.current.visualTheme`:

- **`AppVisualTheme.EDITORIAL_MINIMAL` (Aislado, 0 % GPU):**
  - Reside exclusivamente en `app/src/main/java/com/music/bitchord/ui/editorial/` (`EditorialBottomChrome.kt`, `EditorialTopHeader.kt`, `EditorialHomeScreen.kt`, `EditorialExploreScreen.kt`, `EditorialRadioScreen.kt`, `EditorialLibraryScreen.kt`, `EditorialSearchScreen.kt`) y `sharedUi/.../ui/player/EditorialMinimalPlayer.kt`.
  - Superficies sólidas puras (`#FFFFFF` claro / `#000000` AMOLED oscuro), bordes `0.5.dp`, **cero** `Haze`, **cero** `LayerBackdrop`, **cero** shaders AGSL y **cero** `glassJelly`.
  - **Regla estricta:** Jamás inyectar modificadores de Liquid Glass en `ui/editorial/` ni reintroducir parches condicionales de Editorial en pantallas exclusivas de Liquid Glass.

- **`AppVisualTheme.LIQUID_GLASS` (Motor Óptico AGSL Portado de Zenith):**
  - Todo shader AGSL (`OpticalLiquidGlassLens`, `opticalGlassBackdropSurface`, `liquidGlass`, `LyricsGlassDisc`, `LiquidThemeSelector`, `GlassSegmentedControl`, `IosSlider`, `GlassJelly`) debe comprobar explícitamente `LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.LIQUID_GLASS`.
  - Calibración de claridad sin saturar Ajustes con sliders técnicos: 3 presets (`LiquidGlassClarity.CRYSTAL`, `BALANCED`, `FROSTED`, mostrado como **Tintado**) más fallback ligero sin `RuntimeShader` en Android 10–12.
  - **Tintado (`FROSTED`, estilo Apple Music Android):** superficie sólido-tintada limpia, uniforme y de alto contraste sin blur en tiempo real (`blurRadius = 0.dp`, `blurScale = 0f`, `lensScale = 0f`, dispersión cromática `0f`), sin muestreo `Backdrop`/`Haze`, sin shaders costosos y sin gradiente especular intenso (`TINTED_BORDER_WIDTH = 0.8.dp`):
    - **Barra inferior, mini-player y tarjetas flotantes (*Álbum reciente*, tarjeta de Estación, menús y diálogos):** grafito `Color(0xFF1F1F23)` al `0.95f` en oscuro con borde uniforme `Color.White @ 0.08f` (`0.8.dp`); `Color(0xFFF2F2F7)` al `0.95f` en claro con borde uniforme `Color.Black @ 0.08f` (`0.8.dp`).
    - **Cápsula superior de acciones (`<`, compartir, `...`) y botones circulares (`Shuffle`, `+`, `arrow-down`, `✓`):** `Color(0xFF28282D)` al `0.86f` en oscuro (o `Color.White @ 0.12f` sobre fondos degradados de portada coloreados) con borde discreto `Color.White @ 0.10f` (`0.8.dp`); `Color(0xFFE5E5EA)` al `0.88f` en claro con borde `Color.Black @ 0.08f` (`0.8.dp`).
    - `Modifier.liquidGlass`, `Modifier.opticalGlassBackdropSurface`, `Modifier.opticalLiquidGlassLens` y `Modifier.liquidGlassControlSurface` resuelven este preset antes de registrar o muestrear `Backdrop` o `Haze`.
  - **Componentes ópticos clave en `LIQUID_GLASS`:**
    - **Barra inferior flotante (`OpticalGlassBottomBar.kt`):** Lente seleccionable arrastrable (`1.08f`, estiramiento por velocidad, zoom de icono `1.15f`) y modo colapsado en 3 piezas al hacer scroll.
    - **Botón flotante de Reconocimiento Musical (`RecognitionFab.kt` + `FrostedMenus.kt`):** Círculo cristalino real (`OpticalLensPreset.PLAYER_CONTROL` + `opticalGlassBackdropSurface` + `glassJelly`) que deja refractar el color de las portadas detrás (prohibido fondo gris sólido opaco en `LIQUID_GLASS`).
    - **Cabeceras y perfil (`FrostedTopBar.kt` + `DetailScreen.kt`):** Botón circular `<` con `glassJelly`, cápsula superior derecha de Historial + Perfil con crecimiento *spring* anclado a la derecha y `avatarFill`, y despliegue `DetailActionReveal` (Compartir, Buscar, Ordenar, `...`, `X`) en álbumes y playlists.
    - **Ajustes (`SettingsSheet.kt`):** `LiquidThemeSelector` para Tema, `GlassSegmentedControl` para todos los selectores segmentados (`Output precision`, etc.) e `IosSlider` con pulgar/lente refractivo para `Crossfade` y sliders de Ajustes.
    - **Letras del reproductor (`PlayerLyrics.kt` + `LyricsGlassDisc.kt`):** Discos circulares flotantes sobre la barra de progreso que refractan la lista de letras en vivo (`LocalLyricsGlassSource` / `LocalLyricsGlassDisc`).

---

## 0.1. Tokens de Radios de Esquina (Geometría iOS / Apple Music)

Todos los contenedores flotantes (excluyendo `ui/editorial/` y miniaturas estándar de portadas) deben usar radios orgánicos amplios estilo iOS definidos en `SoundChordVisualConfig.kt`:

- **Menús flotantes, diálogos y hojas modales (`28.dp`–`32.dp`):**
  - `FLOATING_MENU_CORNER = 30.dp`: menú de opciones del reproductor (`NowPlaying` / `IosMenuPopover` / `SongActionsMenu`), `BrowseActionsMenu`, `StationActionsMenu`, `HeldContextMenu` y `AddSongsDialog`.
  - `FLOATING_DIALOG_CORNER = 28.dp`: `LiquidGlassDialog` (vía `liquidGlassDialogShape()`), `FrostedMenuPanel`, `FrostedLibraryImportMenu`, `historyDialogSurface`, `AppleMusicImportAlert`, `RadioHistoryScreen` y `MixViewPopup` (`32.dp` en `FloatingCard` / *Novedades* y `SoundChordAudioOutputSheet`).
  - `FLOATING_SHEET_CORNER = 28.dp`: hojas modales `ModalBottomSheet`, `PlayerDrawer` (*Salida de audio*) y `LyricsOffsetSheet`.
- **Tarjetas flotantes interiores, bloques de sección y barras flotantes (`22.dp`–`26.dp`):**
  - `FLOATING_SECTION_CORNER = 22.dp`: tarjetas de sección/grupo y selector visual en `SettingsSheet`, tarjetas de privacidad en *Nueva lista*, banners de estado en `UpdateAvailableDialog` y tarjetas de Radio/Moods (`QuickMixCard`, `MixCarouselCard`, `MoodGenresScreen`).
  - `FLOATING_CARD_CORNER = 24.dp`: tarjetas destacadas (*Álbum reciente* en artista, tarjeta de *Estación* en Radio), toasts (`QueueActionNoticeHost`) y barras de acción flotantes (`QueueSelection`, `LyricsShare`, `playerBarSurface`); `26.dp` en tarjetas de categorías de Radio.
- **Píldoras, barras de búsqueda y botones cápsula:** `CircleShape` (`50%`).
- **Portadas de álbumes y miniaturas en cuadrículas/listas:** mantener radios estándar de `8.dp`–`12.dp` sin alterar para no deformar el arte de los discos.
- **Consistencia para nuevos temas y Figma:** Cualquier nueva pantalla, modal o diseño importado desde Figma en `LIQUID_GLASS` debe reutilizar estos tokens (`FLOATING_*_CORNER` / `CircleShape`), respetando el aislamiento estricto de `ui/editorial/`.

---

## 1. Menús Flotantes Esmerilados y Ópticos (`FrostedMenus.kt` / `IosMenu.kt`)
Todo menú contextual o de ordenamiento (*Orden predeterminado*, *Alfabético (A a Z)*, *Alfabético (Z a A)*, opciones de biblioteca `FrostedLibrarySortMenu`, playlists/álbumes `BrowseActionsMenu`, canciones `SongActionsMenu`, emisoras `StationActionsMenu`, etc.) debe evitar contenedores grises opacos de Material (`DropdownMenu` estándar) bajo `LIQUID_GLASS`:
- **Contenedor y Superficie (`LIQUID_GLASS`):** Usar `FrostedMenuPanel` (`opticalGlassBackdropSurface` con `OpticalLensPreset.MENU_PANEL`) o `IosMenuPopover` (`iosMenuPanel` con `LocalAppBackdrop` + lente AGSL refractiva y borde especular iluminado).
- **Geometría y Bordes:** Esquinas ampliamente redondeadas de `28.dp`–`30.dp` (`FLOATING_MENU_CORNER = 30.dp` en `IosMenuPopover`, `FLOATING_DIALOG_CORNER = 28.dp` en `FrostedMenuPanel`) bajo `LIQUID_GLASS`, con borde especular iluminado y sombra difusa suave (o borde uniforme `0.8.dp` en *Tintado*); bajo `EDITORIAL_MINIMAL`, superficie sólida (`visualConfig.solidBarSurface`) con borde hairline `0.5.dp`.
- **Distribución de Filas:** Altura mínima generosa (`minHeight = 44.dp`), espaciado horizontal de `12.dp` a `20.dp` y tipografía legible (`bodyLarge`).
- **Alineación de Iconos:**
  - En menús de acciones: icono descriptivo a la izquierda alineado limpiamente con el texto.
  - En menús de ordenamiento/selección: tick de confirmación (`✓`, `Icons.Rounded.Check`) en el extremo derecho.
- **Acento Rojo de Marca:** Los elementos activos/seleccionados y las acciones destructivas (como *Eliminar playlist* o desvincular) usan el color rojo acento de la app (`MaterialTheme.colorScheme.primary` o tono destructivo).

---

## 2. Diálogos de Confirmación, Selectores y Avisos (`LiquidGlassDialog.kt` / `AccountAlerts.kt` / `GlobalSheetsHost.kt`)

> **Regla obligatoria (persistente):** Todo nuevo diálogo modal, alerta de confirmación o selector emergente en SoundChord debe usar el contenedor `LiquidGlassDialog` / superficie óptica (`Modifier.liquidGlassDialogSurface` o `opticalLiquidGlassLens` en `:soundchord:features`) cuando `visualTheme == AppVisualTheme.LIQUID_GLASS` y respetar `EditorialDialog` (superficie sólida con borde hairline `0.5.dp` y 0 % shaders/Haze/LayerBackdrop) cuando `visualTheme == AppVisualTheme.EDITORIAL_MINIMAL`; nunca usar `AlertDialog` opacos por defecto.

Cualquier alerta informativa, de confirmación, de entrada de texto o selector emergente (ej. *Portada guardada localmente*, *¿Eliminar el modelo de Automix?*, *¿Borrar el historial de reconocimiento?*, *¿Eliminar la copia de dispositivo?*, *Importar playlist de Apple Music*, *Información de la canción*, *Idioma de la aplicación*, *Flujo de procesamiento de audio*, *Enviar a*) debe prescindir de los `AlertDialog` genéricos de Material 3 y utilizar `LiquidGlassDialog`, `AlertScaffold` (`InfoAlert` / `ConfirmationAlert` / `CleanConfirmationAlert`) o `Modifier.liquidGlassDialogSurface(...)`.

> **Contenedor modal unificado:** Todas las etapas de un flujo multi-paso (incluidos pegar enlace, vista previa y ajustes de privacidad en importadores Apple Music / Spotify) permanecen dentro de la misma superficie Liquid Glass y conservan su geometría, blur Haze real del fondo, tinte ahumado oscuro suficiente para separar el texto y borde especular biselado. Cambiar de etapa reemplaza solo el contenido interior; no se debe abrir una tarjeta nueva, quitar el tinte ni presentar una vista previa fuera del modal. Las confirmaciones de desconexión, borrado de historial, eliminación de modelos, importación de backup y borrado de playlists/emisoras deben reutilizar exactamente el mismo shell (`AlertScaffold` / `liquidGlassDialogSurface` o su pareja óptica en `:soundchord:features`), manteniendo las acciones y el texto destructivo legibles sobre cualquier pantalla.

- **Superficie Dual-Theme:**
  - **`AppVisualTheme.LIQUID_GLASS`:** Esquinas curvas (`28.dp`, `FLOATING_DIALOG_CORNER` vía `liquidGlassDialogShape()`), interior cristalino ahumado translúcido, refracción óptica / dispersión cromática sutil en bordes curvos y brillo especular biselado superior/inferior (mismo lenguaje óptico que `FrostedLibrarySortMenu` / *Orden predeterminado*). En diálogos in-tree (`inOwnWindow = false`) muestrea `LocalAppBackdrop` con `liquidGlass` / `opticalGlassBackdropSurface`; en ventanas `Dialog` propias (`inOwnWindow = true`) combina relleno ahumado translúcido con `opticalLiquidGlassLens(OpticalLensPreset.MENU_PANEL, isLifted = true, enableRuntimeLens = false)` para evitar auto-refracción del texto.
  - **`AppVisualTheme.EDITORIAL_MINIMAL` (`EditorialDialog`):** Superficie sólida limpia (`visualConfig.solidBarSurface`), esquinas `14.dp` (`ALERT_CORNER`), borde hairline `0.5.dp` (`visualConfig.solidBarBorder`) y **0 %** `Haze` / `LayerBackdrop` / shaders AGSL.
- **Dimensiones, Tipografía y Divisores:**
  - **Dimensiones Exactas:** Ancho fijo nativo (`ALERT_WIDTH = 270.dp`, o `290.dp` en formularios de texto / `320.dp` en `AudioPopupCard`).
  - **Espaciado y Jerarquía Tipográfica:**
    - Contenedor de texto: `padding(horizontal = 16.dp, vertical = 19.dp)`.
    - **Título:** Centrado, peso seminegrita (17sp, `FontWeight.W600`, color `MaterialTheme.colorScheme.onSurface`, `TextAlign.Center`).
    - **Cuerpo / Descripción:** Centrado debajo con `padding(top = 4.dp)`, tamaño secundario legible (13sp, interlineado de 17sp, color `MaterialTheme.colorScheme.onSurface`, `TextAlign.Center`).
  - **Líneas Divisoras Hairline:** Separadores horizontales finos a ancho completo (`AlertRule()`, `LiquidGlassDialogDivider()` o `HorizontalDivider`, grosor exacto `0.5.dp`, color `MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f..0.16f)`) debajo de la descripción y entre botones.
  - **Distribución de 2 Acciones Apiladas a Ancho Completo:**
    Cuando un diálogo requiera 2 acciones (como `Cancelar` + `Eliminar` / `Elegir archivo`):
    1. **Divisor horizontal fino a ancho completo** (`0.5.dp`) tras la descripción.
    2. **Botón superior a ancho completo:** `Cancelar` (altura exacta `44.dp`, texto limpio centrado en `onSurface`, peso normal `FontWeight.Normal`, 17sp, sin recuadros ni bordes internos).
    3. **Divisor horizontal fino a ancho completo** (`0.5.dp`) entre ambos botones.
    4. **Botón inferior a ancho completo:** `Eliminar` / `Elegir archivo` (altura exacta `44.dp`, texto limpio centrado en color rojo acento de la app `MaterialTheme.colorScheme.primary`, peso seminegrita `FontWeight.W600`, 17sp, sin recuadros ni bordes internos; nunca usar el tono rosado pastel `colorScheme.error` de Material 3).
  - **Física y Animación:** Escala elástica suave (`spring` `0.90f → 1f`, `dampingRatio = 0.76f`, `stiffness = 420f`) mediante `Modifier.graphicsLayer` acompañada de fundido (`tween(160)`), con contracción suave al cerrar antes de ejecutar el callback `onDismiss`.

---

## 3. Paneles / Sheets con Desenfoque y Búsqueda Integrada (`AddSongsDialog.kt` / `PlaylistPickerSheet.kt`)
Los modales para añadir canciones a listas de reproducción o a la cola deben componerse como paneles flotantes glaseados:
- **Fondo Translúcido Teñido:** Superficie con efecto vidrio esmerilado que toma un tinte suave del fondo o carátula actual mediante `iosMenuPanel` o `Haze`.
- **Cabecera Funcional:**
  - Título principal en negrita a la izquierda (*Añadir canciones*).
  - Acción de cierre textual a la derecha en rojo acento (*Listo* / `TextButton` primario).
- **Buscador Tipo Píldora:** Campo de texto integrado tipo cápsula redondeada (`PillTextField` o `BasicTextField` con `CircleShape` o `RoundedCornerShape(16.dp)`):
  - Icono de lupa a la izquierda.
  - Placeholder estándar: *"Artistas, canciones, letras y más"*.
  - Botón de limpieza `X` a la derecha cuando hay texto.
- **Filas de Pistas con Botón Circular:** Cada pista muestra su carátula cuadrada redondeada, título, artista y un botón circular flotante con el icono `+` a la derecha para agregar inmediatamente sin abandonar la búsqueda.

---

## 4. Cabeceras de Detalle, Campos de Búsqueda, Selectores Segmentados, Paneles de Control y Toasts (`DetailScreen.kt` / `SearchField.kt` / `OpticalLiquidGlassLens.kt` / `PlayerDrawer.kt` / `QueueActionNotice.kt`)

> **Regla obligatoria (persistente):**
> - Todos los **botones circulares** (cierre `X`, *Aleatorio*, *Favorito*, *Silenciar/Audio*, *Compartir* en Historias de Replay, cierre de selección en Cola), **píldoras secundarias** (*✓ Guardada en Biblioteca*, *Guardar* en *Compartir la letra*, *Cancelar* en selección de letras, acciones secundarias en Replay), **barras de acción flotantes** (selección de letras, selección de cola *+ Playlist / Quitar / Descargar*), **tarjetas destacadas** (*Álbum reciente*, privacidad y portada en *Nueva lista*) y **toasts/snackbars flotantes** (*Se quitó [canción] · Deshacer* y avisos generales) deben usar los modificadores/superficies Liquid Glass (`Modifier.liquidGlassControlSurface`, `Modifier.playerBarSurface` o `Modifier.zenithGlassBarSurface`) cuando `visualTheme == AppVisualTheme.LIQUID_GLASS` — **nunca** fondos grises opacos planos (`#1C1C1E`, `#2C2C2E`, `#282828`) — y respetar la variante limpia sólida (0 % shaders/Haze/LayerBackdrop) cuando `visualTheme == AppVisualTheme.EDITORIAL_MINIMAL`.
> - Todos los **campos de búsqueda** (`SearchField`, `DetailSearchField`, `PlaylistSearchField`, `AddSongsDialog`, *Historial de reconocimiento*, Radio), **selectores segmentados** (`GlassSegmentedControl`, `PeriodPicker` / `SegmentedRow` en Replay) y **tarjetas de paneles de control del reproductor** (`PlayerDrawer` / *Salida de audio*, `AudioPopupCard`) deben reutilizar el componente/modificador óptico `LiquidGlass` (`liquidGlassControlSurface` / `opticalLiquidGlassLens`) cuando `visualTheme == AppVisualTheme.LIQUID_GLASS` y respetar `EDITORIAL_MINIMAL` sin shaders ni Haze.
> - La tarjeta flotante `SoundChordAudioOutputSheet` debe conservar su blur del `HazeState` existente y añadir el bisel elevado `opticalLiquidGlassLens(MENU_PANEL)` en `LIQUID_GLASS`; no instalar otro `hazeSource` ni otra captura de pantalla para el panel.

En pantallas de colección (Playlists, Álbumes, Artistas, Estaciones):
- **Botón Atrás Esmerilado:** Botón circular translúcido (`<`, `CircleIconButton`) ubicado en la esquina superior izquierda sobre la carátula o degradado.
- **Cápsula de Acciones Agrupada:** En la barra superior derecha, agrupar las acciones en una cápsula flotante o fila de botones discretos:
  - Búsqueda / Cerrar búsqueda (`Search` / `Close`).
  - Ordenar canciones (`Sort`).
  - Menú de más opciones (`•••`, `MoreHoriz`).
- **Buscador Interno de Lista:** Al activar la búsqueda, desplegar `DetailSearchField` justo bajo la cabecera: contenedor redondeado con borde tenue y texto *"Buscar en esta lista"*.
- **Fila Principal de Reproducción y Artista:**
  - En álbumes/playlists: cápsula principal `ActionPill` (*▶ Reproducir*) en blanco/alto contraste flanqueada por dos `CircleIconButton` de `50.dp` (`RELEASE_SIDE_BUTTON`) con `liquidGlassControlSurface`.
  - En artistas (`ActionRow` + `TopReleaseCard`): botones circulares *Aleatorio* y *Favorito* con `liquidGlassControlSurface`, botón central `PlayCircle` con borde óptico especular en `LIQUID_GLASS`, y **separación vertical obligatoria de `20.dp`–`26.dp`** entre la fila de botones del artista y la tarjeta destacada de *Álbum reciente* (`TopReleaseCard`) para que nunca se toquen visualmente.

---

## 5. Tipografía Editorial Apple Music y Separadores de Lista
- **Encabezados Editoriales:** Títulos de pantalla y secciones principales (*Estación de...*, *Canciones recomendadas*, *Recientes*, *Find Your Mood*) deben emplear tipografía grande en negrita con contraste marcado sobre fondo oscuro.
- **Separadores Hairline en Listas:**
  - Las listas verticales de pistas (como el bloque *Recientes* en Inicio o las listas de canciones en álbumes y playlists) se separan mediante líneas horizontales sutiles (`HorizontalDivider` de `0.5.dp`, color `outline` o `palette.divider`).
  - **Alineación con el texto:** El separador debe tener un `padding(start = 60.dp)` (o `97.dp` en miniaturas de video) para iniciar exactamente donde comienza el texto del título de la pista, dejando despejado el icono/arte de la carátula.
  - **Prohibido encajonar en tarjetas:** Nunca encerrar cada canción de una lista vertical en tarjetas individuales independientes con elevación o bordes completos.

---

## 6. Reproductor NowPlaying (`NowPlayingScreen.kt` / `PlayerFrost.kt`)
- **Contraste de Botones Circulares:** Los botones circulares de Favorito (`★`) y Más opciones (`•••`) deben mantener un fondo esmerilado con opacidad/tinte suficiente para destacar con nitidez sobre portadas claras o Canvas animados.
- **5 Controles de Transporte Opcionales:** Si `showPlayerShuffleRepeatButtons` está activo, mostrar 5 controles simétricos en la fila de transporte (Aleatorio a la izquierda, 3 controles centrales, Repetir a la derecha) respetando `controlsLocked` en sesiones de *Escuchar juntos*.

---

## 7. Navegación Inferior (`GlassNavBar.kt` / `FloatingBottomBar.kt` / `AppNavigationHost.kt`)
- **Cambio Inmediato de Pestaña:** Tocar una pestaña distinta a la activa cambia inmediatamente de destino sin quedar retenido por *scroll to top*.
- **Scroll to Top Condicional:** `animateScrollToItem(0)` solo debe dispararse al tocar la pestaña que **ya estaba activa**.
- **Superposiciones:** Nunca dejar pantallas superpuestas al cambiar de pestaña, tanto con Liquid Glass activado como desactivado.

---

## 8. Pestaña Radio (`:soundchord:features`)
- **Paleta de Colores:** Las tarjetas de Géneros y Países deben usar degradados suaves y desaturados armónicos con las tarjetas superiores de Mixes, evitando colores neón estridentes.

---

## 9. Badges Dinámicos `NUEVO` en Ajustes (`AppSettings.kt` / `SettingsSheet.kt`)
- **Ciclo de Vida:** Toda opción nueva en Ajustes registra su constante `FEATURE_<NOMBRE>` en `AppSettings.kt`, conecta `R.string.settings_badge_new` en su categoría y fila concreta, y llama a `AppSettings.markFeatureSeen(FEATURE_<NOMBRE>)` al interactuar con ella (nunca al abrir Ajustes).
- **Una Sola Línea:** Renderizar el badge siempre en una sola línea horizontal (`maxLines = 1`, `softWrap = false`).

---

## 10. Sheets apilados en Melodic Dark

Estas reglas se aplican únicamente a `MELODIC_DARK`; no cambian el comportamiento ni el diseño de `LIQUID_GLASS`:

1. Todo sheet secundario apilado abre con `skipPartiallyExpanded = false` y, cuando el contenido lo permite, se detiene inicialmente cerca del 60 % de la altura de pantalla. La expansión completa queda a cargo del gesto ascendente del usuario.
2. El sheet trasero permanece fijo en su ancla vertical durante el arrastre frontal, con una traslación de stack estática (nunca sumar el drag del frontal), `scaleX = scaleY = 0.93f` y scrim `0.38f` mientras el frontal está abierto. Solo cuando el frontal baja del ancla parcial hacia `Dismissed`, escala `0.93f -> 1f` y scrim `0.38f -> 0f` interpolan en el mismo sitio.
3. El frontal y el trasero conservan `ScrollState` independientes. El scroll vertical consumido por el frontal se refleja en el estado de scroll trasero, sin compartir su estado modal de arrastre ni conectar sus `NestedScrollConnection`.
4. La superficie opaca `#161618` de cada hoja apilada debe cubrir hasta el borde físico inferior. Coloca `navigationBarsPadding()` como espacio interno después del botón final, dentro de la superficie oscura; no dejes el inset fuera del fondo opaco.
5. El sheet trasero escala con `TransformOrigin(0.5f, 1f)` para mantener fijo su borde inferior. No apliques una `translationY` negativa al contenedor de la hoja que pueda descubrir una franja inferior durante el arrastre o el cierre del sheet frontal.
