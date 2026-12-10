# Melodic Dark stacked sheets

Use this pattern when a secondary sheet is presented over a track or artist sheet in the **Melodic Dark** visual style.

## Independent movement

- Keep the rear sheet mounted while the secondary sheet is open. Mount the front sheet only while its visibility state is true.
- Every secondary sheet opens with `skipPartiallyExpanded = false`; when its content supports a partial anchor it should initially stop near 60% of screen height, not jump directly to full expansion. The user can expand it by dragging upward or scrolling at the top of its content.
- The front sheet owns its vertical drag and sheet state. Derive a clamped `frontProgress` in `0f..1f` from that sheet's live offset and report progress as it is dragged or animated.
- Keep the rear sheet fixed at its vertical anchor while the front is dragged. Use a static stack translation (never add the front drag offset), `scaleX = scaleY = 0.93f`, and scrim alpha `0.38f` while the front is open.
- Derive `closeProgress` only from the front sheet moving below its partial anchor toward `Dismissed`; interpolate the rear scale `0.93f -> 1f` and scrim `0.38f -> 0f` in place. The front sheet alone follows the vertical drag.
- Mirror the front sheet's consumed vertical scroll delta into the rear sheet's independent `ScrollState`; do not share the same scroll state or nested-scroll connection. This keeps both sheets' content moving together while preventing the rear sheet's own modal drag state from being affected by front gestures.
- Prevent the rear sheet from responding to drag gestures while the front sheet is active. When the front sheet closes, its progress returns to `0f` and the rear sheet returns to its original transform.
- Keep the two top edges visually distinct and clean; the front sheet is layered above the rear sheet.

## Secondary sheet content

- Use a centered `Icons.Rounded.KeyboardArrowDown` handle (⌄) for a secondary sheet.
- Long description text starts collapsed at `maxLines = 5` with ellipsis. Animate expansion/collapse with `animateContentSize`; show an interactive **Ver más** / **Ver menos** control when the text overflows (or is longer than 260 characters).
- Keep source attribution visible and aligned to the trailing edge when the expand/collapse control is shown.

## Scope

This is a Melodic Dark interaction rule. Do not alter **LIQUID_GLASS** behavior or shared theme selection to implement this pattern. Do not add custom or unvalidated vector paths for sheet controls.
