import { Suspense, useEffect, useRef, useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../lib/auth';
import { useCycle } from '../lib/cycle';
import { cycleLabel } from '../lib/types';
import { changeLanguage, LANGUAGES } from '../lib/i18n';
import type { RoleCode } from '../lib/types';
import { Icon, type IconName } from '../components/icons';
import { Spinner } from '../components/Spinner';

interface NavItem {
  to: string;
  labelKey: string;
  icon: IconName;
  roles?: RoleCode[]; // undefined = visible to everyone
  end?: boolean;
  admin?: boolean; // grouped under "Administration"
}

const NAV_ITEMS: NavItem[] = [
  { to: '/', labelKey: 'nav.dashboard', icon: 'dashboard', end: true },
  { to: '/facilities', labelKey: 'nav.facilities', icon: 'building', roles: ['SUPER_ADMIN', 'ADMIN', 'RESEARCH_TEAM', 'COORDINATOR', 'INTERNAL_FACILITATOR'] },
  { to: '/ternas', labelKey: 'nav.ternas', icon: 'triad', roles: ['SUPER_ADMIN', 'ADMIN', 'RESEARCH_TEAM', 'COORDINATOR'] },
  { to: '/audits', labelKey: 'nav.audits', icon: 'audit', roles: ['SUPER_ADMIN', 'ADMIN', 'RESEARCH_TEAM', 'AUDIT_COORDINATOR', 'UPPER_COORDINATOR'] },
  { to: '/questionnaires', labelKey: 'nav.questionnaires', icon: 'document', roles: ['SUPER_ADMIN', 'ADMIN'] },
  { to: '/my-questionnaires', labelKey: 'nav.myQuestionnaires', icon: 'checklist', roles: ['RESPONDENT'] },
  { to: '/responses', labelKey: 'nav.responses', icon: 'inbox', roles: ['SUPER_ADMIN', 'ADMIN', 'RESEARCH_TEAM', 'COORDINATOR', 'INTERNAL_FACILITATOR', 'RESPONDENT'] },
  { to: '/admin/users', labelKey: 'nav.users', icon: 'users', admin: true, roles: ['SUPER_ADMIN', 'ADMIN'] },
  { to: '/admin/cycles', labelKey: 'nav.cycles', icon: 'calendar', admin: true, roles: ['SUPER_ADMIN', 'ADMIN'] },
  { to: '/admin/rules', labelKey: 'nav.rules', icon: 'sliders', admin: true, roles: ['SUPER_ADMIN', 'ADMIN', 'UPPER_COORDINATOR'] },
];

export function AppShell() {
  const { t, i18n } = useTranslation();
  const { user, logout, hasAnyRole } = useAuth();
  const { cycles, selected, select, readOnly } = useCycle();
  const navigate = useNavigate();
  const [navOpen, setNavOpen] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  const visibleItems = NAV_ITEMS.filter((item) => !item.roles || hasAnyRole(...item.roles));
  const groups = [
    { titleKey: 'nav.workspace', items: visibleItems.filter((item) => !item.admin) },
    { titleKey: 'nav.administration', items: visibleItems.filter((item) => item.admin) },
  ].filter((group) => group.items.length > 0);
  const initials = (user?.fullName ?? '?').split(/\s+/).map((part) => part[0]).join('').slice(0, 2).toUpperCase();

  useEffect(() => {
    if (!menuOpen) return;
    const close = (e: MouseEvent) => {
      if (!menuRef.current?.contains(e.target as Node)) setMenuOpen(false);
    };
    document.addEventListener('mousedown', close);
    return () => document.removeEventListener('mousedown', close);
  }, [menuOpen]);

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <div className="flex min-h-screen">
      {/* Mobile drawer backdrop */}
      {navOpen && (
        <div
          className="fixed inset-0 z-30 bg-neutral-900/30 backdrop-blur-sm lg:hidden"
          onClick={() => setNavOpen(false)}
          aria-hidden
        />
      )}

      {/* Sidebar — light surface (--bg-sidebar); off-canvas drawer below lg */}
      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-64 shrink-0 flex-col border-r border-neutral-200/80 bg-white
          transition-transform duration-200 lg:sticky lg:top-0 lg:h-screen lg:translate-x-0 ${
            navOpen ? 'translate-x-0 shadow-float' : '-translate-x-full'
          }`}
      >
        <div className="flex items-center gap-3 px-5 pb-4 pt-5">
          <img src="/logo.png" alt="DTC4EU" className="size-11 rounded-xl object-contain ring-1 ring-neutral-200" />
          <div className="min-w-0 leading-tight">
            <div className="text-[15px] font-extrabold tracking-tight text-blue-700">DTC4EU</div>
            <div className="truncate text-xs text-neutral-500">{t('app.title')}</div>
          </div>
          <button
            type="button"
            onClick={() => setNavOpen(false)}
            aria-label="Close menu"
            className="ml-auto grid size-8 place-items-center rounded-lg text-neutral-500 hover:bg-neutral-100 lg:hidden"
          >
            <Icon name="close" className="size-4" />
          </button>
        </div>
        <nav className="flex-1 space-y-6 overflow-y-auto px-3 py-3">
          {groups.map((group) => (
            <div key={group.titleKey}>
              <div className="mb-1.5 px-3 text-[11px] font-semibold uppercase tracking-wider text-neutral-400">
                {t(group.titleKey)}
              </div>
              <div className="space-y-0.5">
                {group.items.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    end={item.end}
                    onClick={() => setNavOpen(false)}
                    className={({ isActive }) =>
                      `group flex items-center gap-3 rounded-[10px] px-3 py-2 text-sm font-medium transition-colors ${
                        isActive
                          ? 'bg-blue-50 text-blue-700'
                          : 'text-neutral-600 hover:bg-neutral-100 hover:text-neutral-900'
                      }`
                    }
                  >
                    {({ isActive }) => (
                      <>
                        <Icon name={item.icon} className={`size-[18px] shrink-0 ${
                          isActive ? 'text-blue-600' : 'text-neutral-400 group-hover:text-neutral-600'}`} />
                        <span className="truncate">{t(item.labelKey)}</span>
                        {isActive && <span aria-hidden className="ml-auto size-1.5 rounded-full bg-gold-500" />}
                      </>
                    )}
                  </NavLink>
                ))}
              </div>
            </div>
          ))}
        </nav>
        <div className="border-t border-neutral-100 px-5 py-4 text-[11px] leading-snug text-neutral-400">{t('app.tagline')}</div>
      </aside>

      {/* Main column */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-20 flex flex-wrap items-center gap-x-3 gap-y-2 border-b border-neutral-200/70
          bg-white/80 px-4 py-3 backdrop-blur-md sm:px-8">
          <button
            type="button"
            onClick={() => setNavOpen(true)}
            aria-label="Open menu"
            className="grid size-9 place-items-center rounded-[10px] border border-neutral-200 text-neutral-600 hover:bg-neutral-100 lg:hidden"
          >
            <Icon name="menu" className="size-[18px]" />
          </button>

          {/* Cycle selector chip — gold dot marks the annual-cycle context */}
          <div className="flex min-w-0 items-center gap-2">
            <label className="relative flex items-center rounded-full border border-neutral-200 bg-white py-1 pl-3 pr-1
              shadow-soft transition-colors focus-within:ring-4 focus-within:ring-gold-100 hover:border-neutral-300">
              <span aria-hidden className="size-2 shrink-0 rounded-full bg-gold-500 ring-4 ring-gold-100" />
              <span className="ml-2.5 hidden text-xs font-semibold text-neutral-500 sm:inline">{t('cycle.label')}</span>
              <select
                value={selected?.id ?? ''}
                onChange={(e) => select(Number(e.target.value))}
                className="max-w-56 cursor-pointer truncate appearance-none bg-transparent py-0.5 pl-2 pr-6 text-sm font-bold
                  text-neutral-900 focus:outline-none"
              >
                {selected === null && <option value="">—</option>}
                {cycles.map((cycle) => (
                  <option key={cycle.id} value={cycle.id}>
                    {cycleLabel(cycle)} · {t(`admin.statuses.${cycle.status}`)}
                  </option>
                ))}
              </select>
              <Icon name="chevronDown" className="pointer-events-none absolute right-2 size-3.5 text-neutral-400" />
            </label>
            {readOnly && selected && (
              <span className="rounded-full bg-warning-surface px-2.5 py-1 text-xs font-semibold text-warning">
                {t('cycle.readOnly', { status: t(`admin.statuses.${selected.status}`) })}
              </span>
            )}
          </div>

          <div className="ml-auto flex items-center gap-2 sm:gap-3">
            <label className="relative flex items-center rounded-[10px] text-neutral-500 hover:bg-neutral-100">
              <Icon name="globe" className="pointer-events-none absolute left-2.5 size-4" />
              <select
                value={i18n.language}
                onChange={(e) => void changeLanguage(e.target.value)}
                className="cursor-pointer appearance-none bg-transparent py-1.5 pl-8 pr-2.5 text-sm font-semibold text-neutral-600
                  focus:outline-none"
                aria-label="Language"
              >
                {LANGUAGES.map((lang) => (
                  <option key={lang.code} value={lang.code} title={lang.label}>
                    {lang.code.toUpperCase()}
                  </option>
                ))}
              </select>
            </label>

            <div ref={menuRef} className="relative">
              <button
                type="button"
                onClick={() => setMenuOpen((open) => !open)}
                aria-haspopup="menu"
                aria-expanded={menuOpen}
                className="flex items-center gap-2.5 rounded-full py-1 pl-1 pr-2 transition-colors hover:bg-neutral-100 md:pr-3"
              >
                <span className="grid size-8 place-items-center rounded-full bg-blue-600 text-xs font-bold text-white">
                  {initials}
                </span>
                <span className="hidden max-w-40 truncate text-sm font-semibold text-neutral-800 md:block">{user?.fullName}</span>
                <Icon name="chevronDown" className="hidden size-3.5 text-neutral-400 md:block" />
              </button>
              {menuOpen && (
                <div role="menu" className="animate-page-in absolute right-0 top-full z-30 mt-2 w-64 overflow-hidden
                  rounded-[var(--radius-md)] border border-neutral-200 bg-white shadow-float">
                  <div className="border-b border-neutral-100 px-4 py-3">
                    <div className="truncate text-sm font-bold text-neutral-900">{user?.fullName}</div>
                    <div className="mt-0.5 text-xs text-neutral-500">
                      {user?.roles.map((r) => t(`admin.roleNames.${r}`)).join(', ')}
                    </div>
                  </div>
                  <div className="p-1.5">
                    <NavLink to="/account/password" role="menuitem" onClick={() => setMenuOpen(false)}
                      className="flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-sm text-neutral-700 hover:bg-neutral-100">
                      <Icon name="key" className="size-4 text-neutral-400" />
                      {t('account.title')}
                    </NavLink>
                    <button type="button" role="menuitem" onClick={handleLogout}
                      className="flex w-full items-center gap-2.5 rounded-lg px-2.5 py-2 text-left text-sm text-neutral-700 hover:bg-neutral-100">
                      <Icon name="logout" className="size-4 text-neutral-400" />
                      {t('auth.logout')}
                    </button>
                  </div>
                </div>
              )}
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-[1400px] flex-1 px-4 py-6 sm:px-8 sm:py-8">
          {selected && (
            <p className="mb-6 flex items-center gap-2 text-xs text-neutral-500" role="status">
              <Icon name="info" className="size-4 shrink-0 text-gold-600" />
              {t('cycle.banner', { cycle: cycleLabel(selected), status: t(`admin.statuses.${selected.status}`) })}
            </p>
          )}
          {/* pages other than the dashboard are lazy chunks (App.tsx); the shell stays while one loads */}
          <Suspense fallback={<Spinner />}>
            <Outlet />
          </Suspense>
        </main>

        {/* EU co-funding acknowledgement — must stay visible on every screen */}
        <footer className="flex flex-wrap items-center gap-x-4 gap-y-2 border-t border-neutral-200/70 bg-white/60 px-4 py-3 sm:px-8">
          <img src="/eu-cofunded.png" alt="Co-funded by the European Union" className="h-9 w-auto" />
          <span className="text-[11px] text-neutral-500">{t('app.tagline')}</span>
        </footer>
      </div>
    </div>
  );
}
