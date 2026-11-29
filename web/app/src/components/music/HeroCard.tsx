import { type ReactNode } from 'react';
import { PrefetchLink } from '@/components/PrefetchLink';
import { LogoMark } from '@/components/icons/LogoMark';
import { PlayIcon } from '@/components/icons/Transport';

export interface HeroCardProps {
  eyebrow: string;
  eyebrowColor?: string;
  title: string | ReactNode;
  subtitle?: string | ReactNode;
  badge?: ReactNode;
  background: ReactNode;
  centerContent?: ReactNode;
  to?: string | null;
  onClick?: () => void;
  onPlay?: (e: React.MouseEvent) => void;
  playAriaLabel?: string;
  hasBottomScrim?: boolean;
}

export function HeroCard({
  eyebrow,
  eyebrowColor,
  title,
  subtitle,
  badge,
  background,
  centerContent,
  to,
  onClick,
  onPlay,
  playAriaLabel,
  hasBottomScrim = true,
}: HeroCardProps) {
  const cardContent = (
    <div className="group/hero relative flex aspect-[3/4] w-full min-w-0 flex-col justify-between overflow-hidden rounded-[22px] bg-quinary shadow-md transition-all duration-300 ease-out select-none hover:shadow-xl hover:brightness-[1.03]">
      {/* Background layer: Generative canvas or image */}
      <div className="absolute inset-0 z-0 overflow-hidden">{background}</div>

      {/* Legibility bottom scrim matching Apple Music & SoundChord mobile (only for cover art / photos) */}
      {hasBottomScrim && (
        <div
          className="pointer-events-none absolute inset-0 z-1"
          style={{
            background:
              'linear-gradient(to top, rgba(0,0,0,0.88) 0%, rgba(0,0,0,0.52) 36%, rgba(0,0,0,0.12) 68%, transparent 100%)',
          }}
        />
      )}

      {/* Top row: SoundChord white waveform logo or custom badge in top-right */}
      <div className="relative z-10 flex w-full items-center justify-end p-4 sm:p-5">
        {badge ?? (
          <div className="flex items-center justify-center drop-shadow-[0_2px_8px_rgba(0,0,0,0.4)]">
            <LogoMark size={24} className="text-white drop-shadow" />
          </div>
        )}
      </div>

      {/* Center artwork / graphic layer */}
      {centerContent && (
        <div className="relative z-10 flex flex-1 items-center justify-center px-4">
          {centerContent}
        </div>
      )}

      {/* Bottom text block in sentence case matching SoundChord Mobile TopPicksShelf.kt */}
      <div className="relative z-10 flex w-full items-end justify-between gap-3 p-4.5 sm:p-5">
        <div className="min-w-0 flex-1">
          <p
            className="truncate text-[12px] font-semibold tracking-normal"
            style={{ color: eyebrowColor || 'rgba(255, 255, 255, 0.82)' }}
          >
            {eyebrow}
          </p>
          <div className="mt-0.5 line-clamp-2 text-[19px] font-bold leading-[1.2] text-white drop-shadow-sm sm:text-[21px]">
            {title}
          </div>
          {subtitle && (
            <p className="mt-1 line-clamp-1 text-[12.5px] font-normal leading-normal text-white/85 sm:text-[13px]">
              {subtitle}
            </p>
          )}
        </div>

        {/* Floating Quick play button */}
        {onPlay && (
          <button
            type="button"
            aria-label={playAriaLabel || 'Reproducir'}
            onClick={(e) => {
              e.preventDefault();
              e.stopPropagation();
              onPlay(e);
            }}
            className="grid size-11 flex-none place-items-center rounded-full bg-white text-black shadow-lg shadow-black/40 transition-[opacity,transform] duration-200 ease-out hover:scale-108 active:scale-95 group-hover/hero:opacity-100 lg:opacity-0 focus-visible:opacity-100"
          >
            <PlayIcon size={20} className="ml-0.5" />
          </button>
        )}
      </div>
    </div>
  );

  if (to) {
    return (
      <PrefetchLink
        to={to}
        className="block w-full focus:outline-none focus-visible:ring-2 focus-visible:ring-white/80 rounded-[22px]"
      >
        {cardContent}
      </PrefetchLink>
    );
  }

  return (
    <div
      role={onClick ? 'button' : undefined}
      tabIndex={onClick ? 0 : undefined}
      onClick={onClick}
      onKeyDown={(e) => {
        if (onClick && (e.key === 'Enter' || e.key === ' ')) {
          e.preventDefault();
          onClick();
        }
      }}
      className={
        onClick
          ? 'cursor-pointer focus:outline-none focus-visible:ring-2 focus-visible:ring-white/80 rounded-[22px]'
          : undefined
      }
    >
      {cardContent}
    </div>
  );
}
