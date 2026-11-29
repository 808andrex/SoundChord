import { useEffect, useRef } from 'react';
import { useReducedMotion } from '@/data/spotify/canvas';

export interface AnimatedHeroGradientProps {
  colors: string[];
  speed?: number;
  className?: string;
}

/**
 * Organic fluid background matching SoundChord's AnimatedHeroGradientCard (mobile)
 * and Apple Music Web's animated hero cards.
 *
 * Renders an organic drifting mesh gradient with multiple smooth radial color blobs,
 * subtle domain warping, and automatic throttling:
 * - Suspends render loop when element is off-screen (via IntersectionObserver)
 * - Freezes animation if prefers-reduced-motion is enabled
 * - Uses hardware-accelerated 2D canvas with DPR scaling
 */
export function AnimatedHeroGradient({
  colors,
  speed = 1.0,
  className = '',
}: AnimatedHeroGradientProps) {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const isReducedMotion = useReducedMotion();
  const isVisibleRef = useRef<boolean>(true);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const ctx = canvas.getContext('2d', { alpha: false });
    if (!ctx) return;

    let animId: number;
    let startTime = performance.now();
    let width = 0;
    let height = 0;

    const handleResize = () => {
      const rect = canvas.getBoundingClientRect();
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = Math.floor(rect.width);
      height = Math.floor(rect.height);

      if (width > 0 && height > 0) {
        canvas.width = Math.floor(width * dpr);
        canvas.height = Math.floor(height * dpr);
        ctx.scale(dpr, dpr);
      }
    };

    handleResize();

    const resizeObserver = new ResizeObserver(() => {
      handleResize();
      if (isReducedMotion) drawFrame(0);
    });
    resizeObserver.observe(canvas);

    const intersectionObserver = new IntersectionObserver(
      ([entry]) => {
        isVisibleRef.current = entry?.isIntersecting ?? false;
        if (isVisibleRef.current && !isReducedMotion) {
          startTime = performance.now();
          cancelAnimationFrame(animId);
          animId = requestAnimationFrame(render);
        }
      },
      { threshold: 0.05 },
    );
    intersectionObserver.observe(canvas);

    const safeColors = colors.length > 0 ? colors : ['#FF2D55', '#FF375F', '#FF6433', '#CC0033'];
    const getColor = (idx: number): string => safeColors[idx % safeColors.length] ?? '#FF2D55';

    const drawFrame = (t: number) => {
      if (width <= 0 || height <= 0) return;

      // Base background
      ctx.fillStyle = getColor(0);
      ctx.fillRect(0, 0, width, height);

      const maxDim = Math.max(width, height);

      // Blob 1: Upper-left / center drifting
      const b1x = width * (0.35 + 0.22 * Math.sin(t * 0.7));
      const b1y = height * (0.32 + 0.22 * Math.cos(t * 0.8));
      const b1r = maxDim * (0.65 + 0.1 * Math.sin(t * 0.5));
      const g1 = ctx.createRadialGradient(b1x, b1y, 0, b1x, b1y, b1r);
      g1.addColorStop(0, getColor(1));
      g1.addColorStop(0.55, hexToRgba(getColor(1), 0.65));
      g1.addColorStop(1, 'transparent');
      ctx.fillStyle = g1;
      ctx.fillRect(0, 0, width, height);

      // Blob 2: Bottom-right breathing
      const b2x = width * (0.68 + 0.2 * Math.cos(t * 0.6));
      const b2y = height * (0.65 + 0.2 * Math.sin(t * 0.85));
      const b2r = maxDim * (0.7 + 0.12 * Math.cos(t * 0.45));
      const g2 = ctx.createRadialGradient(b2x, b2y, 0, b2x, b2y, b2r);
      g2.addColorStop(0, getColor(2));
      g2.addColorStop(0.6, hexToRgba(getColor(2), 0.6));
      g2.addColorStop(1, 'transparent');
      ctx.fillStyle = g2;
      ctx.fillRect(0, 0, width, height);

      // Blob 3: Center-right accent
      const b3x = width * (0.52 + 0.28 * Math.sin(t * 0.5 + 2.1));
      const b3y = height * (0.45 + 0.2 * Math.cos(t * 0.65 + 1.2));
      const b3r = maxDim * (0.58 + 0.1 * Math.sin(t * 0.6));
      const g3 = ctx.createRadialGradient(b3x, b3y, 0, b3x, b3y, b3r);
      g3.addColorStop(0, getColor(3));
      g3.addColorStop(0.5, hexToRgba(getColor(3), 0.5));
      g3.addColorStop(1, 'transparent');
      ctx.fillStyle = g3;
      ctx.fillRect(0, 0, width, height);

      // Blob 4: Bottom-left warm glow
      if (safeColors.length > 4) {
        const b4x = width * (0.22 + 0.25 * Math.cos(t * 0.4 + 3.0));
        const b4y = height * (0.78 + 0.15 * Math.sin(t * 0.5 + 2.0));
        const b4r = maxDim * (0.52 + 0.08 * Math.cos(t * 0.7));
        const g4 = ctx.createRadialGradient(b4x, b4y, 0, b4x, b4y, b4r);
        g4.addColorStop(0, getColor(4));
        g4.addColorStop(0.5, hexToRgba(getColor(4), 0.45));
        g4.addColorStop(1, 'transparent');
        ctx.fillStyle = g4;
        ctx.fillRect(0, 0, width, height);
      }
    };

    if (isReducedMotion) {
      drawFrame(0);
      return () => {
        resizeObserver.disconnect();
        intersectionObserver.disconnect();
      };
    }

    const render = (time: number) => {
      if (!isVisibleRef.current) return;
      const elapsed = (time - startTime) * 0.0007 * speed;
      drawFrame(elapsed);
      animId = requestAnimationFrame(render);
    };

    animId = requestAnimationFrame(render);

    return () => {
      cancelAnimationFrame(animId);
      resizeObserver.disconnect();
      intersectionObserver.disconnect();
    };
  }, [colors, speed, isReducedMotion]);

  return (
    <div className={`absolute inset-0 overflow-hidden ${className}`}>
      <canvas
        ref={canvasRef}
        className="size-full object-cover"
        style={{
          filter: 'blur(30px) saturate(140%)',
          transform: 'scale(1.2)',
          transformOrigin: 'center center',
        }}
      />
      {/* Subtle film grain texture overlay */}
      <div
        className="pointer-events-none absolute inset-0 opacity-[0.14] mix-blend-overlay"
        style={{ backgroundImage: 'var(--background-image-grain)' }}
      />
    </div>
  );
}

function hexToRgba(hex: string, alpha: number): string {
  const clean = hex.replace('#', '');
  if (clean.length === 6) {
    const r = parseInt(clean.slice(0, 2), 16);
    const g = parseInt(clean.slice(2, 4), 16);
    const b = parseInt(clean.slice(4, 6), 16);
    return `rgba(${r}, ${g}, ${b}, ${alpha})`;
  }
  return hex;
}
