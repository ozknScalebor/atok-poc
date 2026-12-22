import { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ApiError, get, post, put, sim } from '../api/client';
import type { ChaosSettings, InteropStatus, OutboxItem } from '../api/types';
import { useAuth } from '../auth/AuthContext';

const SERVICES = ['identity', 'organization', 'incident', 'gis', 'symbology', 'task', 'routing', 'inbox', 'sms'];

export function InteropPage() {
  const { t, i18n } = useTranslation();
  const { isAdmin } = useAuth();
  const [status, setStatus] = useState<InteropStatus | null>(null);
  const [outbox, setOutbox] = useState<OutboxItem[]>([]);
  const [envelope, setEnvelope] = useState<unknown>(null);
  const [releaseHeld, setReleaseHeld] = useState(true);
  const [chaos, setChaos] = useState<Record<string, ChaosSettings>>({});
  const [notice, setNotice] = useState<string | null>(null);

  const fail = (e: unknown) => setNotice(e instanceof ApiError ? `${e.code}: ${e.message}` : String(e));
  const reload = useCallback(async () => {
    try {
      setStatus(await get<InteropStatus>('/api/interop/status'));
      const page = await get<OutboxItem[] | { items: OutboxItem[] }>('/api/interop/outbox?size=50');
      setOutbox(Array.isArray(page) ? page : page.items);
    } catch (e) {
      fail(e);
    }
    sim<Record<string, ChaosSettings>>('/sim/v1/chaos').then(setChaos).catch(() => setChaos({}));
  }, []);

  useEffect(() => {
    void reload();
    const timer = setInterval(() => void reload(), 5000);
    return () => clearInterval(timer);
  }, [reload]);

  async function setMode(mode: 'DRY_RUN' | 'SEND') {
    try {
      await put('/api/interop/outbound-mode', { mode, releaseHeld });
      await reload();
    } catch (e) {
      fail(e);
    }
  }

  async function action(path: string) {
    try {
      await post(path);
      await reload();
    } catch (e) {
      fail(e);
    }
  }

  async function setFault(service: string, patchValue: Partial<ChaosSettings>) {
    const current = chaos[service] ?? { outage: false, latencyMs: 0, errorRate: 0 };
    try {
      await sim(`/sim/v1/chaos/${service}`, { method: 'PUT', json: { ...current, ...patchValue } });
      await reload();
    } catch (e) {
      fail(e);
    }
  }

  return (
    <div className="page">
      <h2>{t('interop.title')}</h2>
      {notice && (
        <p className="notice" onClick={() => setNotice(null)}>
          {notice}
        </p>
      )}
      {status && (
        <div className="cards">
          <div className="card">
            <h3>{t('interop.mode')}</h3>
            <p>
              <strong>{t(`interop.${status.outboundMode}`)}</strong>
            </p>
            {isAdmin && (
              <>
                <label className="check">
                  <input type="checkbox" checked={releaseHeld} onChange={(e) => setReleaseHeld(e.target.checked)} />
                  {t('interop.releaseHeld')}
                </label>
                <div className="row">
                  <button type="button" disabled={status.outboundMode === 'DRY_RUN'} onClick={() => void setMode('DRY_RUN')}>
                    {t('interop.DRY_RUN')}
                  </button>
                  <button type="button" disabled={status.outboundMode === 'SEND'} onClick={() => void setMode('SEND')}>
                    {t('interop.SEND')}
                  </button>
                </div>
              </>
            )}
            <dl>
              {Object.entries(status.outbox).map(([type, byStatus]) => (
                <div key={type}>
                  <dt>{type}</dt>
                  <dd>
                    {Object.entries(byStatus)
                      .map(([s, n]) => `${s}: ${n}`)
                      .join(', ')}
                  </dd>
                </div>
              ))}
            </dl>
          </div>
          <div className="card">
            <h3>{t('interop.circuits')}</h3>
            <dl>
              {Object.entries(status.circuits).map(([k, v]) => (
                <div key={k}>
                  <dt>{k}</dt>
                  <dd className={v === 'CLOSED' ? 'ok' : 'bad'}>{v}</dd>
                </div>
              ))}
            </dl>
          </div>
          <div className="card">
            <h3>{t('interop.cache')}</h3>
            <dl>
              {Object.entries(status.cache.lastSync).map(([k, v]) => (
                <div key={k}>
                  <dt>{k}</dt>
                  <dd>
                    {new Date(v).toLocaleTimeString(i18n.language)}
                    {status.cache.lastError[k] && <span className="bad"> ⚠ {status.cache.lastError[k]}</span>}
                  </dd>
                </div>
              ))}
            </dl>
            <div className="row">
              <button type="button" onClick={() => void action('/api/interop/sync')}>
                {t('interop.sync')}
              </button>
              <button type="button" onClick={() => void action('/api/interop/products/operation-summary')}>
                {t('interop.summary')}
              </button>
            </div>
          </div>
        </div>
      )}

      <h3>{t('interop.chaos')}</h3>
      <table>
        <thead>
          <tr>
            <th>AYDES</th>
            <th>{t('interop.outage')}</th>
            <th>{t('interop.latency')}</th>
            <th>{t('interop.errorRate')}</th>
          </tr>
        </thead>
        <tbody>
          {SERVICES.map((s) => (
            <tr key={s}>
              <td>{s}</td>
              <td>
                <input
                  type="checkbox"
                  aria-label={`${s} ${t('interop.outage')}`}
                  checked={chaos[s]?.outage ?? false}
                  onChange={(e) => void setFault(s, { outage: e.target.checked })}
                />
              </td>
              <td>
                <input
                  type="number"
                  min={0}
                  step={100}
                  value={chaos[s]?.latencyMs ?? 0}
                  onChange={(e) => void setFault(s, { latencyMs: Number(e.target.value) })}
                />
              </td>
              <td>
                <input
                  type="number"
                  min={0}
                  max={1}
                  step={0.1}
                  value={chaos[s]?.errorRate ?? 0}
                  onChange={(e) => void setFault(s, { errorRate: Number(e.target.value) })}
                />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      <button type="button" onClick={() => void sim('/sim/v1/chaos', { method: 'DELETE' }).then(reload).catch(fail)}>
        {t('interop.reset')}
      </button>

      <h3>{t('interop.outbox')}</h3>
      <div className="split-even">
        <table>
          <thead>
            <tr>
              <th>{t('interop.product')}</th>
              <th>{t('interop.incident')}</th>
              <th>{t('interop.version')}</th>
              <th>{t('interop.lifecycle')}</th>
              <th>{t('common.status')}</th>
              <th>{t('interop.attempts')}</th>
            </tr>
          </thead>
          <tbody>
            {outbox.map((o) => (
              <tr key={o.id} className="clickable" onClick={() => void get(`/api/interop/outbox/${o.id}`).then(setEnvelope).catch(fail)}>
                <td>
                  {o.productType}
                  <br />
                  <small className="muted">{o.productId}</small>
                </td>
                <td>{o.commonIncidentId}</td>
                <td>{o.version}</td>
                <td>{o.lifecycleStatus}</td>
                <td title={o.errors ?? ''}>{o.status}</td>
                <td>{o.attempts}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {envelope != null && (
          <div className="card">
            <h3>{t('interop.envelope')}</h3>
            <pre className="json">{JSON.stringify(envelope, null, 2)}</pre>
            <button type="button" className="link" onClick={() => setEnvelope(null)}>
              {t('common.close')}
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
