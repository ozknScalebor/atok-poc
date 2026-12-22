import { useEffect, useRef, useState } from 'react';
import { get } from '../api/client';
import type { Drawing, Geofence, Position, SymbolPlacement, SymbolSet, Task } from '../api/types';
import { useLive } from '../components/AlertsContext';

function upsert<T extends { id: string }>(list: T[], item: T): T[] {
  const i = list.findIndex((x) => x.id === item.id);
  if (i < 0) return [...list, item];
  const copy = list.slice();
  copy[i] = item;
  return copy;
}

/** Loads the operational picture once, then keeps it current from the SSE stream. */
export function useMapData() {
  const { subscribe } = useLive();
  const positions = useRef(new Map<string, Position>());
  const [positionsVersion, setPositionsVersion] = useState(0);
  const [drawings, setDrawings] = useState<Drawing[]>([]);
  const [placements, setPlacements] = useState<SymbolPlacement[]>([]);
  const [geofences, setGeofences] = useState<Geofence[]>([]);
  const [tasks, setTasks] = useState<Task[]>([]);
  const [symbolSet, setSymbolSet] = useState<SymbolSet | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const fail = (e: unknown) => setError(String((e as Error).message ?? e));
    get<Position[]>('/api/tracking/positions')
      .then((list) => {
        list.forEach((p) => positions.current.set(p.id, p));
        setPositionsVersion((v) => v + 1);
      })
      .catch(fail);
    get<Drawing[]>('/api/drawings').then(setDrawings).catch(fail);
    get<SymbolPlacement[]>('/api/symbols/placements').then(setPlacements).catch(fail);
    get<Geofence[]>('/api/geofences').then(setGeofences).catch(fail);
    get<Task[]>('/api/tasks').then(setTasks).catch(fail);
    get<SymbolSet>('/api/symbols/library').then(setSymbolSet).catch(fail);
  }, []);

  useEffect(
    () =>
      subscribe((event, data) => {
        switch (event) {
          case 'positions':
            (data as Position[]).forEach((p) => positions.current.set(p.id, p));
            setPositionsVersion((v) => v + 1);
            break;
          case 'drawing':
            setDrawings((list) => upsert(list, data as Drawing));
            break;
          case 'symbol':
            setPlacements((list) => upsert(list, data as SymbolPlacement));
            break;
          case 'geofence': {
            const g = data as Geofence;
            setGeofences((list) => (g.active === false && !g.geometry ? list.filter((x) => x.id !== g.id) : upsert(list, g)));
            break;
          }
          case 'task':
            setTasks((list) => upsert(list, data as Task));
            break;
        }
      }),
    [subscribe],
  );

  return {
    positions: positions.current,
    positionsVersion,
    drawings,
    setDrawings,
    placements,
    setPlacements,
    geofences,
    setGeofences,
    tasks,
    symbolSet,
    error,
  };
}
