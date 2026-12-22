import { bearing, centroid, destination, distance } from '@turf/turf';
import type { LineString, Polygon, Position } from 'geojson';

/** Adds a two-sided arrow head at the end of a line, returned as a separate line string. */
export function arrowHead(line: LineString, headLengthM = 0, angleDeg = 25): LineString | null {
  const coords = line.coordinates;
  if (coords.length < 2) return null;
  const tip = coords[coords.length - 1];
  const prev = coords[coords.length - 2];
  const segmentM = distance(prev, tip, { units: 'kilometers' }) * 1000;
  const size = headLengthM > 0 ? headLengthM : Math.max(5, segmentM * 0.25);
  const back = bearing(tip, prev);
  const left = destination(tip, size / 1000, back - angleDeg, { units: 'kilometers' }).geometry.coordinates;
  const right = destination(tip, size / 1000, back + angleDeg, { units: 'kilometers' }).geometry.coordinates;
  return { type: 'LineString', coordinates: [left, tip, right] };
}

/** Circle parameters kept with a drawing so the original intent (centre + radius) survives. */
export function circleParameters(polygon: Polygon): { center: Position; radiusM: number } {
  const c = centroid({ type: 'Feature', properties: {}, geometry: polygon }).geometry.coordinates;
  const ring = polygon.coordinates[0];
  const radiusM =
    ring.reduce((sum, p) => sum + distance(c, p, { units: 'kilometers' }) * 1000, 0) / Math.max(1, ring.length);
  return { center: c, radiusM: Math.round(radiusM * 10) / 10 };
}
