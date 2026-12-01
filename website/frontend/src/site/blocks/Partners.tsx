import { Container } from '../components/Container';
import { SectionHeading } from '../components/SectionHeading';
import { mediaUrl } from '../../lib/types';
import { items, num, safeHref, str } from './helpers';

export function Partners({ payload }: { payload: Record<string, unknown> }) {
  const heading = str(payload, 'heading');
  return (
    <section className="py-20 sm:py-28">
      <Container>
        {heading && <SectionHeading>{heading}</SectionHeading>}
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {items(payload).map((partner, index) => {
            const name = str(partner, 'name');
            const url = safeHref(str(partner, 'url'));
            const logo = mediaUrl(num(partner, 'logoMediaId'));
            const body = (
              <div className={`group card flex h-full items-center gap-4 p-5 ${url ? 'lift' : ''}`}>
                {logo ? (
                  <img src={logo} alt="" className="size-14 shrink-0 rounded-xl object-contain grayscale transition duration-300 group-hover:grayscale-0" loading="lazy" />
                ) : (
                  <span
                    aria-hidden
                    className="flex size-14 shrink-0 items-center justify-center rounded-xl bg-blue-50 text-lg font-extrabold text-blue-600"
                  >
                    {name.charAt(0) || '?'}
                  </span>
                )}
                <span>
                  <span className="block font-bold leading-snug text-neutral-900">{name}</span>
                  {str(partner, 'country') && (
                    <span className="mt-1 block text-sm text-neutral-500">{str(partner, 'country')}</span>
                  )}
                </span>
              </div>
            );
            return (
              <div key={index} className="h-full">
                {url ? (
                  <a href={url} target="_blank" rel="noreferrer" className="block h-full">{body}</a>
                ) : (
                  <div className="h-full">{body}</div>
                )}
              </div>
            );
          })}
        </div>
      </Container>
    </section>
  );
}
