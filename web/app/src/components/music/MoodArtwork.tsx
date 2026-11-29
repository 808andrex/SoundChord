import { useEffect, useRef } from 'react';
import { useReducedMotion } from '@/lib/useReducedMotion';

export type MoodKind = 'energy' | 'relax' | 'focus' | 'chill' | 'feel_good';

export interface MoodArtStyle {
  background: string;
  stroke: string;
  periodMs: number;
  eyebrowColor: string;
}

export const MOOD_STYLES: Record<MoodKind, MoodArtStyle> = {
  energy: {
    background: '#1EBD38',
    stroke: '#E2F6A2',
    periodMs: 3000,
    eyebrowColor: '#E8FF9C',
  },
  relax: {
    background: '#31AFF3',
    stroke: '#B4E9FF',
    periodMs: 5600,
    eyebrowColor: '#D6F3FF',
  },
  focus: {
    background: '#F28400',
    stroke: '#FFD6A4',
    periodMs: 3600,
    eyebrowColor: '#FFE2B8',
  },
  chill: {
    background: '#138A86',
    stroke: '#A6F0E6',
    periodMs: 5000,
    eyebrowColor: '#C6F7E6',
  },
  feel_good: {
    background: '#F2A900',
    stroke: '#FFE8A0',
    periodMs: 4000,
    eyebrowColor: '#FFF27A',
  },
};

/**
 * Draws the outline animated emblems identical to SoundChord mobile:
 * - Energy: lightning bolt with pulsing strobe echo
 * - Relax: three balancing stones swaying softly
 * - Focus: contracting concentric rings
 * - Chill: sinusoidal waves flowing
 * - Feel Good: twisting breathing star
 */
