import * as maplibregl from 'maplibre-gl';
// MapLibre 6 loads its worker relative to its own module URL, which breaks once Vite bundles or
// pre-bundles it. Let Vite build the worker (with its shared chunk) and hand MapLibre the URL.
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url';

maplibregl.setWorkerUrl(workerUrl);

export { maplibregl };
