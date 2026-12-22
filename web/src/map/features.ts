import type { Feature, FeatureCollection, Geometry, LineString } from 'geojson';
import type { Drawing, Geofence, Position, Task } from '../api/types';
import { arrowHead } from '../geo/shapes';

export const EMPTY: FeatureCollection = { type: 'FeatureCollection', features: [] };

export function personnelCollection(positions: Iterable<Position>): FeatureCollection {
  const features: Feature[] = [];
  for (const p of positions) {
    features.push({
      type: 'Feature',
      id: p.id,
      geometry: { type: 'Point', coordinates: [p.lon, p.lat] },
      properties: { id: p.id, name: p.name, online: p.online, team: p.teamName ?? '' },
    });
  }
  return { type: 'FeatureCollection', features };
}

/** Drawings plus generated arrow heads. TEXT drawings are rendered as HTML labels instead. */
export function drawingCollection(drawings: Iterable<Drawing>): FeatureCollection {
  const features: Feature[] = [];
  for (const d of drawings) {
    if (d.kind === 'TEXT' || d.status === 'DELETED') continue;
    const props = {
      id: d.id,
      name: d.name,
      kind: d.kind,
      strokeColor: (d.style?.strokeColor as string) ?? '#d62828',
      strokeWidth: Number(d.style?.strokeWidth ?? 3),
      fillColor: (d.style?.fillColor as string) ?? '#d62828',
      fillOpacity: Number(d.style?.fillOpacity ?? 0.2),
    };
    features.push({ type: 'Feature', geometry: d.geometry as Geometry, properties: props });
    if (d.kind === 'ARROW' && d.geometry.type === 'LineString') {
      const head = arrowHead(d.geometry as LineString);
      if (head) features.push({ type: 'Feature', geometry: head, properties: { ...props, head: true } });
    }
  }
  return { type: 'FeatureCollection', features };
}

export function geofenceCollection(fences: Iterable<Geofence>): FeatureCollection {
  const features: Feature[] = [];
  for (const g of fences) {
    if (!g.active) continue;
    features.push({ type: 'Feature', geometry: g.geometry as Geometry, properties: { id: g.id, name: g.name } });
  }
  return { type: 'FeatureCollection', features };
}

export function taskCollection(tasks: Iterable<Task>): FeatureCollection {
  const features: Feature[] = [];
  for (const t of tasks) {
    if (t.lat == null || t.lon == null) continue;
    features.push({
      type: 'Feature',
      geometry: { type: 'Point', coordinates: [t.lon, t.lat] },
      properties: { id: t.id, title: t.title, status: t.status, master: t.masterSystem },
    });
  }
  return { type: 'FeatureCollection', features };
}
