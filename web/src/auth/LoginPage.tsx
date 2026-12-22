import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { ApiError, post } from '../api/client';
import type { LoginChallenge, LoginResult } from '../api/types';
import { LanguageSwitch } from '../components/LanguageSwitch';
import { useAuth } from './AuthContext';

export function LoginPage() {
  const { t } = useTranslation();
  const { signedIn } = useAuth();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [challenge, setChallenge] = useState<LoginChallenge | null>(null);
  const [code, setCode] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  function describe(e: unknown): string {
    if (e instanceof ApiError) {
      const key = `login.errors.${e.code}`;
      const text = t(key);
      return text === key ? t('common.error', { message: e.message }) : text;
    }
    return t('common.error', { message: String(e) });
  }

  async function submitCredentials(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      setChallenge(await post<LoginChallenge>('/api/auth/login', { username, password, platform: 'WEB' }));
    } catch (err) {
      setError(describe(err));
    } finally {
      setBusy(false);
    }
  }

  async function submitOtp(e: FormEvent) {
    e.preventDefault();
    if (!challenge) return;
    setBusy(true);
    setError(null);
    try {
      const result = await post<LoginResult>('/api/auth/otp', { challengeId: challenge.challengeId, code });
      signedIn(result.accessToken, result.user);
    } catch (err) {
      setError(describe(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login">
      <div className="login-card">
        <div className="login-head">
          <div>
            <h1>{t('app.title')}</h1>
            <p className="muted">{t('app.subtitle')}</p>
          </div>
          <LanguageSwitch />
        </div>
        {!challenge ? (
          <form onSubmit={submitCredentials}>
            <h2>{t('login.title')}</h2>
            <label>
              {t('login.username')}
              <input value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username" required />
            </label>
            <label>
              {t('login.password')}
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                autoComplete="current-password"
                required
              />
            </label>
            <button type="submit" disabled={busy}>
              {t('login.submit')}
            </button>
            <p className="muted small">{t('login.demo')}</p>
          </form>
        ) : (
          <form onSubmit={submitOtp}>
            <h2>{t('login.otpTitle')}</h2>
            <p>{t('login.otpHint', { phone: challenge.maskedPhone })}</p>
            {challenge.devOtp && <p className="badge">{t('login.devOtp', { code: challenge.devOtp })}</p>}
            <label>
              {t('login.otp')}
              <input
                value={code}
                onChange={(e) => setCode(e.target.value)}
                inputMode="numeric"
                autoComplete="one-time-code"
                required
              />
            </label>
            <button type="submit" disabled={busy}>
              {t('login.verify')}
            </button>
            <button type="button" className="link" onClick={() => setChallenge(null)}>
              {t('common.cancel')}
            </button>
          </form>
        )}
        {error && (
          <p role="alert" className="error">
            {error}
          </p>
        )}
      </div>
    </div>
  );
}
