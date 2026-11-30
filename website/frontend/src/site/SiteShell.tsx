import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useNav, useSiteSettings } from '../lib/publicApi';
import { settingText } from '../lib/types';
import { safeHref } from './blocks/helpers';
import { Container } from './components/Container';

/**
 * Public marketing shell: transparent header that turns glassy on scroll,
 * CMS-driven nav with a full-screen phone menu, EU co-funding footer.
 */
export function SiteShell() {
  const { t } = useTranslation();
  const nav = useNav();
  const settings = useSiteSettings();
  const [menuOpen, setMenuOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 8);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  const items = nav.data ?? [];
  const toPath = (slug: string) => (slug === 'home' ? '/' : `/${slug}`);
  const platformUrl = safeHref(settingText(settings.data, 'platform', 'url'));
  const platformLabel = settingText(settings.data, 'platform', 'label') || 'Platform';

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    `relative rounded-full px-3.5 py-2 text-sm font-semibold transition-colors ${
      isActive ? 'bg-blue-50 text-blue-700' : 'text-neutral-600 hover:bg-neutral-100 hover:text-neutral-900'
    }`;

  useEffect(() => {
    document.body.style.overflow = menuOpen ? 'hidden' : '';
    return () => { document.body.style.overflow = ''; };
  }, [menuOpen]);

  return (
    <div className="flex min-h-screen flex-col">
      <a href="#main" className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-[60] focus:rounded-lg focus:bg-white focus:px-4 focus:py-2 focus:shadow-lg">
        {t('site.skipToContent')}
      </a>

      <header
        className={`sticky top-0 z-40 transition-[background-color,box-shadow,border-color] duration-300 ${
          scrolled || menuOpen
            ? 'border-b border-neutral-200/70 bg-white/80 backdrop-blur-xl'
            : 'border-b border-transparent bg-transparent'
        }`}
      >
        <Container className="flex h-[4.5rem] items-center gap-4">
          <Link to="/" className="flex items-center gap-3" onClick={() => setMenuOpen(false)}>
            <img src="/logo.png" alt="" className="size-11 rounded-xl bg-white object-contain p-0.5 ring-1 ring-neutral-200/80" />
            <span className="text-lg font-extrabold tracking-tight text-blue-800">DTC4EU</span>
          </Link>

          <nav className="ml-auto hidden items-center gap-1 lg:flex" aria-label="Main">
            {items.map((item) => (
              <NavLink key={item.slug} to={toPath(item.slug)} end={item.slug === 'home'} className={navLinkClass}>
                {item.label}
              </NavLink>
            ))}
            {platformUrl && (
              <a href={platformUrl} target="_blank" rel="noreferrer" className="btn btn-primary ml-3 !min-h-0 !py-2.5">
                {platformLabel}
                <span aria-hidden className="btn-arrow text-xs">↗</span>
              </a>
            )}
          </nav>

          <button
            type="button"
            onClick={() => setMenuOpen((open) => !open)}
            aria-label={menuOpen ? t('site.close') : t('site.menu')}
            aria-expanded={menuOpen}
            className="ml-auto grid size-11 place-items-center rounded-full text-neutral-800 hover:bg-neutral-100 lg:hidden"
          >
            <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth={1.8} strokeLinecap="round" aria-hidden>
              <path d={menuOpen ? 'M6 6l12 12M18 6 6 18' : 'M4 8h16M4 16h16'} />
            </svg>
          </button>
        </Container>
      </header>

      {menuOpen && (
        <nav className="fixed inset-x-0 bottom-0 top-[4.5rem] z-30 overflow-y-auto bg-white lg:hidden" aria-label="Main">
          <Container className="flex flex-col py-6">
            {items.map((item) => (
              <NavLink
                key={item.slug}
                to={toPath(item.slug)}
                end={item.slug === 'home'}
                onClick={() => setMenuOpen(false)}
                className={({ isActive }) =>
                  `border-b border-neutral-100 py-4 text-2xl font-bold tracking-tight ${
                    isActive ? 'text-blue-600' : 'text-neutral-900'
                  }`
                }
              >
                {item.label}
              </NavLink>
            ))}
            {platformUrl && (
              <a href={platformUrl} target="_blank" rel="noreferrer" onClick={() => setMenuOpen(false)}
                className="btn btn-primary mt-8 w-full">
                {platformLabel} <span aria-hidden>↗</span>
              </a>
            )}
          </Container>
        </nav>
      )}

      <main id="main" className="flex-1">
        <Outlet />
      </main>

      <footer className="bg-blue-900 text-blue-100">
        <Container className="grid gap-12 py-16 sm:grid-cols-2 lg:grid-cols-[1.4fr_1fr_1.2fr]">
          <div>
            <div className="flex items-center gap-3">
              <img src="/logo.png" alt="" className="size-11 rounded-xl bg-white object-contain p-1" />
              <span className="text-lg font-extrabold tracking-tight text-white">DTC4EU</span>
            </div>
            <p className="mt-5 max-w-xs text-sm leading-relaxed text-blue-200">
              {settingText(settings.data, 'footer', 'tagline')}
            </p>
          </div>
          <div>
            <p className="mb-4 text-xs font-bold uppercase tracking-[0.16em] text-blue-300">Pages</p>
            <ul className="space-y-1">
              {items.map((item) => (
                <li key={item.slug}>
                  <Link to={toPath(item.slug)} className="inline-flex min-h-9 items-center text-sm text-blue-100 transition-colors hover:text-white">
                    <span className="link-draw">{item.label}</span>
                  </Link>
                </li>
              ))}
              {platformUrl && (
                <li>
                  <a href={platformUrl} target="_blank" rel="noreferrer"
                    className="inline-flex min-h-9 items-center text-sm font-bold text-gold-400 transition-colors hover:text-gold-300">
                    <span className="link-draw">{platformLabel}</span>&nbsp;↗
                  </a>
                </li>
              )}
            </ul>
          </div>
          <div className="sm:col-span-2 lg:col-span-1">
            {/* EU emblem must sit on a light background when the surround is coloured */}
            <span className="inline-block rounded-xl bg-white px-3 py-2.5">
              <img
                src="/eu-cofunded.png"
                alt={settingText(settings.data, 'eu', 'fundingStatement') || 'Co-funded by the European Union'}
                className="h-12 w-auto"
              />
            </span>
            <p className="mt-5 text-xs leading-relaxed text-blue-300">
              {settingText(settings.data, 'eu', 'disclaimer')}
            </p>
          </div>
        </Container>
        <div className="border-t border-white/10">
          <Container className="flex flex-wrap items-center justify-between gap-2 py-5 text-xs text-blue-300">
            <span>© {new Date().getFullYear()} {settingText(settings.data, 'footer', 'copyright')}</span>
            <Link to="/admin" className="transition-colors hover:text-white">{t('site.adminLink')}</Link>
          </Container>
        </div>
      </footer>
    </div>
  );
}
