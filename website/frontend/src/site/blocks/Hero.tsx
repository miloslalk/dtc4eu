import type { CSSProperties } from 'react';
import { Link } from 'react-router-dom';
import { Container } from '../components/Container';
import { Kicker } from '../components/Kicker';
import { MediaImg } from '../components/MediaImg';
import { num, safeHref, str } from './helpers';

/** First screen: the headline alone, entering once on load. */
export function Hero({ payload }: { payload: Record<string, unknown> }) {
  const kicker = str(payload, 'kicker');
  const subheading = str(payload, 'subheading');
  const ctaLabel = str(payload, 'ctaLabel');
  const ctaHref = safeHref(str(payload, 'ctaHref'));
  const imageMediaId = num(payload, 'imageMediaId');
  const hasImage = imageMediaId !== null;
  const delay = (ms: number) => ({ '--d': `${ms}ms` }) as CSSProperties;

  return (
    <section className="relative -mt-[4.5rem] flex min-h-[78svh] items-center overflow-hidden pt-[4.5rem] lg:min-h-[100svh]">
      <div aria-hidden className="absolute inset-0 bg-[radial-gradient(ellipse_80%_60%_at_85%_10%,var(--blue-100),transparent_65%)]" />
      <div aria-hidden className="hero-grid absolute inset-0" />

      <Container className="relative grid items-center gap-12 py-20 lg:grid-cols-[1.25fr_1fr]">
        <div>
          {kicker && <div className="enter"><Kicker>{kicker}</Kicker></div>}
          <h1 className="enter max-w-4xl text-[2.6rem] font-extrabold leading-[1.02] tracking-[-0.035em] text-blue-900 sm:text-6xl lg:text-7xl"
            style={delay(80)}>
            {str(payload, 'heading')}
          </h1>
          {subheading && (
            <p className="enter mt-7 max-w-2xl text-lg leading-relaxed text-neutral-600 sm:text-xl"
              style={delay(160)}>
              {subheading}
            </p>
          )}
          {ctaLabel && ctaHref && (
            <div className="enter mt-10 flex flex-wrap gap-3" style={delay(240)}>
              <Link to={ctaHref} className="btn btn-primary">
                {ctaLabel}
                <span aria-hidden className="btn-arrow">→</span>
              </Link>
            </div>
          )}
        </div>
        <div className="enter" style={delay(200)}>
          {hasImage ? (
            <MediaImg mediaId={imageMediaId} className="aspect-[4/5] max-h-[34rem] shadow-[var(--shadow-lg)] ring-1 ring-neutral-900/5" />
          ) : (
            /* no hero photo in the CMS yet: the project mark in its rings */
            <div aria-hidden className="relative mx-auto hidden aspect-square w-full max-w-md place-items-center lg:grid">
              <span className="absolute inset-0 rounded-full border border-blue-200/60" />
              <span className="absolute inset-[12%] rounded-full border border-blue-200/80" />
              <span className="absolute inset-[24%] rounded-full bg-white shadow-[var(--shadow-lg)]" />
              <span className="absolute right-[13%] top-[13%] size-3 rounded-full bg-gold-500 ring-8 ring-gold-100" />
              <img src="/logo.png" alt="" className="relative w-[38%] object-contain mix-blend-multiply" />
            </div>
          )}
        </div>
      </Container>
    </section>
  );
}
