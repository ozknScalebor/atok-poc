import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useNavigate } from 'react-router';
import { maplibregl } from '../map/maplibre';
import type { GeoJSONSource, LngLatLike, MapMouseEvent } from 'maplibre-gl';
import {
  TerraDraw,
  TerraDrawCircleMode,
  TerraDrawEllipseMode,
  TerraDrawFreehandMode,
  TerraDrawLineStringMode,
  TerraDrawPointMode,
  TerraDrawPolygonMode,
  TerraDrawRenderMode,
} from 'terra-draw';
import { TerraDrawMapLibreGLAdapter } from 'terra-draw-maplibre-gl-adapter';
import type { FeatureCollection, Geometry, Polygon } from 'geojson';
import { ApiError, del, get, post, tokenStore, apiBase } from '../api/client';
import type { Drawing, DrawingKind, Incident, Position, SymbolDef } from '../api/types';
import { COORDINATE_FORMATS, formatCoordinate, parseCoordinate, type CoordinateFormat } from '../geo/coords';
import {
  AREA_UNITS,
  LENGTH_UNITS,
  formatArea,
  formatLength,
  measure,
  type AreaUnit,
  type LengthUnit,
  type Measurement,
} from '../geo/measure';
import { circleParameters } from '../geo/shapes';
import { baseStyle } from '../map/baseStyle';
import { EMPTY, drawingCollection, geofenceCollection, personnelCollection, taskCollection } from '../map/features';
import { useMapData } from '../map/useMapData';

type Tool =
  | 'none'
  | 'point'
  | 'line'
  | 'arrow'
  | 'polygon'
  | 'circle'
  | 'ellipse'
  | 'freehand'
  | 'text'
  | 'symbol'
  | 'measureLine'
  | 'measureArea'
  | 'geofence';

/** Tool → terra-draw mode name (registered below with modeName). */
const DRAW_MODES: Partial<Record<Tool, string>> = {
  point: 'point',
  line: 'linestring',
  arrow: 'arrow',
  polygon: 'polygon',
  circle: 'circle',
  ellipse: 'ellipse',
  freehand: 'freehand',
  measureLine: 'measure-line',
  measureArea: 'measure-area',
  geofence: 'geofence',
};

const KIND_BY_MODE: Record<string, DrawingKind> = {
  point: 'POINT',
  linestring: 'LINE',
  arrow: 'ARROW',
  polygon: 'POLYGON',
  circle: 'CIRCLE',
  ellipse: 'ELLIPSE',
  freehand: 'FREEHAND',
};

const DEFAULT_STYLE = { strokeColor: '#d62828', strokeWidth: 3, fillColor: '#d62828', fillOpacity: 0.2 };
const TOOLS: Tool[] = ['point', 'line', 'arrow', 'polygon', 'circle', 'ellipse', 'freehand', 'text', 'symbol'];

interface LayerState {
  personnel: boolean;
  drawings: boolean;
  symbols: boolean;
  geofences: boolean;
  tasks: boolean;
}

