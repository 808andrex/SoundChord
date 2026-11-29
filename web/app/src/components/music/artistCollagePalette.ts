export interface CollagePalette {
  top: string;
  bottom: string;
  eyebrow: string;
}

/**
 * Vivid backdrops identical to SoundChord Mobile's TopPicksShelf.kt:
 * One per artist and the same one every day.
 */
export const COLLAGE_PALETTES: CollagePalette[] = [
  { top: '#8F3F00', bottom: '#FF6A0F', eyebrow: '#FFC48A' },
  { top: '#2D8A20', bottom: '#4FD22C', eyebrow: '#CBFFA3' },
  { top: '#173E9E', bottom: '#2F7BFF', eyebrow: '#C0D8FF' },
  { top: '#4A1E99', bottom: '#8A4BFF', eyebrow: '#DCC8FF' },
  { top: '#0B6E6E', bottom: '#14B8A6', eyebrow: '#B5FFF3' },
  { top: '#8E1426', bottom: '#F0364F', eyebrow: '#FFC4CC' },
];

export function getCollagePalette(name: string): CollagePalette {
  let hash = 0;
  for (let i = 0; i < name.length; i++) {
    hash = (hash << 5) - hash + name.charCodeAt(i);
    hash |= 0;
  }
  const index = Math.abs(hash) % COLLAGE_PALETTES.length;
  return COLLAGE_PALETTES[index] ?? COLLAGE_PALETTES[0]!;
}
