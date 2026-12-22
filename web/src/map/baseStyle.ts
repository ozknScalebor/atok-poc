import type { StyleSpecification } from 'maplibre-gl';

/**
 * Base map. Defaults to OpenStreetMap raster tiles for the PoC; production should point
 * VITE_MAP_STYLE at the AYDES / national basemap (vector style JSON) or an internal tile server.
 */
export function baseStyle(): string | StyleSpecification {
  const custom = import.meta.env.VITE_MAP_STYLE as string | undefined;
  if (custom) return custom;
  return {
    version: 8,
    sources: {
      osm: {
        type: 'raster',
        tiles: ['https://tile.openstreetmap.org/{z}/{x}/{y}.png'],
        tileSize: 256,
        maxzoom: 19,
        attribution: '© OpenStreetMap contributors',
      },
    },
    layers: [{ id: 'osm', type: 'raster', source: 'osm' }],
  };
}