export function MapPage() {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const data = useMapData();
  const container = useRef<HTMLDivElement>(null);
  const mapRef = useRef<maplibregl.Map | null>(null);
  const drawRef = useRef<TerraDraw | null>(null);
  const markers = useRef(new Map<string, maplibregl.Marker>());
  const [loaded, setLoaded] = useState(false);
  const [tool, setTool] = useState<Tool>('none');
  const toolRef = useRef<Tool>('none');
  const [symbol, setSymbol] = useState<SymbolDef | null>(null);
  const symbolRef = useRef<SymbolDef | null>(null);
  const [cursor, setCursor] = useState<[number, number] | null>(null);
  const [format, setFormat] = useState<CoordinateFormat>('WGS84_DD');
  const [lengthUnit, setLengthUnit] = useState<LengthUnit>('km');
  const [areaUnit, setAreaUnit] = useState<AreaUnit>('ha');
  const [measurement, setMeasurement] = useState<Measurement | null>(null);
  const [selected, setSelected] = useState<Position | null>(null);
  const [selectedDrawing, setSelectedDrawing] = useState<Drawing | null>(null);
  const [nearest, setNearest] = useState<{ at: [number, number]; list: Position[] } | null>(null);
  const [publishNearest, setPublishNearest] = useState(false);
  const publishRef = useRef(false);
  const [refLayers, setRefLayers] = useState<string[]>([]);
  const [activeRef, setActiveRef] = useState<Record<string, { stale: boolean }>>({});
  const [layers, setLayers] = useState<LayerState>({ personnel: true, drawings: true, symbols: true, geofences: true, tasks: true });
  const [goto, setGoto] = useState('');
  const [message, setMessage] = useState<string | null>(null);

  toolRef.current = tool;
  symbolRef.current = symbol;
  publishRef.current = publishNearest;
  const drawingsRef = useRef<Drawing[]>([]);
  drawingsRef.current = data.drawings;

  const fail = useCallback((e: unknown) => setMessage(e instanceof ApiError ? `${e.code}: ${e.message}` : String(e)), []);

  // ---- map + terra-draw setup (once) -------------------------------------------------------------
  useEffect(() => {
    if (!container.current) return;
    const map = new maplibregl.Map({
      container: container.current,
      style: baseStyle(),
      center: [32.85, 39.93],
      zoom: 6,
      attributionControl: { compact: true },
    });
    mapRef.current = map;
    map.addControl(new maplibregl.NavigationControl(), 'top-right');
    map.addControl(new maplibregl.ScaleControl({ unit: 'metric' }), 'bottom-left');

    map.on('load', () => {
      map.addSource('geofences', { type: 'geojson', data: EMPTY });
      map.addLayer({ id: 'geofences-fill', type: 'fill', source: 'geofences', paint: { 'fill-color': '#f77f00', 'fill-opacity': 0.08 } });
      map.addLayer({
        id: 'geofences-line',
        type: 'line',
        source: 'geofences',
        paint: { 'line-color': '#f77f00', 'line-width': 2, 'line-dasharray': [2, 2] },
      });
      map.addSource('drawings', { type: 'geojson', data: EMPTY });
      map.addLayer({
        id: 'drawings-fill',
        type: 'fill',
        source: 'drawings',
        filter: ['==', ['geometry-type'], 'Polygon'],
        paint: { 'fill-color': ['get', 'fillColor'], 'fill-opacity': ['get', 'fillOpacity'] },
      });
      map.addLayer({
        id: 'drawings-line',
        type: 'line',
        source: 'drawings',
        filter: ['!=', ['geometry-type'], 'Point'],
        paint: { 'line-color': ['get', 'strokeColor'], 'line-width': ['get', 'strokeWidth'] },
      });
      map.addLayer({
        id: 'drawings-point',
        type: 'circle',
        source: 'drawings',
        filter: ['==', ['geometry-type'], 'Point'],
        paint: { 'circle-color': ['get', 'strokeColor'], 'circle-radius': 6, 'circle-stroke-color': '#fff', 'circle-stroke-width': 2 },
      });
      map.addSource('tasks', { type: 'geojson', data: EMPTY });
      map.addLayer({
        id: 'tasks',
        type: 'circle',
        source: 'tasks',
        paint: {
          'circle-color': ['match', ['get', 'master'], 'AYDES', '#7b2cbf', '#3a86ff'],
          'circle-radius': 7,
          'circle-stroke-color': '#fff',
          'circle-stroke-width': 2,
        },
      });
      map.addSource('history', { type: 'geojson', data: EMPTY });
      map.addLayer({ id: 'history', type: 'line', source: 'history', paint: { 'line-color': '#0077b6', 'line-width': 3 } });
      map.addSource('nearest', { type: 'geojson', data: EMPTY });
      map.addLayer({
        id: 'nearest',
        type: 'line',
        source: 'nearest',
        paint: { 'line-color': '#2a9d8f', 'line-width': 2, 'line-dasharray': [1, 1] },
      });
      map.addSource('personnel', { type: 'geojson', data: EMPTY });
      map.addLayer({
        id: 'personnel',
        type: 'circle',
        source: 'personnel',
        paint: {
          'circle-color': ['case', ['get', 'online'], '#2b9348', '#8d99ae'],
          'circle-radius': ['interpolate', ['linear'], ['zoom'], 5, 2.5, 10, 5, 15, 8],
          'circle-stroke-color': '#fff',
          'circle-stroke-width': ['interpolate', ['linear'], ['zoom'], 5, 0, 10, 1.5],
        },
      });

      const draw = new TerraDraw({
        adapter: new TerraDrawMapLibreGLAdapter({ map }),
        modes: [
          new TerraDrawRenderMode({ modeName: 'static', styles: {} }),
          new TerraDrawPointMode(),
          new TerraDrawLineStringMode(),
          new TerraDrawLineStringMode({ modeName: 'arrow' }),
          new TerraDrawLineStringMode({ modeName: 'measure-line' }),
          new TerraDrawPolygonMode(),
          new TerraDrawPolygonMode({ modeName: 'measure-area' }),
          new TerraDrawPolygonMode({ modeName: 'geofence' }),
          new TerraDrawCircleMode(),
          new TerraDrawEllipseMode(),
          new TerraDrawFreehandMode(),
        ],
      });
      draw.start();
      draw.setMode('static');
      draw.on('finish', (id, ctx) => {
        const feature = draw.getSnapshotFeature(id);
        if (!feature) return;
        const geometry = feature.geometry as Geometry;
        if (ctx.mode === 'measure-line' || ctx.mode === 'measure-area') {
          setMeasurement(measure(geometry));
          return; // keep the sketch visible until the tool changes
        }
        draw.removeFeatures([id]);
        if (ctx.mode === 'geofence') {
          const name = window.prompt(t('map.namePrompt'));
          if (name) post('/api/geofences', { name, geometry }).catch(fail);
          return;
        }
        const kind = KIND_BY_MODE[ctx.mode];
        if (!kind) return;
        const sourceParameters =
          kind === 'CIRCLE' ? circleParameters(geometry as Polygon) : kind === 'ARROW' ? { headAngleDeg: 25 } : null;
        post<Drawing>('/api/drawings', {
          name: `${kind.toLowerCase()} ${new Date().toLocaleTimeString()}`,
          kind,
          geometry,
          style: DEFAULT_STYLE,
          sourceParameters,
          shared: true,
        })
          .then((d) => data.setDrawings((list) => (list.some((x) => x.id === d.id) ? list : [...list, d])))
          .catch(fail);
      });
      drawRef.current = draw;
      setLoaded(true);
    });

    map.on('mousemove', (e) => setCursor([e.lngLat.lng, e.lngLat.lat]));
    map.on('click', (e: MapMouseEvent) => {
      const current = toolRef.current;
      const at = e.lngLat;
      if (current === 'symbol' && symbolRef.current) {
        post('/api/symbols/placements', { symbolCode: symbolRef.current.code, lat: at.lat, lon: at.lng })
          .then(() => undefined)
          .catch(fail);
        return;
      }
      if (current === 'text') {
        const text = window.prompt(t('map.textPrompt'));
        if (text) {
          post<Drawing>('/api/drawings', {
            name: text,
            kind: 'TEXT',
            geometry: { type: 'Point', coordinates: [at.lng, at.lat] },
            style: { text, fontSize: 14, strokeColor: '#1d3557' },
            shared: true,
          })
            .then((d) => data.setDrawings((list) => (list.some((x) => x.id === d.id) ? list : [...list, d])))
            .catch(fail);
        }
        return;
      }
      if (current !== 'none') return;
      const hit = map.queryRenderedFeatures(e.point, { layers: ['personnel', 'drawings-fill', 'drawings-line', 'drawings-point'] });
      const person = hit.find((f) => f.layer.id === 'personnel');
      if (person) {
        setSelected(data.positions.get(String(person.properties.id)) ?? null);
        setSelectedDrawing(null);
        return;
      }
      const drawing = hit.find((f) => f.layer.id.startsWith('drawings'));
      if (drawing) {
        const id = String(drawing.properties.id);
        setSelectedDrawing(drawingsRef.current.find((d) => d.id === id) ?? null);
        setSelected(null);
      }
    });
    map.on('contextmenu', (e: MapMouseEvent) => {
      const { lat, lng } = e.lngLat;
      get<Position[]>(`/api/tracking/nearest?lat=${lat}&lon=${lng}&limit=5&publish=${publishRef.current}`)
        .then((list) => setNearest({ at: [lng, lat], list }))
        .catch(fail);
    });
    map.on('mouseenter', 'personnel', () => (map.getCanvas().style.cursor = 'pointer'));
    map.on('mouseleave', 'personnel', () => (map.getCanvas().style.cursor = ''));

    get<Incident[]>('/api/incidents')
      .then((incidents) => {
        const active = incidents.find((i) => i.status === 'ACTIVE') ?? incidents[0];
        if (active) map.flyTo({ center: active.center.coordinates as LngLatLike, zoom: 9 });
      })
      .catch(() => undefined);
    get<string[]>('/api/reference/layers').then(setRefLayers).catch(() => undefined);

    return () => {
      drawRef.current?.stop();
      drawRef.current = null;
      map.remove();
      mapRef.current = null;
    };
    // The map is created once; handlers read the latest state through refs.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // ---- keep sources in sync --------------------------------------------------------------------
  const setSource = useCallback((id: string, fc: FeatureCollection) => {
    (mapRef.current?.getSource(id) as GeoJSONSource | undefined)?.setData(fc);
  }, []);

  useEffect(() => {
    if (!loaded) return;
    // positions arrive in 1 s batches from the server; render at most once per animation frame
    const handle = requestAnimationFrame(() => setSource('personnel', personnelCollection(data.positions.values())));
    return () => cancelAnimationFrame(handle);
  }, [loaded, data.positionsVersion, data.positions, setSource]);

  useEffect(() => {
    if (loaded) setSource('drawings', drawingCollection(data.drawings));
  }, [loaded, data.drawings, setSource]);
  useEffect(() => {
    if (loaded) setSource('geofences', geofenceCollection(data.geofences));
  }, [loaded, data.geofences, setSource]);
  useEffect(() => {
    if (loaded) setSource('tasks', taskCollection(data.tasks));
  }, [loaded, data.tasks, setSource]);

  useEffect(() => {
    const map = mapRef.current;
    if (!loaded || !map) return;
    const vis = (on: boolean) => (on ? 'visible' : 'none');
    const set = (ids: string[], on: boolean) => ids.forEach((id) => map.getLayer(id) && map.setLayoutProperty(id, 'visibility', vis(on)));
    set(['personnel'], layers.personnel);
    set(['drawings-fill', 'drawings-line', 'drawings-point'], layers.drawings);
    set(['geofences-fill', 'geofences-line'], layers.geofences);
    set(['tasks'], layers.tasks);
  }, [loaded, layers]);

  // Symbols and text labels are few, so HTML markers are fine and need no glyph server.
  const symbolIndex = useMemo(() => new Map((data.symbolSet?.symbols ?? []).map((s) => [s.code, s])), [data.symbolSet]);
  useEffect(() => {
    const map = mapRef.current;
    if (!loaded || !map) return;
    const wanted = new Map<string, { lngLat: [number, number]; html: string; title: string }>();
    if (layers.symbols) {
      for (const p of data.placements) {
        if (p.status !== 'ACTIVE') continue;
        const def = symbolIndex.get(p.symbolCode);
        const color = def?.color ?? '#333';
        const name = def ? (i18n.language === 'tr' ? def.nameTr : def.nameEn) : p.symbolCode;
        wanted.set(`s:${p.id}:${p.version}`, {
          lngLat: [p.lon, p.lat],
          title: `${name}${p.label ? ` – ${p.label}` : ''} (v${p.version})`,
          html: `<span class="sym sym-${def?.shape ?? 'circle'}" style="background:${color}">${def?.glyph ?? '?'}</span>`,
        });
      }
    }
    if (layers.drawings) {
      for (const d of data.drawings) {
        if (d.kind !== 'TEXT' || d.status === 'DELETED' || d.geometry.type !== 'Point') continue;
        const text = String(d.style?.text ?? d.name).replace(/[<>&]/g, '');
        wanted.set(`t:${d.id}:${d.version}`, {
          lngLat: d.geometry.coordinates as [number, number],
          title: text,
          html: `<span class="map-text">${text}</span>`,
        });
      }
    }
    for (const [key, marker] of markers.current) {
      if (!wanted.has(key)) {
        marker.remove();
        markers.current.delete(key);
      }
    }
    for (const [key, m] of wanted) {
      if (markers.current.has(key)) continue;
      const el = document.createElement('div');
      el.innerHTML = m.html;
      el.title = m.title;
      markers.current.set(key, new maplibregl.Marker({ element: el }).setLngLat(m.lngLat).addTo(map));
    }
  }, [loaded, data.placements, data.drawings, symbolIndex, layers.symbols, layers.drawings, i18n.language]);

  // ---- tools -------------------------------------------------------------------------------------
  useEffect(() => {
    const draw = drawRef.current;
    if (!loaded || !draw) return;
    draw.clear();
    setMeasurement(null);
    draw.setMode(DRAW_MODES[tool] ?? 'static');
    const canvas = mapRef.current?.getCanvas();
    if (canvas) canvas.style.cursor = tool === 'symbol' || tool === 'text' ? 'crosshair' : '';
  }, [tool, loaded]);

  async function showHistory(p: Position) {
    try {
      const points = await get<{ lat: number; lon: number }[]>(`/api/tracking/history/${p.id}`);
      setSource('history', {
        type: 'FeatureCollection',
        features: [{ type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: points.map((x) => [x.lon, x.lat]) } }],
      });
    } catch (e) {
      fail(e);
    }
  }

  useEffect(() => {
    if (!loaded) return;
    setSource('nearest', {
      type: 'FeatureCollection',
      features: (nearest?.list ?? []).map((p) => ({
        type: 'Feature',
        properties: {},
        geometry: { type: 'LineString', coordinates: [nearest!.at, [p.lon, p.lat]] },
      })),
    });
  }, [nearest, loaded, setSource]);

  async function toggleReferenceLayer(id: string) {
    const map = mapRef.current;
    if (!map) return;
    const sourceId = `ref-${id}`;
    if (activeRef[id]) {
      [`${sourceId}-fill`, `${sourceId}-line`, `${sourceId}-point`].forEach((l) => map.getLayer(l) && map.removeLayer(l));
      if (map.getSource(sourceId)) map.removeSource(sourceId);
      setActiveRef((s) => {
        const next = { ...s };
        delete next[id];
        return next;
      });
      return;
    }
    try {
      const res = await fetch(`${apiBase}/api/reference/layers/${id}`, { headers: { Authorization: `Bearer ${tokenStore.get()}` } });
      if (!res.ok) throw new ApiError(res.status, 'AYDES_UNAVAILABLE', res.statusText);
      const fc = (await res.json()) as FeatureCollection;
      const color = ['#e63946', '#457b9d', '#2a9d8f', '#e9c46a', '#6d597a'][refLayers.indexOf(id) % 5];
      map.addSource(sourceId, { type: 'geojson', data: fc });
      map.addLayer({ id: `${sourceId}-fill`, type: 'fill', source: sourceId, filter: ['==', ['geometry-type'], 'Polygon'], paint: { 'fill-color': color, 'fill-opacity': 0.15 } }, 'personnel');
      map.addLayer({ id: `${sourceId}-line`, type: 'line', source: sourceId, filter: ['!=', ['geometry-type'], 'Point'], paint: { 'line-color': color, 'line-width': 2 } }, 'personnel');
      map.addLayer({ id: `${sourceId}-point`, type: 'circle', source: sourceId, filter: ['==', ['geometry-type'], 'Point'], paint: { 'circle-color': color, 'circle-radius': 5 } }, 'personnel');
      setActiveRef((s) => ({ ...s, [id]: { stale: res.headers.get('X-Atok-Stale') === 'true' } }));
    } catch (e) {
      fail(e);
    }
  }

  function go() {
    const target = parseCoordinate(goto);
    if (target) mapRef.current?.flyTo({ center: target, zoom: 14 });
  }

  async function removeDrawing(d: Drawing) {
    try {
      await del(`/api/drawings/${d.id}`);
      data.setDrawings((list) => list.filter((x) => x.id !== d.id));
      setSelectedDrawing(null);
    } catch (e) {
      fail(e);
    }
  }

  async function downloadSld(d: Drawing) {
    const res = await fetch(`${apiBase}/api/drawings/${d.id}/sld`, { headers: { Authorization: `Bearer ${tokenStore.get()}` } });
    const blob = new Blob([await res.text()], { type: 'application/xml' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `${d.id}.sld`;
    a.click();
    URL.revokeObjectURL(a.href);
  }

  async function call(p: Position) {
    try {
      await post('/api/calls', { calleeId: p.id, video: false });
      setMessage(`${t('map.call')}: ${p.name}`);
    } catch (e) {
      fail(e);
    }
  }

  const locale = i18n.language;
  const online = useMemo(() => {
    let n = 0;
    data.positions.forEach((p) => (n += p.online ? 1 : 0));
    return n;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [data.positionsVersion]);

  return (
    <div className="map-page">
      <div ref={container} className="map" data-testid="map" />

      <section className="panel panel-left">
        <h3>{t('map.tools')}</h3>
        <div className="tool-grid">
          {TOOLS.map((x) => (
            <button key={x} type="button" className={tool === x ? 'active' : ''} onClick={() => setTool(tool === x ? 'none' : x)}>
              {t(`map.${x}`)}
            </button>
          ))}
          <button type="button" className={tool === 'measureLine' ? 'active' : ''} onClick={() => setTool('measureLine')}>
            {t('map.measureLine')}
          </button>
          <button type="button" className={tool === 'measureArea' ? 'active' : ''} onClick={() => setTool('measureArea')}>
            {t('map.measureArea')}
          </button>
          <button type="button" className={tool === 'geofence' ? 'active' : ''} onClick={() => setTool('geofence')}>
            {t('map.geofence')}
          </button>
          <button type="button" onClick={() => setTool('none')} disabled={tool === 'none'}>
            {t('map.clear')}
          </button>
        </div>

        {tool === 'symbol' && (
          <div className="symbols">
            <p className="muted small">{t('map.chooseSymbol')}</p>
            {data.symbolSet?.symbols.map((s) => (
              <button
                key={s.code}
                type="button"
                title={locale === 'tr' ? s.nameTr : s.nameEn}
                className={symbol?.code === s.code ? 'active' : ''}
                onClick={() => setSymbol(s)}
              >
                <span className={`sym sym-${s.shape}`} style={{ background: s.color }}>
                  {s.glyph}
                </span>
              </button>
            ))}
          </div>
        )}

        <h3>{t('map.units')}</h3>
        <div className="row">
          <select aria-label={t('map.distance')} value={lengthUnit} onChange={(e) => setLengthUnit(e.target.value as LengthUnit)}>
            {LENGTH_UNITS.map((u) => (
              <option key={u} value={u}>
                {t(`units.${u}`)}
              </option>
            ))}
          </select>
          <select aria-label={t('map.area')} value={areaUnit} onChange={(e) => setAreaUnit(e.target.value as AreaUnit)}>
            {AREA_UNITS.map((u) => (
              <option key={u} value={u}>
                {t(`units.${u}`)}
              </option>
            ))}
          </select>
        </div>
        {measurement && (
          <dl className="measure">
            {measurement.lengthM !== undefined && (
              <>
                <dt>{t('map.distance')}</dt>
                <dd>{formatLength(measurement.lengthM, lengthUnit, locale)}</dd>
              </>
            )}
            {measurement.areaM2 !== undefined && (
              <>
                <dt>{t('map.area')}</dt>
                <dd>{formatArea(measurement.areaM2, areaUnit, locale)}</dd>
                <dt>{t('map.perimeter')}</dt>
                <dd>{formatLength(measurement.perimeterM ?? 0, lengthUnit, locale)}</dd>
              </>
            )}
          </dl>
        )}

        <h3>{t('map.layers')}</h3>
        {(Object.keys(layers) as (keyof LayerState)[]).map((k) => (
          <label key={k} className="check">
            <input type="checkbox" checked={layers[k]} onChange={(e) => setLayers((s) => ({ ...s, [k]: e.target.checked }))} />
            {t(`map.${k}`)}
          </label>
        ))}
        {refLayers.map((id) => (
          <label key={id} className="check">
            <input type="checkbox" checked={!!activeRef[id]} onChange={() => void toggleReferenceLayer(id)} />
            {id}
            {activeRef[id]?.stale && <span className="badge warn" title={t('map.stale')}>!</span>}
          </label>
        ))}
        <p className="muted small">{t('map.online', { online, known: data.positions.size })}</p>
      </section>

      <section className="panel panel-bottom">
        <select aria-label={t('map.coordinates')} value={format} onChange={(e) => setFormat(e.target.value as CoordinateFormat)}>
          {COORDINATE_FORMATS.map((f) => (
            <option key={f} value={f}>
              {t(`coords.${f}`)}
            </option>
          ))}
        </select>
        <code className="coord">{cursor ? formatCoordinate(cursor[1], cursor[0], format) : '—'}</code>
        <input
          className="goto"
          placeholder="39.92, 32.85 | 36S VK …"
          value={goto}
          onChange={(e) => setGoto(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && go()}
        />
      </section>

      {(selected || selectedDrawing || nearest || message || data.error) && (
        <section className="panel panel-right">
          {message && (
            <p className="notice" onClick={() => setMessage(null)}>
              {message}
            </p>
          )}
          {data.error && <p className="error">{t('common.error', { message: data.error })}</p>}
          {selected && (
            <div className="card">
              <h3>
                {selected.name} {selected.callSign && <small>({selected.callSign})</small>}
              </h3>
              <dl>
                <dt>{t('map.institution')}</dt>
                <dd>{selected.institutionName ?? selected.institutionId}</dd>
                <dt>{t('map.team')}</dt>
                <dd>{selected.teamName ?? '—'}</dd>
                <dt>{t('common.status')}</dt>
                <dd>{selected.online ? t('common.online') : t('common.offline')}</dd>
                <dt>{t('map.lastSeen')}</dt>
                <dd>{new Date(selected.recordedAt).toLocaleString(locale)}</dd>
                <dt>{t('map.coordinates')}</dt>
                <dd>{formatCoordinate(selected.lat, selected.lon, format)}</dd>
                <dt>{t('map.accuracy')}</dt>
                <dd>{selected.accuracyM != null ? `${selected.accuracyM} m` : '—'}</dd>
                <dt>{t('map.battery')}</dt>
                <dd>{selected.batteryPct != null ? `${selected.batteryPct}%` : '—'}</dd>
              </dl>
              <div className="row">
                <button type="button" onClick={() => navigate(`/messages?peer=${selected.id}`)}>
                  {t('map.sendMessage')}
                </button>
                <button type="button" onClick={() => void call(selected)}>
                  {t('map.call')}
                </button>
                <button type="button" onClick={() => void showHistory(selected)}>
                  {t('map.history')}
                </button>
                <button type="button" className="link" onClick={() => setSelected(null)}>
                  {t('common.close')}
                </button>
              </div>
            </div>
          )}
          {selectedDrawing && (
            <div className="card">
              <h3>{selectedDrawing.name}</h3>
              <p className="muted small">
                {selectedDrawing.kind} · v{selectedDrawing.version} · {selectedDrawing.incidentId}
              </p>
              {selectedDrawing.geometry.type !== 'Point' && (
                <p>
                  {(() => {
                    const m = measure(selectedDrawing.geometry);
                    return m.areaM2 !== undefined
                      ? `${t('map.area')}: ${formatArea(m.areaM2, areaUnit, locale)}`
                      : `${t('map.distance')}: ${formatLength(m.lengthM ?? 0, lengthUnit, locale)}`;
                  })()}
                </p>
              )}
              <div className="row">
                <button type="button" onClick={() => void downloadSld(selectedDrawing)}>
                  {t('map.exportSld')}
                </button>
                <button type="button" className="danger" onClick={() => void removeDrawing(selectedDrawing)}>
                  {t('common.delete')}
                </button>
                <button type="button" className="link" onClick={() => setSelectedDrawing(null)}>
                  {t('common.close')}
                </button>
              </div>
            </div>
          )}
          {nearest && (
            <div className="card">
              <h3>{t('map.nearest')}</h3>
              <ol>
                {nearest.list.map((p) => (
                  <li key={p.id}>
                    <button type="button" className="link" onClick={() => setSelected(p)}>
                      {p.name}
                    </button>{' '}
                    – {formatLength(p.distanceM ?? 0, lengthUnit, locale)}
                  </li>
                ))}
              </ol>
              <button type="button" className="link" onClick={() => setNearest(null)}>
                {t('common.close')}
              </button>
            </div>
          )}
        </section>
      )}
      <label className="check nearest-toggle" title={t('map.nearestHint')}>
        <input type="checkbox" checked={publishNearest} onChange={(e) => setPublishNearest(e.target.checked)} />
        {t('map.publishNearest')}
      </label>
    </div>
  );
}
