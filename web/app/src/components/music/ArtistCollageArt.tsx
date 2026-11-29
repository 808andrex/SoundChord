import { useEffect, useRef, useState } from 'react';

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

interface ArtistCollageArtProps {
  images: string[];
  palette: CollagePalette;
  className?: string;
}

/**
 * Exact geometric translation of SoundChord Android/Desktop ArtistCollageArt:
 *
 * val slots = when (images.size) {
 *     0 -> emptyList()
 *     1 -> listOf(Triple(0.5f, 0.34f, 0.66f))
 *     2 -> listOf(Triple(0.40f, 0.28f, 0.60f), Triple(0.72f, 0.52f, 0.36f))
 *     else -> listOf(Triple(0.37f, 0.257f, 0.594f), Triple(0.76f, 0.48f, 0.333f), Triple(0.457f, 0.608f, 0.29f))
 * }
 * val diameter = w * d
 * offset(x = w * cx - diameter / 2, y = h * cy - diameter / 2).size(diameter).clip(CircleShape)
 *
 * Notice:
 * - w is card width, h is card height
 * - diameter is proportional to WIDTH (w * d)
 * - cx is fraction of width (w * cx)
 * - cy is fraction of HEIGHT (h * cy)
 */
export function ArtistCollageArt({ images, palette, className = '' }: ArtistCollageArtProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  // Default to standard 3:4 card proportions to avoid any render delay
  const [dimensions, setDimensions] = useState<{ width: number; height: number }>({ width: 270, height: 360 });
  const [failedImages, setFailedImages] = useState<Set<string>>(new Set());

  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;

    const measure = () => {
      const rect = el.getBoundingClientRect();
      if (rect.width > 0 && rect.height > 0) {
        setDimensions({ width: rect.width, height: rect.height });
      }
    };

    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  const validImages = images.filter((img) => Boolean(img) && !failedImages.has(img));

  const slots = (() => {
    if (validImages.length === 0) return [];
    if (validImages.length === 1) return [{ cx: 0.5, cy: 0.34, d: 0.66 }];
    if (validImages.length === 2) {
      return [
        { cx: 0.4, cy: 0.28, d: 0.6 },
        { cx: 0.72, cy: 0.52, d: 0.36 },
      ];
    }
    return [
      { cx: 0.37, cy: 0.257, d: 0.594 },
      { cx: 0.76, cy: 0.48, d: 0.333 },
      { cx: 0.457, cy: 0.608, d: 0.29 },
    ];
  })();

  const { width: w, height: h } = dimensions;

  return (
    <div
      ref={containerRef}
      className={`relative size-full overflow-hidden ${className}`}
      style={{
        background: `linear-gradient(to bottom, ${palette.top}, ${palette.bottom})`,
      }}
    >
      {w > 0 &&
        h > 0 &&
        slots.map((slot, idx) => {
          const url = validImages[idx];
          if (!url) return null;

          const diameter = w * slot.d;
          const left = w * slot.cx - diameter / 2;
          const top = h * slot.cy - diameter / 2;

          return (
            <div
              key={`${url}-${idx}`}
              className="absolute aspect-square overflow-hidden rounded-full bg-black/18 shadow-[0_4px_14px_rgba(0,0,0,0.22)] transition-transform duration-500 ease-out group-hover/hero:scale-103 select-none pointer-events-none"
              style={{
                left: `${left}px`,
                top: `${top}px`,
                width: `${diameter}px`,
                height: `${diameter}px`,
              }}
            >
              <img
                src={url}
                alt=""
                className="size-full rounded-full object-cover object-top select-none pointer-events-none"
                referrerPolicy="no-referrer"
                loading="eager"
                onError={() => {
                  setFailedImages((prev) => new Set(prev).add(url));
                }}
              />
            </div>
          );
        })}
    </div>
  );
}