export function MoodArt({ mood, className = '' }: { mood: MoodKind; className?: string }) {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const isReduced = useReducedMotion();
  const isVisibleRef = useRef<boolean>(true);
  const style = MOOD_STYLES[mood] ?? MOOD_STYLES.energy;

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
    const ro = new ResizeObserver(() => {
      handleResize();
      if (isReduced) draw(0);
    });
    ro.observe(canvas);

    const io = new IntersectionObserver(([entry]) => {
      isVisibleRef.current = entry?.isIntersecting ?? false;
      if (isVisibleRef.current && !isReduced) {
        cancelAnimationFrame(animId);
        animId = requestAnimationFrame(render);
      }
    });
    io.observe(canvas);

    const draw = (phase: number) => {
      if (width <= 0 || height <= 0) return;

      // Solid background
      ctx.fillStyle = style.background;
      ctx.fillRect(0, 0, width, height);

      const side = Math.min(width * 0.84, height * 0.62);
      const left = (width - side) / 2;
      const top = height * 0.12;

      const fx = (f: number) => left + side * f;
      const fy = (f: number) => top + side * f;

      ctx.save();
      ctx.lineWidth = Math.max(2.4, side * 0.038);
      ctx.lineCap = 'round';
      ctx.lineJoin = 'round';
      ctx.strokeStyle = style.stroke;

      if (mood === 'energy') {
        const boltPoints: [number, number][] = [
          [0.486, 0.123],
          [0.886, 0.123],
          [0.532, 0.509],
          [0.877, 0.509],
          [0.114, 0.895],
          [0.409, 0.614],
          [0.105, 0.614],
        ];

        const drawBoltAt = (dx: number, alpha: number) => {
          ctx.beginPath();
          boltPoints.forEach(([px, py], i) => {
            const x = fx(px) + dx;
            const y = fy(py);
            if (i === 0) ctx.moveTo(x, y);
            else ctx.lineTo(x, y);
          });
          ctx.closePath();
          ctx.save();
          ctx.globalAlpha = alpha;
          ctx.stroke();
          ctx.restore();
        };

        // Flicker strobe echo
        const t = (phase - 0.28) / 0.26;
        const flash = t >= 0 && t <= 1 ? Math.sin(Math.PI * t) : 0;
        if (flash > 0) {
          drawBoltAt(side * 0.07 * flash, 0.55 * flash);
          drawBoltAt(-side * 0.05 * flash, 0.35 * flash);
        }
        drawBoltAt(0, 1.0);
      } else if (mood === 'relax') {
        const stones = [
          { cy: 0.22, w: 0.44, h: 0.18 },
          { cy: 0.45, w: 0.68, h: 0.28 },
          { cy: 0.72, w: 0.84, h: 0.36 },
        ];
        stones.forEach((stone, i) => {
          const sway = Math.sin(2 * Math.PI * (phase + i * 0.22));
          const cx = fx(0.5 + 0.015 * sway);
          const cy = fy(stone.cy);
          ctx.save();
          ctx.translate(cx, cy);
          ctx.rotate((4 * sway * Math.PI) / 180);
          ctx.beginPath();
          ctx.ellipse(0, 0, (side * stone.w) / 2, (side * stone.h) / 2, 0, 0, Math.PI * 2);
          ctx.stroke();
          ctx.restore();
        });
      } else if (mood === 'focus') {
        const edgeFade = (share: number) => {
          if (share > 0.85) return (1 - share) / 0.15;
          if (share < 0.15) return share / 0.15;
          return 1.0;
        };
        const cx = fx(0.5);
        const cy = fy(0.5);
        for (let i = 0; i < 4; i++) {
          const share = (i + 1 - phase) / 4;
          const radius = side * 0.5 * share;
          if (radius > 0) {
            ctx.save();
            ctx.globalAlpha = edgeFade(share);
            ctx.beginPath();
            ctx.arc(cx, cy, radius, 0, Math.PI * 2);
            ctx.stroke();
            ctx.restore();
          }
        }
      } else if (mood === 'chill') {
        const rows = [0.34, 0.5, 0.66];
        rows.forEach((rowY, rowIdx) => {
          ctx.beginPath();
          for (let k = 0; k <= 80; k++) {
            const u = k / 80;
            const py = rowY + 0.05 * Math.sin(2 * Math.PI * (u / 0.33 - phase - rowIdx * 0.15));
            const x = fx(u);
            const y = fy(py);
            if (k === 0) ctx.moveTo(x, y);
            else ctx.lineTo(x, y);
          }
          ctx.stroke();
        });
      } else {
        // feel_good: 4-pointed star
        const cx = fx(0.5);
        const cy = fy(0.5);
        const pulse = 0.9 + 0.1 * (0.5 + 0.5 * Math.cos(2 * Math.PI * phase));
        const rot = (8 * Math.sin(2 * Math.PI * phase) * Math.PI) / 180;

        ctx.save();
        ctx.translate(cx, cy);
        ctx.rotate(rot);
        ctx.scale(pulse, pulse);

        ctx.beginPath();
        const r = side * 0.44;
        ctx.moveTo(0, -r);
        ctx.quadraticCurveTo(r * 0.12, -r * 0.12, r, 0);
        ctx.quadraticCurveTo(r * 0.12, r * 0.12, 0, r);
        ctx.quadraticCurveTo(-r * 0.12, r * 0.12, -r, 0);
        ctx.quadraticCurveTo(-r * 0.12, -r * 0.12, 0, -r);
        ctx.closePath();
        ctx.stroke();
        ctx.restore();
      }

      ctx.restore();
    };

    const render = (time: number) => {
      if (!isVisibleRef.current) return;
      const phase = (time % style.periodMs) / style.periodMs;
      draw(phase);
      animId = requestAnimationFrame(render);
    };

    if (!isReduced) {
      animId = requestAnimationFrame(render);
    } else {
      draw(0);
    }

    return () => {
      cancelAnimationFrame(animId);
      ro.disconnect();
      io.disconnect();
    };
  }, [mood, isReduced, style]);

  return <canvas ref={canvasRef} className={`size-full ${className}`} />;
}
