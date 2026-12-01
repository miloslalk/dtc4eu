import { Container } from '../components/Container';
import { MediaImg } from '../components/MediaImg';
import { SectionHeading } from '../components/SectionHeading';
import { num, str } from './helpers';

export function ImageText({ payload }: { payload: Record<string, unknown> }) {
  const imageLeft = str(payload, 'imageSide') === 'LEFT';
  return (
    <section className="py-20 sm:py-28">
      <Container className="grid items-center gap-12 lg:grid-cols-2 lg:gap-16">
        <div className={imageLeft ? 'lg:order-2' : ''}>
          <SectionHeading>{str(payload, 'heading')}</SectionHeading>
          {/* Safe: the CMS backend sanitizes every HTML payload on write */}
          <div className="cms-prose -mt-4 text-[1.05rem] sm:-mt-8" dangerouslySetInnerHTML={{ __html: str(payload, 'bodyHtml') }} />
        </div>
        <div className={imageLeft ? 'lg:order-1' : ''}>
          <MediaImg mediaId={num(payload, 'imageMediaId')} className="aspect-[4/3] ring-1 ring-neutral-900/5" />
        </div>
      </Container>
    </section>
  );
}
