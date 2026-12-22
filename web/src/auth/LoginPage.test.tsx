import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import i18n from '../i18n';
import { AuthProvider } from './AuthContext';
import { LoginPage } from './LoginPage';

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

describe('LoginPage', () => {
  beforeEach(async () => {
    sessionStorage.clear();
    await i18n.changeLanguage('en');
  });
  afterEach(() => vi.restoreAllMocks());

  it('signs in with password then one-time code', async () => {
    const fetchMock = vi
      .spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(json({ challengeId: 'c1', maskedPhone: '+90 5** *** ** 12', expiresAt: '', devOtp: '123456' }))
      .mockResolvedValueOnce(
        json({ accessToken: 'tok', expiresAt: '', user: { id: 'P900001', username: 'aym.admin', displayName: 'Admin', roles: ['AYM_ADMIN'] } }),
      );
    const user = userEvent.setup();
    render(
      <AuthProvider>
        <LoginPage />
      </AuthProvider>,
    );
    await user.type(screen.getByLabelText('Username'), 'aym.admin');
    await user.type(screen.getByLabelText('Password'), 'Atok.2026!');
    await user.click(screen.getByRole('button', { name: 'Continue' }));

    expect(await screen.findByText('Development code: 123456')).toBeInTheDocument();
    await user.type(screen.getByLabelText('Code'), '123456');
    await user.click(screen.getByRole('button', { name: 'Verify' }));

    await waitFor(() => expect(sessionStorage.getItem('atok.token')).toBe('tok'));
    const loginBody = JSON.parse(fetchMock.mock.calls[0][1]!.body as string);
    expect(loginBody).toMatchObject({ username: 'aym.admin', platform: 'WEB' });
  });

  it('shows the translated AYDES error in Turkish', async () => {
    await i18n.changeLanguage('tr');
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(json({ code: 'USER_NOT_IN_AYDES', detail: 'not found' }, 403));
    const user = userEvent.setup();
    render(
      <AuthProvider>
        <LoginPage />
      </AuthProvider>,
    );
    await user.type(screen.getByLabelText('Kullanıcı adı'), 'nobody');
    await user.type(screen.getByLabelText('Parola'), 'x');
    await user.click(screen.getByRole('button', { name: 'Devam' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Bu kullanıcı AYDES’te kayıtlı değil.');
  });
});
