import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useLocation, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../lib/auth';
import { apiErrorMessage } from '../../lib/api';
import { Button } from '../../components/Button';
import { LanguagePicker } from '../../components/LanguagePicker';
import { TextField } from '../../components/fields';

const schema = z.object({
  username: z.string().min(1),
  password: z.string().min(1),
});

type FormValues = z.infer<typeof schema>;

/** S-00 — sign-in screen. */
export function LoginPage() {
  const { t } = useTranslation();
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [error, setError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({ resolver: zodResolver(schema) });

  const onSubmit = handleSubmit(async (values) => {
    setError(null);
    try {
      await login(values.username, values.password);
      const from = (location.state as { from?: { pathname: string } } | null)?.from?.pathname ?? '/';
      navigate(from, { replace: true });
    } catch (e) {
      setError(apiErrorMessage(e));
    }
  });

  return (
    <div className="grid min-h-screen bg-white lg:grid-cols-[1.05fr_1fr]">
      {/* Brand panel */}
      <aside className="relative hidden overflow-hidden bg-blue-700 p-12 text-white lg:flex lg:flex-col">
        <div aria-hidden className="absolute inset-0 bg-[radial-gradient(circle_at_20%_15%,var(--blue-500),transparent_55%),radial-gradient(circle_at_85%_90%,var(--azure-600),transparent_50%)] opacity-80" />
        <div aria-hidden className="absolute -right-24 top-1/3 size-80 rounded-full border border-white/10" />
        <div aria-hidden className="absolute -right-8 top-[42%] size-48 rounded-full border border-white/10" />
        <div className="relative flex items-center gap-3">
          <img src="/logo.png" alt="" className="size-12 rounded-xl bg-white object-contain p-1" />
          <span className="text-lg font-extrabold tracking-tight">DTC4EU</span>
        </div>
        <div className="relative mt-auto max-w-md">
          <span aria-hidden className="mb-6 block h-1 w-12 rounded-full bg-gold-500" />
          <p className="text-4xl font-extrabold leading-[1.1] tracking-tight">{t('app.tagline')}</p>
        </div>
        <div className="relative mt-12 inline-flex self-start rounded-xl bg-white px-3 py-2">
          <img src="/eu-cofunded.png" alt="Co-funded by the European Union" className="h-10 w-auto" />
        </div>
      </aside>

      {/* Form */}
      <main className="relative flex flex-col items-center justify-center gap-10 px-6 py-12">
        <div className="absolute right-4 top-4 sm:right-6 sm:top-6">
          <LanguagePicker fullNames />
        </div>
        <div className="animate-page-in w-full max-w-sm">
          <img src="/logo.png" alt="DTC4EU" className="mb-8 size-16 object-contain lg:hidden" />
          <h1 className="text-3xl font-extrabold tracking-tight text-neutral-900">{t('auth.signIn')}</h1>
          <p className="mb-8 mt-2 text-sm text-neutral-500">{t('app.title')}</p>

          <form onSubmit={onSubmit} className="space-y-5">
            <TextField
              label={t('auth.username')}
              autoComplete="username"
              autoFocus
              error={errors.username && t('auth.usernameRequired')}
              {...register('username')}
            />
            <TextField
              label={t('auth.password')}
              type="password"
              autoComplete="current-password"
              error={errors.password && t('auth.passwordRequired')}
              {...register('password')}
            />
            {error && (
              <p className="rounded-[10px] bg-error-surface px-3 py-2 text-sm font-medium text-error">{error}</p>
            )}
            <Button type="submit" loading={isSubmitting} className="w-full py-2.5">
              {t('auth.signIn')}
            </Button>
          </form>
        </div>
        <img src="/eu-cofunded.png" alt="Co-funded by the European Union" className="h-10 w-auto lg:hidden" />
      </main>
    </div>
  );
}
