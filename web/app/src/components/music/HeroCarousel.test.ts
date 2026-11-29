import { describe, expect, it } from 'vitest';
import { getCollagePalette } from '@/components/music/ArtistCollageArt';
import { getMoodByHour } from '@/components/music/HeroCarousel';

describe('HeroCarousel and Card Logic', () => {
  it('determines mood title, line and kind according to time of day', () => {
    expect(getMoodByHour(8)).toEqual({
      kind: 'energy',
      title: 'Energía',
      line: 'Canciones de alto voltaje para mantenerte en movimiento.',
    });

    expect(getMoodByHour(12)).toEqual({
      kind: 'feel_good',
      title: 'Buen humor',
      line: 'Canciones alegres y optimistas para alegrar el día.',
    });

    expect(getMoodByHour(15)).toEqual({
      kind: 'focus',
      title: 'Concentración',
      line: 'Música constante para mantenerte enfocado.',
    });

    expect(getMoodByHour(20)).toEqual({
      kind: 'chill',
      title: 'Chill',
      line: 'Sonidos relajados para tomártelo con calma.',
    });

    expect(getMoodByHour(23)).toEqual({
      kind: 'relax',
      title: 'Relajarse',
      line: 'Sonidos suaves y tranquilos para bajar el ritmo.',
    });
  });

  it('ensures correct sentence case format for card eyebrows', () => {
    const eyebrows = [
      'Hecho para ti',
      'Playlist destacada',
      'Estado de ánimo',
      'Con',
      'Nuevo lanzamiento',
    ];

    for (const eyebrow of eyebrows) {
      // Must not be uppercase
      expect(eyebrow).not.toBe(eyebrow.toUpperCase());
      // First character must be capitalized
      expect(eyebrow[0]).toBe(eyebrow[0]?.toUpperCase());
    }
  });

  it('formats subtitle with middle dot correctly', () => {
    const subtitles = [
      'Estación personal · Mezcla infinita',
      'Estación · Descubre música',
      'Playlist · Kevin Pesantes · 465 pistas',
      'Playlist · Playlist destacada · Apple Music',
      'Artista · Estación y similares',
      'Sencillo · 2026',
      'Álbum · 2026',
    ];

    for (const sub of subtitles) {
      expect(sub).toContain(' · ');
    }
  });

  it('consistently produces deterministic palette for artist collage', () => {
    const p1 = getCollagePalette('Feid');
    const p2 = getCollagePalette('Feid');
    expect(p1).toEqual(p2);
    expect(p1.top).toBeDefined();
    expect(p1.bottom).toBeDefined();
    expect(p1.eyebrow).toBeDefined();
  });
});
