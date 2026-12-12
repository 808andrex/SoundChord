---
name: unified-loading
description: Estándar de carga asíncrona para pantallas SoundChord, con estado atómico, ThreeDotsLoadingIndicator reutilizable y tratamiento explícito de carga progresiva.
---

# Carga unificada en SoundChord

Aplica esta guía al crear o modificar pantallas que esperan datos asíncronos. El objetivo es evitar que una pantalla compuesta muestre primero datos provisionales y luego cambie de forma brusca al llegar la respuesta completa.

## Estado de la pantalla

- Modela una petición de página completa con `UiState.Loading`, `UiState.Success(data)` y `UiState.Error(message)`.
- Si el encabezado, las métricas, las secciones y las acciones dependen de una respuesta principal, publica `Success` solamente después de resolver esa respuesta. No marques la pantalla como lista usando una caché parcial, una copia local o una tarjeta inicial si esos datos no completan la página.
- No dibujes secciones derivadas ni tarjetas informativas con valores provisionales mientras el estado principal siga en `Loading`.
- En `Error`, muestra un mensaje claro y una acción de reintento cuando la pantalla pueda reintentarse.

## Indicador compartido

- Usa `com.music.bitchord.ui.components.ThreeDotsLoadingIndicator` para indicar espera en superficies Melodic. No copies la animación dentro de cada pantalla.
- El componente presenta tres círculos con desfase horizontal, escala y opacidad. Admite `modifier`, `color`, `dotSize` y `spacing` para páginas y zonas pequeñas.
- Respeta `PlayerSettings.reduceAnimation`; cuando está activo, presenta tres puntos estáticos.
- Para una carga de página vacía, centra el indicador en el área de contenido. Conserva controles estructurales necesarios, como la barra superior y Atrás.

## Entrada del contenido y cargas progresivas

- Cuando la página completa pase a `Success`, anima su aparición con un fundido breve cercano a 200 ms. Respeta `PlayerSettings.reduceAnimation` y omite el movimiento cuando esté activo.
- Una carga incremental no debe reemplazar contenido válido que ya está visible. Mantén las filas/cards y presenta un indicador compacto al final de la lista o junto a la acción que espera.
- Búsquedas con sugerencias, paginación, esqueletos de contenido y placeholders coherentes pueden mostrar contenido parcial intencionalmente. No los conviertas en una pantalla vacía de espera si eso oculta resultados utilizables o empeora el contexto.
- Los esqueletos existentes son adecuados cuando conservan la estructura de la página y no presentan valores provisionales como definitivos. No reemplaces esqueletos de Home, Biblioteca o detalles por un spinner sin una razón de UX clara.
- Los indicadores de acciones puntuales (descarga, conexión, reproducción, botones ocupados) siguen siendo locales a su control; esta guía no exige reemplazarlos por el indicador de página.

## Pull-to-refresh físico en Inicio Melodic

- En Inicio Melodic, implementa el gesto con nested scroll solo cuando la lista está en el inicio. Durante el arrastre, desplaza el contenido completo hacia abajo con resistencia elástica; no dibujes el indicador como un overlay sobre las tarjetas.
- Presenta `ThreeDotsLoadingIndicator` en el espacio que abre el desplazamiento, con opacidad proporcional al progreso del gesto si resulta útil.
- Al superar el umbral, mantén el contenido cerca de `68.dp` abajo mientras el estado `refreshing` del ViewModel siga activo. Al terminar, recupera la posición con `spring`.
- Las demás variantes visuales conservan su mecanismo de actualización y su indicador propio.

## Límites visuales y de módulos

- Ubica el componente compartido en `sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/components/` y consúmelo desde las pantallas, sin depender de `:app`.
- Mantén aisladas las implementaciones por tema. Un ajuste de Melodic no debe modificar el árbol visual de `LIQUID_GLASS`.
- Usa animaciones mediante `graphicsLayer` cuando se animen escala u opacidad y respeta la preferencia de movimiento reducido.
