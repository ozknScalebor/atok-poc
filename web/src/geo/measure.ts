import { area as turfArea, length as turfLength, polygonToLine } from '@turf/turf';
import type { Feature, Geometry, LineString, MultiLineString, Polygon } from 'geojson';

export const LENGTH_UNITS = ['m', 'km', 'mi', 'nmi'] as const;
export const AREA_UNITS = ['m2', 'km2', 'ha', 'donum'] as const;
export type LengthUnit = (typeof LENGTH_UNITS)[number];
export type AreaUnit = (typeof AREA_UNITS)[number];

const METRES_PER: Record<LengthUnit, number> = { m: 1, km: 1000, mi: 1609.344, nmi: 1852 };
/** 1 dönüm (decare, the metric "yeni dönüm" used in Türkiye) = 1,000 m². */
const SQUARE_METRES_PER: Record<AreaUnit, number> = { m2: 1, km2: 1_000_000, ha: 10_000, donum: 1000 };

export function convertLength(metres: number, unit: LengthUnit): number {
  return metres / METRES_PER[unit];
}

export function convertArea(squareMetres: number, unit: AreaUnit): number {
  return squareMetres / SQUARE_METRES_PER[unit];
}

function digitsFor(value: number): number {
  if (value >= 1000) return 0;
  if (value >= 10) return 1;
  return 3;
}

export function formatLength(metres: number, unit: LengthUnit, locale = 'en'): string {
  const v = convertLength(metres, unit);
  return `${v.toLocaleString(locale, { maximumFractionDigits: digitsFor(v) })} ${unit}`;
}

export function formatArea(squareMetres: number, unit: AreaUnit, locale = 'en'): string {
  const v = convertArea(squareMetres, unit);
  const label = unit === 'm2' ? 'm²' : unit === 'km2' ? 'km²' : unit;
  return `${v.toLocaleString(locale, { maximumFractionDigits: digitsFor(v) })} ${label}`;
}

export interface Measurement {
  lengthM?: number;
  areaM2?: number;
  perimeterM?: number;
}

/** Geodesic length or area (turf works on the WGS84 sphere approximation, good for field use). */
export function measure(geometry: Geometry): Measurement {
  const feature: Feature<Geometry> = { type: 'Feature', properties: {}, geometry };
  if (geometry.type === 'LineString' || geometry.type === 'MultiLineString') {
    return { lengthM: turfLength(feature as Feature<LineString | MultiLineString>, { units: 'kilometers' }) * 1000 };
  }
  if (geometry.type === 'Polygon' || geometry.type === 'MultiPolygon') {
    const ring = polygonToLine(feature as Feature<Polygon>);
    return {
      areaM2: turfArea(feature),
      perimeterM: turfLength(ring as Feature<LineString | MultiLineString>, { units: 'kilometers' }) * 1000,
    };
  }
  return {};
}
