---
name: soundchord-ui-glass
description: Estética Apple Music/iOS, modo Liquid Glass, menús esmerilados, alertas estilo iOS, reproductor NowPlayingScreen, cabeceras DetailScreen, contraste de controles, navegación inferior, paleta de Radio y badges NUEVO en Ajustes. Usar al editar pantallas Compose, modales, temas o SettingsSheet.
---

# Guía de Diseño UI/UX, Liquid Glass y Estética iOS/Apple Music en SoundChord

Reglas y patrones visuales obligatorios para el desarrollo y diseño de cualquier pantalla, modal, menú contextual, alerta o acción dentro de SoundChord.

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
