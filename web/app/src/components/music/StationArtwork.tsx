import { useEffect, useRef } from 'react';
import { useReducedMotion } from '@/lib/useReducedMotion';

const STATION_PERIOD_MS = 9000;

const PersonalLayers = [
  { rest: 1.0, deep: '#FE5E83', light: '#FA6196' },
  { rest: 0.66, deep: '#FE5065', light: '#FC657C' },
  { rest: 0.43, deep: '#FB594C', light: '#FC776D' },
  { rest: 0.21, deep: '#FB6729', light: '#F98A48' },
];

/**
 * The personal station: nested chevron arrows pointing right, warm orange in the middle out to pink.
 * Tips drift smoothly in and out of step matching SoundChord Android/Desktop PersonalStationArt.
 */
export function PersonalStationArt({ className = '' }: { className?: string }) {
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

      // Base background horizontal gradient
      const bgGrad = ctx.createLinearGradient(0, 0, width, 0);
      bgGrad.addColorStop(0, '#F7334F');
      bgGrad.addColorStop(0.38, '#FA6094');
      bgGrad.addColorStop(0.75, '#F02A4A');
      bgGrad.addColorStop(1, '#EE213D');
      ctx.fillStyle = bgGrad;
      ctx.fillRect(0, 0, width, height);

      // Chevrons
      PersonalLayers.forEach((layer, index) => {
        const wave = Math.sin(2 * Math.PI * (phase + index * 0.19));
        const tip = index === 0 ? layer.rest : layer.rest + 0.07 * wave;

        const layerGrad = ctx.createLinearGradient(0, 0, width * layer.rest, 0);
        layerGrad.addColorStop(0, layer.deep);
        layerGrad.addColorStop(1, layer.light);

        ctx.beginPath();
        ctx.moveTo(0, 0);
        ctx.lineTo(width * tip, height / 2);
        ctx.lineTo(0, height);
        ctx.closePath();

        ctx.fillStyle = layerGrad;
        ctx.fill();
      });
    };

    const render = (time: number) => {
      if (!isVisibleRef.current) return;
      const phase = (time % STATION_PERIOD_MS) / STATION_PERIOD_MS;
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
  }, [isReduced]);

  return <canvas ref={canvasRef} className={`size-full ${className}`} />;
}

const DiscoveryTopColors = ['#3A2496', '#2F4FB0', '#3B30A0', '#2E7FB8', '#27988A', '#3C8DA8'];
const DiscoveryBottomColors = ['#3A2496', '#333EA4', '#2F62B6', '#288B99', '#3477BA', '#42A296'];
const DiscoveryEdges = [0, 0.24, 0.44, 0.62, 0.78, 0.91, 1.02];

/**
 * The discovery station: a violet arrow across the card with a fan of blue,
 * indigo and teal shards opening around its tip, which sweep slowly to and fro.
 */
export function DiscoveryStationArt({ className = '' }: { className?: string }) {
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

      // Base background gradient: 0xFF2A869F -> 0xFF3477BA
      const bgGrad = ctx.createLinearGradient(0, 0, width, height);
      bgGrad.addColorStop(0, '#2A869F');
      bgGrad.addColorStop(1, '#3477BA');
      ctx.fillStyle = bgGrad;
      ctx.fillRect(0, 0, width, height);

      const apexX = width;
      const apexY = height / 2;

      // Shards fan function
      const drawFan = (edgeY: number, colors: string[], offset: number) => {
        let previous = DiscoveryEdges[0] ?? 0;
        for (let i = 1; i < DiscoveryEdges.length; i++) {
          const rest = DiscoveryEdges[i] ?? 0;
          const wave = Math.sin(2 * Math.PI * (phase + offset + i * 0.11));
          const edge = i === DiscoveryEdges.length - 1 ? rest : rest + 0.06 * wave;

          const midX = (width * (previous + edge)) / 2;
          const baseColor = colors[(i - 1) % colors.length] ?? '#3A2496';

          const shardGrad = ctx.createLinearGradient(apexX, apexY, midX, edgeY);
          shardGrad.addColorStop(0, '#E8F2FF');
          shardGrad.addColorStop(1, baseColor);

          ctx.beginPath();
          ctx.moveTo(apexX, apexY);
          ctx.lineTo(width * previous, edgeY);
          ctx.lineTo(width * edge, edgeY);
          ctx.closePath();

          ctx.fillStyle = shardGrad;
          ctx.fill();

          previous = edge;
        }
      };

      drawFan(0, DiscoveryTopColors, 0);
      drawFan(height, DiscoveryBottomColors, 0.5);

      // Main arrow
      const arrowGrad = ctx.createLinearGradient(0, 0, width, 0);
      arrowGrad.addColorStop(0, '#502798');
      arrowGrad.addColorStop(0.55, '#421C88');
      arrowGrad.addColorStop(1, '#4A2292');

      ctx.beginPath();
      ctx.moveTo(0, 0);
      ctx.lineTo(width, height / 2);
      ctx.lineTo(0, height);
      ctx.closePath();
      ctx.fillStyle = arrowGrad;
      ctx.fill();

      // Inner breathing arrow
      const innerWave = Math.sin(2 * Math.PI * (phase + 0.25));
      const inner = 0.08 + 0.04 * innerWave;

      ctx.beginPath();
      ctx.moveTo(0, height * inner);
      ctx.lineTo(width * (0.9 - inner), height / 2);
      ctx.lineTo(0, height * (1 - inner));
      ctx.closePath();

      ctx.fillStyle = 'rgba(60, 25, 129, 0.35)';
      ctx.fill();
    };

    const render = (time: number) => {
      if (!isVisibleRef.current) return;
      const phase = (time % STATION_PERIOD_MS) / STATION_PERIOD_MS;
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
  }, [isReduced]);

  return <canvas ref={canvasRef} className={`size-full ${className}`} />;
}
