import { Container } from '../components/Container';
import { SectionHeading } from '../components/SectionHeading';
import { mediaUrl } from '../../lib/types';
import { items, num, str } from './helpers';

export function Downloads({ payload }: { payload: Record<string, unknown> }) {
  const heading = str(payload, 'heading');
  return (
    <section className="py-20 sm:py-28">
      <Container>
        {heading && <SectionHeading>{heading}</SectionHeading>}
        <ul className="divide-y divide-neutral-200 border-y border-neutral-200">
          {items(payload).map((item, index) => {
            const url = mediaUrl(num(item, 'mediaId'));
            return (
              <li key={index}>
                <a
                  href={url ?? '#'}
                  target="_blank"
                  rel="noreferrer"
                  className="group flex items-center gap-5 py-5 transition-colors hover:bg-white sm:px-4"
                >
                  <span aria-hidden className="grid size-11 shrink-0 place-items-center rounded-xl bg-blue-50 text-blue-600">
                    <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth={1.75} strokeLinecap="round" strokeLinejoin="round">
                      <path d="M14 3H7a1 1 0 0 0-1 1v16a1 1 0 0 0 1 1h10a1 1 0 0 0 1-1V7zM14 3v4h4M12 11v6M9 14l3 3 3-3" />
                    </svg>
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="link-draw font-bold text-neutral-900">{str(item, 'title')}</span>
                    {str(item, 'description') && (
                      <span className="mt-0.5 block text-sm text-neutral-500">{str(item, 'description')}</span>
                    )}
                  </span>
                  <span aria-hidden className="text-neutral-400 transition-transform group-hover:translate-x-1 group-hover:text-blue-600">→</span>
                </a>
              </li>
            );
          })}
        </ul>
      </Container>
    </section>
  );
}
