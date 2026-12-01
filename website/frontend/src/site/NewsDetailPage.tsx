import { useEffect } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useNewsDetail } from '../lib/publicApi';
import { mediaUrl } from '../lib/types';
import { Container } from './components/Container';
import { Spinner } from './components/Spinner';
import { NotFound } from './NotFound';

export function NewsDetailPage() {
  const { slug = '' } = useParams();
  const { t } = useTranslation();
  const post = useNewsDetail(slug);

  useEffect(() => {
    if (post.data) {
      document.title = `${post.data.title} — DTC4EU`;
    }
  }, [post.data]);

  if (post.isLoading) {
    return <Spinner label={t('site.loading')} />;
  }
  if (post.isError || !post.data) {
    return <NotFound />;
  }

  const cover = mediaUrl(post.data.coverMediaId);

  return (
    <article className="py-16 sm:py-24">
      <Container className="max-w-3xl">
        <Link to="/resources" className="link-draw text-sm font-semibold text-azure-500">
          ← {t('site.backToNews')}
        </Link>
        <p className="mt-10 text-xs font-bold uppercase tracking-[0.18em] text-blue-600">{t('site.news')}</p>
        <h1 className="mt-3 text-4xl font-extrabold leading-[1.08] tracking-tight text-neutral-900 sm:text-5xl">{post.data.title}</h1>
        {post.data.publishedAt && (
          <time dateTime={post.data.publishedAt} className="mt-4 block text-sm text-neutral-500 tabular-nums">
            {new Date(post.data.publishedAt).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' })}
          </time>
        )}
        {cover && <img src={cover} alt="" className="mt-10 w-full rounded-[var(--radius-lg)] object-cover" />}
        {/* Safe: sanitized server-side */}
        <div className="cms-prose mt-10 text-[1.08rem]" dangerouslySetInnerHTML={{ __html: post.data.bodyHtml }} />
      </Container>
    </article>
  );
}
