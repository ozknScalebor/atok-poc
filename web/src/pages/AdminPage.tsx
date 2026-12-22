import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { ApiError, get, post, put } from '../api/client';
import type { Conversation, Device, SystemSettings, UserView } from '../api/types';
import { useAuth } from '../auth/AuthContext';

interface UserRow {
  user: UserView;
  status: string;
}

const SETTING_FIELDS = [
  'locationIntervalSeconds',
  'maxDevicesPerUser',
  'externalLicenseDays',
  'maxFailedLogins',
  'lockoutMinutes',
  'sessionTimeoutMinutes',
  'passwordMinLength',
  'otpTtlSeconds',
] as const;

export function AdminPage() {
  const { t, i18n } = useTranslation();
  const { isAdmin } = useAuth();
  const [q, setQ] = useState('');
  const [users, setUsers] = useState<{ total: number; items: UserRow[] }>({ total: 0, items: [] });
  const [devices, setDevices] = useState<Device[]>([]);
  const [pending, setPending] = useState<Conversation[]>([]);
  const [settings, setSettings] = useState<SystemSettings | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const fail = (e: unknown) => setNotice(e instanceof ApiError ? `${e.code}: ${e.message}` : String(e));
  const loadUsers = useCallback(
    (query: string) => get<{ total: number; items: UserRow[] }>(`/api/admin/users?q=${encodeURIComponent(query)}&size=50`).then(setUsers).catch(fail),
    [],
  );
  const loadDevices = useCallback(() => get<Device[]>('/api/admin/devices?status=PENDING').then(setDevices).catch(fail), []);
  const loadPending = useCallback(() => get<Conversation[]>('/api/admin/conversations/pending').then(setPending).catch(fail), []);

  useEffect(() => {
    void loadUsers('');
    void loadDevices();
    void loadPending();
    get<SystemSettings>('/api/admin/settings').then(setSettings).catch(fail);
  }, [loadUsers, loadDevices, loadPending]);

  async function license(row: UserRow, action: 'EXTEND' | 'DEACTIVATE' | 'ACTIVATE') {
    try {
      await post(`/api/admin/users/${row.user.id}/license`, { action });
      await loadUsers(q);
    } catch (e) {
      fail(e);
    }
  }

  async function device(d: Device, action: 'approve' | 'revoke') {
    try {
      await post(`/api/admin/devices/${d.id}/${action}`);
      await loadDevices();
    } catch (e) {
      fail(e);
    }
  }

  async function decide(c: Conversation, decision: 'approve' | 'reject') {
    try {
      await post(`/api/admin/conversations/${c.id}/${decision}`);
      await loadPending();
    } catch (e) {
      fail(e);
    }
  }

  async function saveSettings(e: FormEvent) {
    e.preventDefault();
    if (!settings) return;
    try {
      setSettings(await put<SystemSettings>('/api/admin/settings', settings));
      setNotice(t('admin.saved'));
    } catch (err) {
      fail(err);
    }
  }

  const date = (iso: string | null) => (iso ? new Date(iso).toLocaleString(i18n.language) : '—');

  return (
    <div className="page">
      {notice && (
        <p className="notice" onClick={() => setNotice(null)}>
          {notice}
        </p>
      )}

      <h2>{t('admin.users')}</h2>
      <form
        className="row"
        onSubmit={(e) => {
          e.preventDefault();
          void loadUsers(q);
        }}
      >
        <input placeholder={t('common.search')} value={q} onChange={(e) => setQ(e.target.value)} />
        <button type="submit">{t('common.search')}</button>
        <span className="muted small">{users.total}</span>
      </form>
      <table>
        <thead>
          <tr>
            <th>{t('common.name')}</th>
            <th>{t('admin.category')}</th>
            <th>{t('common.status')}</th>
            <th>{t('admin.license')}</th>
            <th>{t('common.actions')}</th>
          </tr>
        </thead>
        <tbody>
          {users.items.map((row) => (
            <tr key={row.user.id}>
              <td>
                {row.user.displayName}
                <br />
                <small className="muted">
                  {row.user.username} · {row.user.id}
                </small>
              </td>
              <td>{row.user.category}</td>
              <td>{row.status}</td>
              <td>{date(row.user.licenseExpiresAt)}</td>
              <td className="row">
                {row.user.licenseExpiresAt && (
                  <button type="button" onClick={() => void license(row, 'EXTEND')}>
                    {t('admin.extend')}
                  </button>
                )}
                {row.status === 'ACTIVE' ? (
                  <button type="button" className="danger" onClick={() => void license(row, 'DEACTIVATE')}>
                    {t('admin.deactivate')}
                  </button>
                ) : (
                  <button type="button" onClick={() => void license(row, 'ACTIVATE')}>
                    {t('admin.activate')}
                  </button>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      <h2>{t('admin.devices')}</h2>
      {devices.length === 0 && <p className="muted">{t('common.none')}</p>}
      {devices.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>{t('common.name')}</th>
              <th>{t('admin.platform')}</th>
              <th>{t('admin.model')}</th>
              <th>{t('admin.requested')}</th>
              <th>{t('common.actions')}</th>
            </tr>
          </thead>
          <tbody>
            {devices.map((d) => (
              <tr key={d.id}>
                <td>{d.userId}</td>
                <td>{d.platform}</td>
                <td>{d.model}</td>
                <td>{date(d.createdAt)}</td>
                <td className="row">
                  <button type="button" onClick={() => void device(d, 'approve')}>
                    {t('common.approve')}
                  </button>
                  <button type="button" className="danger" onClick={() => void device(d, 'revoke')}>
                    {t('admin.revoke')}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <h2>{t('messages.pendingApprovals')}</h2>
      {pending.length === 0 && <p className="muted">{t('common.none')}</p>}
      <ul>
        {pending.map((c) => (
          <li key={c.id} className="row">
            <span>
              {c.title} ({c.members.join(', ')})
            </span>
            <button type="button" onClick={() => void decide(c, 'approve')}>
              {t('common.approve')}
            </button>
            <button type="button" className="danger" onClick={() => void decide(c, 'reject')}>
              {t('common.reject')}
            </button>
          </li>
        ))}
      </ul>

      <h2>{t('admin.settings')}</h2>
      {settings && (
        <form className="grid-form" onSubmit={saveSettings}>
          {SETTING_FIELDS.map((f) => (
            <label key={f}>
              {t(`admin.fields.${f}`)}
              <input
                type="number"
                min={1}
                value={settings[f] ?? ''}
                disabled={!isAdmin}
                onChange={(e) => setSettings({ ...settings, [f]: Number(e.target.value) })}
              />
            </label>
          ))}
          {isAdmin && <button type="submit">{t('common.save')}</button>}
        </form>
      )}
    </div>
  );
}
