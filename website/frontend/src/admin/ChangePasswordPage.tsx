import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAdminAuth } from './auth';
import { adminApi, apiErrorMessage } from '../lib/api';
import { Button, FieldLabel, TextInput } from './components/ui';

/** Shown instead of the CMS while the bootstrap password still has to be replaced (V6). */
export function ChangePasswordPage() {
  const { t } = useTranslation();
  const { me, login, logout } = useAdminAuth();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [confirm, setConfirm] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (next !== confirm) {
      setError(t('admin.changePassword.mismatch'));
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await adminApi.post('/auth/me/password', { currentPassword: current, newPassword: next });
      // the change ends every earlier session, this one included: sign in again with the new password
      if (me) await login(me.username, next);
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col items-center justify-center gap-6 bg-neutral-50 p-4">
      <div className="w-full max-w-sm rounded-2xl border border-neutral-200 bg-white p-8 shadow-lg shadow-blue-600/5">
        <h1 className="text-center text-2xl font-extrabold tracking-tight text-neutral-900">{t('admin.changePassword.title')}</h1>
        <p className="mt-2 text-center text-sm text-neutral-600">{t('admin.changePassword.help')}</p>
        <form onSubmit={submit} className="mt-6 space-y-4">
          <FieldLabel label={t('admin.changePassword.current')}>
            <TextInput type="password" autoFocus autoComplete="current-password" value={current}
              onChange={(e) => setCurrent(e.target.value)} />
          </FieldLabel>
          <FieldLabel label={t('admin.changePassword.new')}>
            <TextInput type="password" autoComplete="new-password" minLength={8} value={next}
              onChange={(e) => setNext(e.target.value)} />
          </FieldLabel>
          <FieldLabel label={t('admin.changePassword.confirm')}>
            <TextInput type="password" autoComplete="new-password" minLength={8} value={confirm}
              onChange={(e) => setConfirm(e.target.value)} />
          </FieldLabel>
          {error && <p className="rounded-lg bg-error-surface px-3 py-2 text-sm font-medium text-error">{error}</p>}
          <Button type="submit" loading={busy} className="w-full">{t('admin.changePassword.submit')}</Button>
          <Button type="button" variant="ghost" onClick={logout} className="w-full">{t('admin.logout')}</Button>
        </form>
      </div>
    </div>
  );
}
