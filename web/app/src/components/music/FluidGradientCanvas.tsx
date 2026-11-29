import { useEffect, useRef } from 'react';
import { useReducedMotion } from '@/lib/useReducedMotion';

export const FavoritesMixFluidPalette = [
  '#5B1FD1',
  '#8E2DE2',
  '#B65CFF',
  '#3A1C71',
  '#D27BFF',
];

export const NewMusicMixFluidPalette = [
  '#FF0055',
  '#F00035',
  '#FF696F',
  '#FF9B91',
  '#FFB0B8',
];

interface FluidGradientCanvasProps {
  colors: string[];
  speed?: number;
  className?: string;
}

/**
 * Organic fluid background matching SoundChord's AnimatedHeroGradientCard.kt
 * Renders smooth moving color blobs via 2D Canvas with DPR scaling and motion pauses.
 */
export function FluidGradientCanvas({
  colors,
  speed = 1.0,
  className = '',
}: FluidGradientCanvasProps) {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const isReduced = useReducedMotion();
  const isVisibleRef = useRef<boolean>(true);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const ctx = canvas.getContext('2d', { alpha: false });
    if (!ctx) return;

    let animId: number;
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
      if (isReduced) drawFrame(0);
    });
    resizeObserver.observe(canvas);

    const intersectionObserver = new IntersectionObserver(([entry]) => {
      isVisibleRef.current = entry?.isIntersecting ?? false;
      if (isVisibleRef.current && !isReduced) {
        cancelAnimationFrame(animId);
        animId = requestAnimationFrame(render);
      }
    });
    intersectionObserver.observe(canvas);

    const safeColors = colors.length > 0 ? colors : ['#8E2DE2', '#5B1FD1', '#B65CFF', '#3A1C71'];
    const getColor = (idx: number): string => safeColors[idx % safeColors.length] ?? '#8E2DE2';

    const drawFrame = (t: number) => {
      if (width <= 0 || height <= 0) return;

      // Base background fill
      ctx.fillStyle = getColor(0);
      ctx.fillRect(0, 0, width, height);

      const maxDim = Math.max(width, height);

      // Blob 1: Upper-left / center drifting
      const b1x = width * (0.35 + 0.22 * Math.sin(t * 0.7));
      const b1y = height * (0.32 + 0.22 * Math.cos(t * 0.8));
      const b1r = maxDim * (0.65 + 0.1 * Math.sin(t * 0.5));
      const g1 = ctx.createRadialGradient(b1x, b1y, 0, b1x, b1y, b1r);
      g1.addColorStop(0, getColor(1));
      g1.addColorStop(0.55, getColor(1) + 'A6'); // 65% alpha
      g1.addColorStop(1, 'transparent');
      ctx.fillStyle = g1;
      ctx.fillRect(0, 0, width, height);

      // Blob 2: Bottom-right breathing
      const b2x = width * (0.68 + 0.2 * Math.cos(t * 0.6));
      const b2y = height * (0.65 + 0.2 * Math.sin(t * 0.85));
      const b2r = maxDim * (0.6 + 0.12 * Math.cos(t * 0.7));
      const g2 = ctx.createRadialGradient(b2x, b2y, 0, b2x, b2y, b2r);
      g2.addColorStop(0, getColor(2));
      g2.addColorStop(0.6, getColor(2) + '8C');
      g2.addColorStop(1, 'transparent');
      ctx.fillStyle = g2;
      ctx.fillRect(0, 0, width, height);

      // Blob 3: Top-right accent
      const b3x = width * (0.8 + 0.15 * Math.sin(t * 0.9));
      const b3y = height * (0.2 + 0.15 * Math.cos(t * 0.75));
      const b3r = maxDim * 0.5;
      const g3 = ctx.createRadialGradient(b3x, b3y, 0, b3x, b3y, b3r);
      g3.addColorStop(0, getColor(3));
      g3.addColorStop(0.5, getColor(3) + '66');
      g3.addColorStop(1, 'transparent');
      ctx.fillStyle = g3;
      ctx.fillRect(0, 0, width, height);
    };

    const render = (time: number) => {
      if (!isVisibleRef.current) return;
      const t = (time * 0.00085 * speed);
      drawFrame(t);
      animId = requestAnimationFrame(render);
    };

    if (!isReduced) {
      animId = requestAnimationFrame(render);
    } else {
      drawFrame(0);
    }

    return () => {
      cancelAnimationFrame(animId);
      resizeObserver.disconnect();
      intersectionObserver.disconnect();
    };
  }, [colors, speed, isReduced]);

  return <canvas ref={canvasRef} className={`size-full ${className}`} />;
}
