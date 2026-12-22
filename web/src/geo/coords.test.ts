import { describe, expect, it } from 'vitest';
import { formatCoordinate, formatDMS, parseCoordinate, toMgrs, toTurefTm, toUtm } from './coords';

// Kızılay, Ankara
const LAT = 39.92077;
const LON = 32.85411;

describe('coordinate formats', () => {
  it('formats degrees, minutes, seconds with hemispheres', () => {
    expect(formatDMS(LAT, LON)).toBe('39°55′14.8″N 32°51′14.8″E');
    expect(formatDMS(-33.5, -70.25)).toBe('33°30′00.0″S 70°15′00.0″W');
  });

  it('projects to UTM zone 36N', () => {
    const u = toUtm(LAT, LON);
    expect(u.zone).toBe(36);
    expect(u.hemisphere).toBe('N');
    expect(u.epsg).toBe(32636);
    // reference values from the Snyder transverse Mercator series (independent of proj4)
    expect(u.easting).toBeCloseTo(487_532.49, 1);
    expect(u.northing).toBeCloseTo(4_418_973.71, 1);
  });

  it('chooses the TUREF TM 3° zone by central meridian', () => {
    const t = toTurefTm(LAT, LON);
    expect(t.zone).toBe(33);
    expect(t.epsg).toBe(5255);
    expect(t.easting).toBeGreaterThan(400_000);
    expect(t.easting).toBeLessThan(500_000);
    expect(toTurefTm(41.0, 28.98).epsg).toBe(5254);
    expect(toTurefTm(39.9, 44.0).epsg).toBe(5259);
  });

  it('writes MGRS in readable groups and reads it back', () => {
    const ref = toMgrs(LAT, LON);
    expect(ref).toMatch(/^36S [A-Z]{2} \d{5} \d{5}$/);
    const back = parseCoordinate(ref)!;
    expect(back[0]).toBeCloseTo(LON, 3);
    expect(back[1]).toBeCloseTo(LAT, 3);
  });

  it('parses decimal latitude, longitude as [lon, lat]', () => {
    expect(parseCoordinate('39.92, 32.85')).toEqual([32.85, 39.92]);
    expect(parseCoordinate('95, 32')).toBeNull();
    expect(parseCoordinate('not a place')).toBeNull();
  });

  it('formats every supported system', () => {
    expect(formatCoordinate(LAT, LON, 'WGS84_DD')).toBe('39.920770, 32.854110');
    expect(formatCoordinate(LAT, LON, 'UTM')).toMatch(/^36N \d+E \d+N$/);
    expect(formatCoordinate(LAT, LON, 'TUREF_TM')).toMatch(/^EPSG:5255 /);
  });
});
