import { describe, expect, it } from 'vitest';
import type { Drawing, Position, Task } from '../api/types';
import { drawingCollection, personnelCollection, taskCollection } from './features';

const base: Omit<Drawing, 'id' | 'kind' | 'geometry'> = {
  incidentId: 'TR-2026-EQ-000123', name: 'x', style: {}, sourceParameters: null, shared: true,
  status: 'ACTIVE', version: 1, updatedBy: 'u', updatedAt: '2026-12-22T10:00:00Z',
};

describe('feature builders', () => {
  it('maps positions to points with online flag', () => {
    const p = { id: 'P1', name: 'A', lat: 39, lon: 32, online: true, teamName: 'T' } as Position;
    const fc = personnelCollection([p]);
    expect(fc.features[0].geometry).toEqual({ type: 'Point', coordinates: [32, 39] });
    expect(fc.features[0].properties).toMatchObject({ id: 'P1', online: true });
  });

  it('adds an arrow head for ARROW drawings and skips TEXT and deleted ones', () => {
    const drawings: Drawing[] = [
      { ...base, id: 'a', kind: 'ARROW', geometry: { type: 'LineString', coordinates: [[32, 39], [32.01, 39]] } },
      { ...base, id: 't', kind: 'TEXT', geometry: { type: 'Point', coordinates: [32, 39] } },
      { ...base, id: 'd', kind: 'LINE', status: 'DELETED', geometry: { type: 'LineString', coordinates: [[32, 39], [33, 39]] } },
    ];
    const fc = drawingCollection(drawings);
    expect(fc.features).toHaveLength(2);
    expect(fc.features[1].properties).toMatchObject({ id: 'a', head: true });
  });

  it('only shows tasks that have a location', () => {
    const tasks = [
      { id: '1', lat: 39, lon: 32, title: 'a', status: 'NEW', masterSystem: 'ATOK' },
      { id: '2', lat: null, lon: null, title: 'b', status: 'NEW', masterSystem: 'AYDES' },
    ] as Task[];
    expect(taskCollection(tasks).features).toHaveLength(1);
  });
});
