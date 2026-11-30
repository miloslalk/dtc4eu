import { Link } from 'react-router-dom';
import { Container } from '../components/Container';
import { safeHref, str } from './helpers';

export function Cta({ payload }: { payload: Record<string, unknown> }) {
  const bodyHtml = str(payload, 'bodyHtml');
  return (
    <section className="py-20 sm:py-28">
      <Container>
        <div className="relative overflow-hidden rounded-[28px] bg-blue-600 px-7 py-14 text-white sm:px-14 sm:py-20">
          <div aria-hidden className="absolute inset-0 bg-[radial-gradient(ellipse_60%_80%_at_100%_0%,var(--azure-500),transparent_70%)] opacity-60" />
          <div className="relative flex flex-col gap-8 lg:flex-row lg:items-end lg:justify-between">
            <div className="max-w-2xl">
              <h2 className="text-3xl font-extrabold leading-[1.1] tracking-tight sm:text-5xl">{str(payload, 'heading')}</h2>
              {bodyHtml && (
                /* Safe: sanitized server-side */
                <div
                  className="mt-5 text-lg leading-relaxed text-blue-50 [&_a]:text-gold-300 [&_a]:underline"
                  dangerouslySetInnerHTML={{ __html: bodyHtml }}
                />
              )}
            </div>
            <Link to={safeHref(str(payload, 'buttonHref')) || '#'} className="btn btn-light shrink-0 self-start lg:self-auto">
              {str(payload, 'buttonLabel')}
              <span aria-hidden className="btn-arrow">→</span>
            </Link>
          </div>
        </div>
      </Container>
    </section>
  );
}
