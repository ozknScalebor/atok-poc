import { HashRouter, Navigate, Route, Routes } from 'react-router';
import { useTranslation } from 'react-i18next';
import { AuthProvider, useAuth } from './auth/AuthContext';
import { LoginPage } from './auth/LoginPage';
import { LiveProvider } from './components/AlertsContext';
import { Layout } from './components/Layout';
import { MapPage } from './pages/MapPage';
import { MessagesPage } from './pages/MessagesPage';
import { TasksPage } from './pages/TasksPage';
import { AdminPage } from './pages/AdminPage';
import { InteropPage } from './pages/InteropPage';

function Routed() {
  const { t } = useTranslation();
  const { user, ready, isOperator } = useAuth();
  if (!ready) return <p className="center">{t('common.loading')}</p>;
  if (!user) return <LoginPage />;
  return (
    <LiveProvider>
      <Routes>
        <Route element={<Layout />}>
          <Route path="/map" element={<MapPage />} />
          <Route path="/messages" element={<MessagesPage />} />
          <Route path="/tasks" element={<TasksPage />} />
          {isOperator && <Route path="/admin" element={<AdminPage />} />}
          {isOperator && <Route path="/interop" element={<InteropPage />} />}
          <Route path="*" element={<Navigate to="/map" replace />} />
        </Route>
      </Routes>
    </LiveProvider>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <HashRouter>
        <Routed />
      </HashRouter>
    </AuthProvider>
  );
}
