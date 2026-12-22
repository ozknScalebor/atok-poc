import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { ApiError, get, patch, post } from '../api/client';
import type { Incident, Task } from '../api/types';
import { useLive } from '../components/AlertsContext';

const STATUSES = ['NEW', 'ASSIGNED', 'IN_PROGRESS', 'DONE', 'CANCELLED'];

export function TasksPage() {
  const { t, i18n } = useTranslation();
  const { subscribe } = useLive();
  const [tasks, setTasks] = useState<Task[]>([]);
  const [types, setTypes] = useState<Record<string, string>>({});
  const [incidents, setIncidents] = useState<Incident[]>([]);
  const [filter, setFilter] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [form, setForm] = useState({ taskType: 'SEARCH_RESCUE', title: '', description: '', incidentId: '', assigneePersonnelId: '' });

  const fail = (e: unknown) => setError(e instanceof ApiError ? `${e.code}: ${e.message}` : String(e));
  const reload = useCallback(() => get<Task[]>('/api/tasks').then(setTasks).catch(fail), []);

  useEffect(() => {
    void reload();
    get<Record<string, string>>('/api/tasks/types').then(setTypes).catch(fail);
    get<Incident[]>('/api/incidents').then(setIncidents).catch(fail);
  }, [reload]);

  useEffect(
    () =>
      subscribe((event, data) => {
        if (event !== 'task') return;
        const task = data as Task;
        setTasks((list) => {
          const i = list.findIndex((x) => x.id === task.id);
          return i < 0 ? [task, ...list] : list.map((x) => (x.id === task.id ? task : x));
        });
      }),
    [subscribe],
  );

  async function create(e: FormEvent) {
    e.preventDefault();
    try {
      await post('/api/tasks', {
        ...form,
        incidentId: form.incidentId || null,
        assigneePersonnelId: form.assigneePersonnelId || null,
      });
      setForm((f) => ({ ...f, title: '', description: '', assigneePersonnelId: '' }));
      await reload();
    } catch (err) {
      fail(err);
    }
  }

  async function setStatus(task: Task, status: string) {
    try {
      await patch(`/api/tasks/${task.id}/status`, { status });
      await reload();
    } catch (err) {
      fail(err);
    }
  }

  const ownTypes = Object.entries(types).filter(([, master]) => master === 'ATOK');
  const visible = tasks.filter((x) => !filter || x.status === filter);

  return (
    <div className="page">
      <h2>{t('tasks.title')}</h2>
      {error && (
        <p className="error" onClick={() => setError(null)}>
          {error}
        </p>
      )}
      <form className="row wrap" onSubmit={create}>
        <select aria-label={t('tasks.type')} value={form.taskType} onChange={(e) => setForm({ ...form, taskType: e.target.value })}>
          {ownTypes.map(([type]) => (
            <option key={type}>{type}</option>
          ))}
        </select>
        <input placeholder={t('common.name')} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} required />
        <input placeholder={t('tasks.description')} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        <select aria-label={t('tasks.incident')} value={form.incidentId} onChange={(e) => setForm({ ...form, incidentId: e.target.value })}>
          <option value="">—</option>
          {incidents.map((i) => (
            <option key={i.commonIncidentId} value={i.commonIncidentId}>
              {i.commonIncidentId} {i.title}
            </option>
          ))}
        </select>
        <input
          placeholder={t('tasks.assignee')}
          value={form.assigneePersonnelId}
          onChange={(e) => setForm({ ...form, assigneePersonnelId: e.target.value })}
        />
        <button type="submit">{t('tasks.create')}</button>
      </form>
      <div className="row">
        <select aria-label={t('common.status')} value={filter} onChange={(e) => setFilter(e.target.value)}>
          <option value="">{t('common.all')}</option>
          {STATUSES.map((s) => (
            <option key={s} value={s}>
              {t(`tasks.status.${s}`)}
            </option>
          ))}
        </select>
        <button type="button" onClick={() => void reload()}>
          {t('common.refresh')}
        </button>
      </div>
      <table>
        <thead>
          <tr>
            <th>{t('common.name')}</th>
            <th>{t('tasks.type')}</th>
            <th>{t('tasks.incident')}</th>
            <th>{t('tasks.assignee')}</th>
            <th>{t('tasks.master')}</th>
            <th>{t('common.status')}</th>
          </tr>
        </thead>
        <tbody>
          {visible.map((task) => (
            <tr key={task.id}>
              <td>
                {task.title}
                <br />
                <small className="muted">
                  v{task.version} · {new Date(task.updatedAt).toLocaleString(i18n.language)}
                </small>
              </td>
              <td>{task.taskType}</td>
              <td>{task.incidentId}</td>
              <td>{task.assigneePersonnelId ?? task.assigneeTeamId ?? '—'}</td>
              <td>
                <span className={task.masterSystem === 'AYDES' ? 'badge aydes' : 'badge'}>{task.masterSystem}</span>
              </td>
              <td>
                {task.masterSystem === 'AYDES' ? (
                  <span title={t('tasks.readOnly')}>{t(`tasks.status.${task.status}`)}</span>
                ) : (
                  <select aria-label={t('common.status')} value={task.status} onChange={(e) => void setStatus(task, e.target.value)}>
                    {STATUSES.map((s) => (
                      <option key={s} value={s}>
                        {t(`tasks.status.${s}`)}
                      </option>
                    ))}
                  </select>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
