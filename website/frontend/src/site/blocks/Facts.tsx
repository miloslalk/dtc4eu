import { Container } from '../components/Container';
import { items, str } from './helpers';

/** "Project at a glance" — the one deep-blue brand band, facts on hairlines. */
export function Facts({ payload }: { payload: Record<string, unknown> }) {
  const heading = str(payload, 'heading');
  return (
    <section className="bg-blue-900 py-20 text-white sm:py-28">
      <Container>
        {heading && (
          <h2 className="mb-12 max-w-2xl text-3xl font-extrabold leading-[1.1] tracking-tight sm:mb-16 sm:text-[2.6rem]">
            {heading}
          </h2>
        )}
        <dl className="grid gap-x-10 sm:grid-cols-2 lg:grid-cols-3">
          {items(payload).map((fact, index) => (
            <div key={index} className="border-t border-white/15 py-6">
              <dt className="text-xs font-bold uppercase tracking-[0.16em] text-gold-400">{str(fact, 'label')}</dt>
              <dd className="mt-3 text-xl font-semibold leading-snug tracking-tight text-white tabular-nums">{str(fact, 'value')}</dd>
            </div>
          ))}
        </dl>
      </Container>
    </section>
  );
}
