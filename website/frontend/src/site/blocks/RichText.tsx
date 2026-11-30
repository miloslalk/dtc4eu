import { Container } from '../components/Container';
import { SectionHeading } from '../components/SectionHeading';
import { str } from './helpers';

export function RichText({ payload }: { payload: Record<string, unknown> }) {
  const heading = str(payload, 'heading');
  return (
    <section className="py-20 sm:py-28">
      <Container className="grid gap-x-16 lg:grid-cols-[1fr_1.6fr]">
        {heading ? <SectionHeading>{heading}</SectionHeading> : <span />}
        {/* Safe: the CMS backend sanitizes every HTML payload on write */}
        <div className="cms-prose max-w-2xl text-[1.08rem]" dangerouslySetInnerHTML={{ __html: str(payload, 'bodyHtml') }} />
      </Container>
    </section>
  );
}
