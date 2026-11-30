import { Container } from '../components/Container';
import { SectionHeading } from '../components/SectionHeading';
import { items, str } from './helpers';

export function Cards({ payload }: { payload: Record<string, unknown> }) {
  const heading = str(payload, 'heading');
  const cards = items(payload);
  return (
    <section className="border-y border-neutral-200/70 bg-white py-20 sm:py-28">
      <Container>
        {heading && <SectionHeading>{heading}</SectionHeading>}
        <div className="grid gap-px overflow-hidden rounded-[var(--radius-lg)] border border-neutral-200 bg-neutral-200 sm:grid-cols-2 lg:grid-cols-3">
          {cards.map((card, index) => (
            <article key={index} className="flex flex-col bg-white p-8 transition-colors hover:bg-neutral-50">
              <span aria-hidden className="mb-10 font-mono text-sm font-semibold text-blue-400">
                {str(card, 'icon') || String(index + 1).padStart(2, '0')}
              </span>
              <h3 className="mb-3 text-xl font-bold tracking-tight text-neutral-900">{str(card, 'title')}</h3>
              {/* Safe: sanitized server-side */}
              <div className="cms-prose text-[0.95rem] text-neutral-600" dangerouslySetInnerHTML={{ __html: str(card, 'bodyHtml') }} />
            </article>
          ))}
        </div>
      </Container>
    </section>
  );
}
