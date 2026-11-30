import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useNews } from '../../lib/publicApi';
import { mediaUrl } from '../../lib/types';
import { Container } from '../components/Container';
import { PlaceholderImage } from '../components/PlaceholderImage';
import { SectionHeading } from '../components/SectionHeading';
import { num, str } from './helpers';

export function NewsList({ payload }: { payload: Record<string, unknown> }) {
  const { t } = useTranslation();
  const heading = str(payload, 'heading');
  const limit = num(payload, 'limit') ?? 6;
  const news = useNews(limit);

  const posts = news.data ?? [];

  return (
    <section className="border-y border-neutral-200/70 bg-white py-20 sm:py-28">
      <Container>
        {heading && <SectionHeading>{heading}</SectionHeading>}
        {posts.length === 0 ? (
          <p className="text-sm text-neutral-500">{t('site.noNews')}</p>
        ) : (
          <div className="grid gap-x-8 gap-y-12 sm:grid-cols-2 lg:grid-cols-3">
            {posts.map((post) => {
              const cover = mediaUrl(post.coverMediaId);
              return (
                <article key={post.slug} className="group relative flex flex-col">
                  <div className="overflow-hidden rounded-[var(--radius-lg)] ring-1 ring-neutral-900/5">
                    {cover ? (
                      <img src={cover} alt="" loading="lazy" className="zoom-img aspect-[3/2] w-full object-cover" />
                    ) : (
                      <PlaceholderImage className="zoom-img aspect-[3/2] min-h-0 rounded-none" />
                    )}
                  </div>
                  {post.publishedAt && (
                    <time dateTime={post.publishedAt} className="mt-5 text-sm font-medium text-neutral-500 tabular-nums">
                      {new Date(post.publishedAt).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' })}
                    </time>
                  )}
                  <h3 className="mt-2 text-xl font-bold leading-snug tracking-tight text-neutral-900">
                    {/* the link covers the whole card */}
                    <Link to={`/news/${post.slug}`}
                      className="link-draw after:absolute after:inset-0 after:content-[''] focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-gold-500">
                      {post.title}
                    </Link>
                  </h3>
                  {post.excerpt && <p className="mt-3 text-[0.95rem] leading-relaxed text-neutral-600">{post.excerpt}</p>}
                  <span aria-hidden className="mt-4 inline-flex items-center gap-1.5 text-sm font-bold text-azure-500">
                    {t('site.readMore')}
                    <span className="transition-transform group-hover:translate-x-1">→</span>
                  </span>
                </article>
              );
            })}
          </div>
        )}
      </Container>
    </section>
  );
}
