import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, CheckCheck } from 'lucide-react';
import { notificationApi } from '../api/endpoints';
import { errorMessage } from '../api/client';
import { Button } from '../components/ui/Button';
import { EmptyState, ErrorState, Spinner } from '../components/ui/Feedback';
import { Pagination } from '../components/ui/Pagination';
import { useToast } from '../components/ui/Toast';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { timeAgo } from '../utils/format';

export default function NotificationsPage() {
  useDocumentTitle('Notifications');
  const qc = useQueryClient();
  const toast = useToast();
  const [page, setPage] = useState(0);

  const list = useQuery({ queryKey: ['notifications', 'list', page], queryFn: () => notificationApi.list(page) });

  const refresh = () => qc.invalidateQueries({ queryKey: ['notifications'] });
  const markRead = useMutation({ mutationFn: notificationApi.markRead, onSuccess: refresh, onError: (e) => toast.error(errorMessage(e)) });
  const markAll = useMutation({
    mutationFn: notificationApi.markAllRead,
    onSuccess: () => { refresh(); toast.success('All notifications marked as read'); },
    onError: (e) => toast.error(errorMessage(e)),
  });

  const items = list.data?.content ?? [];
  const hasUnread = items.some((n) => !n.read);

  return (
    <div className="container-page max-w-3xl py-10">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-4xl">Notifications</h1>
          <p className="mt-1 text-ink-500">Reviews, comments, favorites and moderation updates on your recipes.</p>
        </div>
        <Button variant="secondary" onClick={() => markAll.mutate()} loading={markAll.isPending} disabled={!hasUnread}>
          <CheckCheck className="h-4 w-4" aria-hidden /> Mark all as read
        </Button>
      </div>

      <div className="mt-8">
        {list.isPending ? (
          <Spinner label="Loading notifications" />
        ) : list.isError ? (
          <ErrorState message={errorMessage(list.error)} onRetry={() => list.refetch()} />
        ) : items.length === 0 ? (
          <EmptyState icon={<Bell className="h-6 w-6" aria-hidden />} title="You're all caught up"
            message="When someone reviews, comments on or saves one of your recipes, you'll see it here." />
        ) : (
          <ul className="card divide-y divide-cream-200">
            {items.map((n) => (
              <li key={n.id} className={`flex items-start gap-3 p-4 ${n.read ? '' : 'bg-terracotta-50/60'}`}>
                <span className={`mt-1.5 h-2 w-2 shrink-0 rounded-full ${n.read ? 'bg-transparent' : 'bg-terracotta-500'}`}
                  aria-hidden />
                <div className="min-w-0 flex-1">
                  <p className={`text-sm ${n.read ? 'text-ink-700' : 'font-medium text-ink-900'}`}>
                    {!n.read && <span className="sr-only">Unread: </span>}
                    {n.message}
                  </p>
                  <p className="mt-1 text-xs text-ink-500">{timeAgo(n.createdAt)}</p>
                </div>
                <div className="flex shrink-0 items-center gap-1">
                  {n.link && (
                    <Link to={n.link} onClick={() => { if (!n.read) markRead.mutate(n.id); }}
                      className="rounded-lg px-2.5 py-1.5 text-sm font-medium text-forest-700 hover:bg-cream-200">
                      View
                    </Link>
                  )}
                  {!n.read && (
                    <Button variant="ghost" size="sm" onClick={() => markRead.mutate(n.id)}>Mark read</Button>
                  )}
                </div>
              </li>
            ))}
          </ul>
        )}
        <Pagination page={page} totalPages={list.data?.totalPages ?? 0} onChange={setPage} />
      </div>
    </div>
  );
}
