import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { INBOX_PAGE_SIZE, useSubmissionMutations, useSubmissions } from './adminApi';
import { Button, EmptyState } from './components/ui';
import { Spinner } from '../site/components/Spinner';

export function InboxPage() {
  const { t } = useTranslation();
  const [page, setPage] = useState(0);
  const submissions = useSubmissions(page);
  const { setRead, remove } = useSubmissionMutations();
  const rows = submissions.data?.content ?? [];
  const pages = Math.max(1, Math.ceil((submissions.data?.totalElements ?? 0) / INBOX_PAGE_SIZE));

  // deleting the last message of the last page leaves nothing to show there
  useEffect(() => {
    if (submissions.data && page >= pages) setPage(pages - 1);
  }, [submissions.data, page, pages]);

  if (submissions.isLoading) return <Spinner />;

  return (
    <div>
      <h1 className="mb-5 admin-title">{t('admin.nav.inbox')}</h1>
      {rows.length === 0 ? (
        <EmptyState message={t('admin.common.empty')} />
      ) : (
        <div className="space-y-3">
          {rows.map((submission) => (
            <article key={submission.id}
              className={`rounded-xl border bg-white px-5 py-4 shadow-sm ${
                submission.read ? 'border-neutral-200' : 'border-gold-400'
              }`}>
              <header className="flex flex-wrap items-baseline gap-x-3 gap-y-1">
                {!submission.read && <span className="size-2 rounded-full bg-gold-500" aria-label="Unread" />}
                <span className="text-sm font-bold text-neutral-800">{submission.name}</span>
                <a href={`mailto:${submission.email}`} className="text-sm text-azure-500 hover:underline">{submission.email}</a>
                <time className="ml-auto text-xs text-neutral-400" dateTime={submission.createdAt}>
                  {new Date(submission.createdAt).toLocaleString('en-GB')}
                </time>
              </header>
              {submission.subject && <p className="mt-1 text-sm font-semibold text-blue-700">{submission.subject}</p>}
              <p className="mt-2 whitespace-pre-wrap text-sm text-neutral-700">{submission.message}</p>
              <footer className="mt-3 flex gap-2">
                <Button variant="ghost" loading={setRead.isPending}
                  onClick={() => setRead.mutate({ id: submission.id, read: !submission.read })}>
                  {submission.read ? 'Mark unread' : 'Mark read'}
                </Button>
                <Button variant="danger" onClick={() => {
                  if (window.confirm(t('admin.common.confirmDelete'))) remove.mutate(submission.id);
                }}>
                  {t('admin.common.delete')}
                </Button>
              </footer>
            </article>
          ))}
        </div>
      )}
      {pages > 1 && (
        <nav className="mt-5 flex items-center gap-3" aria-label="Inbox pages">
          <Button variant="ghost" disabled={page === 0} onClick={() => setPage(page - 1)}>
            {t('admin.common.newer')}
          </Button>
          <span className="text-sm text-neutral-500">{t('admin.common.pageOf', { page: page + 1, pages })}</span>
          <Button variant="ghost" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>
            {t('admin.common.older')}
          </Button>
        </nav>
      )}
    </div>
  );
}
