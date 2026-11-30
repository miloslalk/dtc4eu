import { NavLink, Navigate, Route, Routes } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { AdminAuthProvider, useAdminAuth } from './auth';
import { LoginPage } from './LoginPage';
import { ChangePasswordPage } from './ChangePasswordPage';
import { PagesListPage } from './PagesListPage';
import { PageEditorPage } from './PageEditorPage';
import { NewsPage } from './NewsPage';
import { MediaPage } from './MediaPage';
import { GalleriesPage } from './GalleriesPage';
import { InboxPage } from './InboxPage';
import { SettingsPage } from './SettingsPage';
import { UsersPage } from './UsersPage';
import { Spinner } from '../site/components/Spinner';

export default function AdminApp() {
  return (
    <AdminAuthProvider>
      <AdminGate />
    </AdminAuthProvider>
  );
}

function AdminGate() {
  const { me, ready } = useAdminAuth();
  if (!ready) {
    return <Spinner />;
  }
  if (!me) {
    return <LoginPage />;
  }
  if (me.mustChangePassword) {
    return <ChangePasswordPage />;
  }
  return <AdminShell />;
}

function AdminShell() {
  const { t } = useTranslation();
  const { me, logout } = useAdminAuth();

  const items = [
    { to: '/admin', key: 'pages', end: true },
    { to: '/admin/news', key: 'news' },
    { to: '/admin/media', key: 'media' },
    { to: '/admin/galleries', key: 'galleries' },
    { to: '/admin/inbox', key: 'inbox' },
    { to: '/admin/settings', key: 'settings' },
    ...(me?.role === 'ADMIN' ? [{ to: '/admin/users', key: 'users' }] : []),
  ];

  return (
    <div className="flex min-h-screen flex-col bg-neutral-50">
      <header className="sticky top-0 z-30 border-b border-neutral-200/70 bg-white/85 backdrop-blur-md">
        <div className="mx-auto flex w-full max-w-6xl flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3 sm:px-6">
          <img src="/logo.png" alt="" className="size-9 rounded-lg bg-white object-contain p-0.5 ring-1 ring-neutral-200" />
          <span className="text-[15px] font-extrabold tracking-tight text-neutral-900">{t('admin.title')}</span>
          <a href="/" target="_blank" rel="noreferrer"
            className="rounded-full bg-neutral-100 px-2.5 py-1 text-xs font-medium text-neutral-600 hover:bg-neutral-200">
            dtc4eu.eu ↗
          </a>
          <span className="ml-auto flex items-center gap-3 text-sm">
            <span className="hidden font-semibold text-neutral-700 sm:inline">{me?.fullName}</span>
            <button type="button" onClick={logout}
              className="rounded-[10px] border border-neutral-200 bg-white px-3 py-1.5 text-sm font-semibold text-neutral-700 shadow-[var(--shadow-sm)] hover:bg-neutral-50">
              {t('admin.logout')}
            </button>
          </span>
        </div>
        <nav className="mx-auto flex w-full max-w-6xl gap-1 overflow-x-auto px-4 pb-2.5 sm:px-6" aria-label="CMS">
          {items.map((item) => (
            <NavLink key={item.key} to={item.to} end={item.end}
              className={({ isActive }) =>
                `whitespace-nowrap rounded-[10px] px-3 py-1.5 text-sm font-semibold transition-colors ${
                  isActive ? 'bg-blue-50 text-blue-700' : 'text-neutral-600 hover:bg-neutral-100 hover:text-neutral-900'
                }`
              }>
              {t(`admin.nav.${item.key}`)}
            </NavLink>
          ))}
        </nav>
      </header>

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-8 sm:px-6">
        <Routes>
          <Route index element={<PagesListPage />} />
          <Route path="pages/:id" element={<PageEditorPage />} />
          <Route path="news" element={<NewsPage />} />
          <Route path="media" element={<MediaPage />} />
          <Route path="galleries" element={<GalleriesPage />} />
          <Route path="inbox" element={<InboxPage />} />
          <Route path="settings" element={<SettingsPage />} />
          <Route path="users" element={<UsersPage />} />
          <Route path="*" element={<Navigate to="/admin" replace />} />
        </Routes>
      </main>

      <footer className="border-t border-neutral-200/70 bg-white/60">
        <div className="mx-auto flex w-full max-w-6xl items-center gap-3 px-4 py-3 sm:px-6">
          <img src="/eu-cofunded.png" alt="Co-funded by the European Union" className="h-9 w-auto" />
        </div>
      </footer>
    </div>
  );
}
