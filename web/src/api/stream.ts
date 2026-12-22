import { apiBase, tokenStore } from './client';

export type StreamHandlers = Partial<Record<string, (data: unknown) => void>>;

/**
 * Server-sent events from /api/stream. EventSource reconnects by itself; the token goes in the
 * query string because EventSource cannot set headers.
 */
export function openStream(handlers: StreamHandlers): () => void {
  const token = tokenStore.get();
  if (!token || typeof EventSource === 'undefined') return () => undefined;
  const source = new EventSource(`${apiBase}/api/stream?access_token=${encodeURIComponent(token)}`);
  for (const [event, handler] of Object.entries(handlers)) {
    source.addEventListener(event, (e) => handler?.(JSON.parse((e as MessageEvent).data)));
  }
  return () => source.close();
}
