import { describe, expect, it } from 'vitest';
import { convertArea, convertLength, formatArea, formatLength, measure } from './measure';

describe('units', () => {
  it('converts lengths including nautical miles', () => {
    expect(convertLength(1852, 'nmi')).toBe(1);
    expect(convertLength(1609.344, 'mi')).toBe(1);
    expect(convertLength(2500, 'km')).toBe(2.5);
  });

  it('converts areas including dönüm (1,000 m²)', () => {
    expect(convertArea(1000, 'donum')).toBe(1);
    expect(convertArea(10_000, 'ha')).toBe(1);
    expect(convertArea(2_000_000, 'km2')).toBe(2);
  });

  it('formats with the unit label', () => {
    expect(formatLength(1234.5, 'km')).toBe('1.235 km');
    expect(formatArea(25_000, 'donum')).toBe('25 donum');
    expect(formatArea(500, 'm2')).toBe('500 m²');
  });
});

describe('measure', () => {
  it('measures a line along the equator', () => {
    const m = measure({ type: 'LineString', coordinates: [[0, 0], [1, 0]] });
    expect(m.lengthM! / 1000).toBeCloseTo(111.2, 0);
  });

  it('measures area and perimeter of a ~1 km square', () => {
    const d = 0.009; // ≈ 1 km at the equator
    const m = measure({ type: 'Polygon', coordinates: [[[0, 0], [d, 0], [d, d], [0, d], [0, 0]]] });
    expect(m.areaM2! / 1_000_000).toBeCloseTo(1.0, 1);
    expect(m.perimeterM! / 1000).toBeCloseTo(4.0, 1);
  });

  it('returns nothing for points', () => {
    expect(measure({ type: 'Point', coordinates: [0, 0] })).toEqual({});
  });
});
