import type { SVGProps } from 'react';

/**
 * Apple Music Editorial Badge for curated playlists.
 * Follows Liquid Glass and Apple Music styling:
 * Subtle accent glass pill background, Apple Music note glyph, and uppercase label.
 */
export function EditorialBadge({
  label = 'Editorial',
  className = '',
}: {
  label?: string;
  className?: string;
}) {
  return (
    <span
      className={`inline-flex shrink-0 items-center gap-1 rounded-[4px] bg-key/15 px-1.5 py-0.5 text-[10px] font-semibold tracking-wider text-key uppercase leading-none select-none ${className}`}
      title="Apple Music Editorial"
    >
      <svg
        className="size-2.5 shrink-0"
        viewBox="0 0 24 24"
        fill="currentColor"
        aria-hidden="true"
      >
        <path d="M12 3v10.55c-.59-.34-1.27-.55-2-.55-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4V7h4V3h-6z" />
      </svg>
      <span>{label}</span>
    </span>
  );
}
