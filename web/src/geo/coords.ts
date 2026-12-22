import proj4 from 'proj4';
import { forward as mgrsForward, toPoint as mgrsToPoint } from 'mgrs';

/** Coordinate systems the console can show (EK: ITRF96, WGS84, MGRS, UTM). */
export const COORDINATE_FORMATS = ['WGS84_DD', 'WGS84_DMS', 'UTM', 'MGRS', 'TUREF_TM'] as const;
export type CoordinateFormat = (typeof COORDINATE_FORMATS)[number];

export function formatDD(lat: number, lon: number, digits = 6): string {
  return `${lat.toFixed(digits)}, ${lon.toFixed(digits)}`;
}

function dms(value: number, pos: string, neg: string): string {
  const hemi = value >= 0 ? pos : neg;
  const abs = Math.abs(value);
  let deg = Math.floor(abs);
  let min = Math.floor((abs - deg) * 60);
  let sec = Math.round(((abs - deg) * 60 - min) * 60 * 10) / 10;
  if (sec >= 60) {
    sec = 0;
    min += 1;
  }
  if (min >= 60) {
    min = 0;
    deg += 1;
  }
  return `${deg}°${String(min).padStart(2, '0')}′${sec.toFixed(1).padStart(4, '0')}″${hemi}`;
}

export function formatDMS(lat: number, lon: number): string {
  return `${dms(lat, 'N', 'S')} ${dms(lon, 'E', 'W')}`;
}

export interface Projected {
  zone: number | string;
  easting: number;
  northing: number;
  epsg?: number;
}

export function toUtm(lat: number, lon: number): Projected & { hemisphere: 'N' | 'S' } {
  const zone = Math.min(60, Math.floor((lon + 180) / 6) + 1);
  const south = lat < 0;
  const def = `+proj=utm +zone=${zone}${south ? ' +south' : ''} +datum=WGS84 +units=m +no_defs`;
  const [easting, northing] = proj4('EPSG:4326', def, [lon, lat]);
  return { zone, hemisphere: south ? 'S' : 'N', easting, northing, epsg: (south ? 32700 : 32600) + zone };
}

/**
 * TUREF / TM 3-degree zones (ITRF96 based, GRS80), EPSG:5253 (CM 27°E) … EPSG:5259 (CM 45°E).
 * TUREF is aligned with ITRF96; at map precision WGS84 and ITRF96 coordinates are treated as equal
 * (sub-metre difference), so no datum shift is applied.
 */
export function toTurefTm(lat: number, lon: number): Projected {
  const cm = Math.min(45, Math.max(27, Math.round(lon / 3) * 3));
  const def = `+proj=tmerc +lat_0=0 +lon_0=${cm} +k=1 +x_0=500000 +y_0=0 +ellps=GRS80 +towgs84=0,0,0,0,0,0,0 +units=m +no_defs`;
  const [easting, northing] = proj4('EPSG:4326', def, [lon, lat]);
  return { zone: cm, easting, northing, epsg: 5253 + (cm - 27) / 3 };
}

export function toMgrs(lat: number, lon: number, accuracy = 5): string {
  const raw = mgrsForward([lon, lat], accuracy);
  // 35SPD1234567890 -> 35S PD 12345 67890
  const m = /^(\d{1,2}[A-Z])([A-Z]{2})(\d*)$/.exec(raw);
  if (!m) return raw;
  const digits = m[3];
  const half = digits.length / 2;
  return `${m[1]} ${m[2]} ${digits.slice(0, half)} ${digits.slice(half)}`.trim();
}

export function formatCoordinate(lat: number, lon: number, format: CoordinateFormat): string {
  switch (format) {
    case 'WGS84_DD':
      return formatDD(lat, lon);
    case 'WGS84_DMS':
      return formatDMS(lat, lon);
    case 'UTM': {
      const u = toUtm(lat, lon);
      return `${u.zone}${u.hemisphere} ${Math.round(u.easting)}E ${Math.round(u.northing)}N`;
    }
    case 'MGRS':
      return toMgrs(lat, lon);
    case 'TUREF_TM': {
      const t = toTurefTm(lat, lon);
      return `EPSG:${t.epsg} (DOM ${t.zone}°) Y=${t.easting.toFixed(2)} X=${t.northing.toFixed(2)}`;
    }
  }
}

/** Parses "lat, lon" decimal degrees or an MGRS reference. Returns [lon, lat] or null. */
export function parseCoordinate(input: string): [number, number] | null {
  const text = input.trim();
  const dd = /^(-?\d+(?:\.\d+)?)\s*[,;\s]\s*(-?\d+(?:\.\d+)?)$/.exec(text);
  if (dd) {
    const lat = Number(dd[1]);
    const lon = Number(dd[2]);
    if (Math.abs(lat) <= 90 && Math.abs(lon) <= 180) return [lon, lat];
    return null;
  }
  try {
    const compact = text.replace(/\s+/g, '').toUpperCase();
    if (/^\d{1,2}[C-X][A-Z]{2}\d{2,10}$/.test(compact)) {
      const [lon, lat] = mgrsToPoint(compact);
      return [lon, lat];
    }
  } catch {
    /* fall through */
  }
  return null;
}
