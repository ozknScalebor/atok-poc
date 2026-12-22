import { NavLink, Outlet } from 'react-router';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../auth/AuthContext';
import { LanguageSwitch } from './LanguageSwitch';
import { useLive } from './AlertsContext';

export function Layout() {
  const { t } = useTranslation();
  const { user, signOut, isOperator } = useAuth();
  const { alerts, dismiss } = useLive();

  return (
    <div className="shell">
      <header className="topbar">
        <strong className="brand">{t('app.title')}</strong>
        <nav>
          <NavLink to="/map">{t('nav.map')}</NavLink>
          <NavLink to="/messages">{t('nav.messages')}</NavLink>
          <NavLink to="/tasks">{t('nav.tasks')}</NavLink>
          {isOperator && <NavLink to="/admin">{t('nav.admin')}</NavLink>}
          {isOperator && <NavLink to="/interop">{t('nav.interop')}</NavLink>}
        </nav>
        <div className="spacer" />
        <LanguageSwitch />
        <span className="muted small">
          {user?.displayName} ({user?.username})
        </span>
        <button type="button" className="link" onClick={signOut}>
          {t('common.logout')}
        </button>
      </header>
      <main className="content">
        <Outlet />
      </main>
      {alerts.length > 0 && (
        <aside className="alerts" aria-live="assertive">
          <h3>{t('alerts.title')}</h3>
          {alerts.slice(0, 5).map((a) => (
            <div key={a.id} className={`alert alert-${a.kind.toLowerCase()}`}>
              <span>
                {a.kind === 'SOS'
                  ? t('alerts.SOS', { name: a.personnelName })
                  : t('alerts.GEOFENCE', {
                      name: a.personnelName,
                      fence: a.geofenceName,
                      transition: t(`alerts.${a.transition ?? 'ENTER'}`),
                    })}
              </span>
              <small>{new Date(a.occurredAt).toLocaleTimeString()}</small>
              <button type="button" className="link" onClick={() => dismiss(a.id)}>
                {t('alerts.dismiss')}
              </button>
            </div>
          ))}
        </aside>
      )}
    </div>
  );
}
