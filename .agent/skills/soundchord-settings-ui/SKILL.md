---
name: soundchord-settings-ui
description: Regla visual obligatoria para todas las pantallas, subpáginas y modales de Ajustes en SoundChord (estilo sólido Melodic Dark en ambos temas, sin efecto cristal).
---

# Reglas de UI para Ajustes en SoundChord

## 1. Regla de oro (Tema unificado en Ajustes)
- **Todas las pantallas de Ajustes, subpáginas y modales** usan el **estilo sólido `Melodic Dark`** (`rememberMelodicSettingsPalette()`):
  - Fondo de pantalla sólido (`#0D0D0D` / `#000000` en oscuro).
  - Tarjetas agrupadas sólidas (`#1A1A1A` en oscuro), esquinas `24.dp`, borde sutil `1.dp` (`Color.White.copy(alpha = 0.08f)`).
  - Botón circular de retroceso (`38.dp`, `CircleShape`, `palette.cardBg`, borde `1.dp` `palette.border`) con ícono `Icons.AutoMirrored.Rounded.KeyboardArrowLeft` y título `32.sp` Bold.
  - Íconos circulares (`38.dp`, `palette.iconCircleBg`) y switches `IosSwitch`.
- Este estilo aplica **exactamente igual en `Melodic Dark` y en `Liquid Glass`**.
- **Prohibido** aplicar efecto cristal (`liquidGlassDialogSurface`, `liquidGlassControlSurface`, bordes brillantes o transparencias AGSL/Haze) dentro de Ajustes. El efecto Liquid Glass queda reservado para el reproductor, navegación flotante y miniplayer.

## 2. Regla de modales en Ajustes
- Todo diálogo de configuración, confirmación o selección en Ajustes debe implementarse como un **`ModalBottomSheet`** que sube desde abajo:
  - `containerColor = palette.cardBg` (`#1A1A1A` sólido en oscuro)
  - `shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)`
  - `tonalElevation = 0.dp`
  - Handle superior estándar del `ModalBottomSheet`
  - Botones de acción en píldora en la parte inferior (`MelodicSheetPillButton`).
