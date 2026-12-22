import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { openStream, type StreamHandlers } from '../api/stream';
import type { Alert } from '../api/types';

type Listener = (event: string, data: unknown) => void;

interface LiveState {
  alerts: Alert[];
  dismiss: (id: string) => void;
  subscribe: (listener: Listener) => () => void;
}

const LiveContext = createContext<LiveState | null>(null);
const EVENTS = ['positions', 'symbol', 'drawing', 'task', 'geofence', 'alert', 'approval', 'conversation', 'message', 'receipt', 'notification', 'call'];

/** One SSE connection per tab, fanned out to the pages that need it. */
export function LiveProvider({ children }: { children: ReactNode }) {
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const [listeners] = useState(() => new Set<Listener>());

  useEffect(() => {
    const handlers: StreamHandlers = {};
    for (const name of EVENTS) {
      handlers[name] = (data) => {
        if (name === 'alert') setAlerts((a) => [data as Alert, ...a].slice(0, 50));
        listeners.forEach((l) => l(name, data));
      };
    }
    return openStream(handlers);
  }, [listeners]);

  const subscribe = useCallback(
    (listener: Listener) => {
      listeners.add(listener);
      return () => {
        listeners.delete(listener);
      };
    },
    [listeners],
  );
  const dismiss = useCallback((id: string) => setAlerts((a) => a.filter((x) => x.id !== id)), []);
  const value = useMemo(() => ({ alerts, dismiss, subscribe }), [alerts, dismiss, subscribe]);
  return <LiveContext.Provider value={value}>{children}</LiveContext.Provider>;
}

export function useLive(): LiveState {
  const ctx = useContext(LiveContext);
  if (!ctx) throw new Error('useLive outside LiveProvider');
  return ctx;
}
