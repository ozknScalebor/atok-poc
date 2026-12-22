import { describe, expect, it } from 'vitest';
import { circle } from '@turf/turf';
import type { Polygon } from 'geojson';
import { arrowHead, circleParameters } from './shapes';

describe('shapes', () => {
  it('builds an arrow head whose middle point is the line end', () => {
    const head = arrowHead({ type: 'LineString', coordinates: [[32.0, 39.0], [32.01, 39.0]] })!;
    expect(head.coordinates).toHaveLength(3);
    expect(head.coordinates[1]).toEqual([32.01, 39.0]);
    // both barbs point back to the west of the tip
    expect(head.coordinates[0][0]).toBeLessThan(32.01);
    expect(head.coordinates[2][0]).toBeLessThan(32.01);
  });

  it('returns null for a single-point line', () => {
    expect(arrowHead({ type: 'LineString', coordinates: [[0, 0]] })).toBeNull();
  });

  it('recovers centre and radius from a circle polygon', () => {
    const poly = circle([32.85, 39.92], 0.5, { units: 'kilometers', steps: 64 }).geometry as Polygon;
    const p = circleParameters(poly);
    expect(p.radiusM).toBeGreaterThan(490);
    expect(p.radiusM).toBeLessThan(510);
    expect(p.center[0]).toBeCloseTo(32.85, 3);
  });
});
