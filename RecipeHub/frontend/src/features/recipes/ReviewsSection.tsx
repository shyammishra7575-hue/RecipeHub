import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pencil, Trash2 } from 'lucide-react';
import { reviewApi } from '../../api/endpoints';
import { errorMessage } from '../../api/client';
import type { Review } from '../../types';
import { useAuth } from '../auth/AuthContext';
import { RatingInput, RatingStars } from '../../components/ui/Rating';
import { Button } from '../../components/ui/Button';
import { TextAreaField } from '../../components/ui/Field';
import { Avatar } from '../../components/ui/SafeImage';
import { ConfirmDialog } from '../../components/ui/Dialog';
import { ErrorState, Spinner } from '../../components/ui/Feedback';
import { Pagination } from '../../components/ui/Pagination';
import { useToast } from '../../components/ui/Toast';
import { timeAgo } from '../../utils/format';
import { ReportButton } from './ReportButton';

interface Props {
  recipeId: number;
  isAuthor: boolean;
  published: boolean;
}

export function ReviewsSection({ recipeId, isAuthor, published }: Props) {
  const { user, isAdmin } = useAuth();
  const qc = useQueryClient();
  const toast = useToast();
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<Review | null>(null);
  const [rating, setRating] = useState(0);
  const [body, setBody] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [toDelete, setToDelete] = useState<Review | null>(null);

  const stats = useQuery({ queryKey: ['reviews', recipeId, 'stats'], queryFn: () => reviewApi.stats(recipeId) });
  const list = useQuery({ queryKey: ['reviews', recipeId, page], queryFn: () => reviewApi.list(recipeId, page) });
  const mine = list.data?.content.find((r) => r.mine);

  const refresh = () => {
    qc.invalidateQueries({ queryKey: ['reviews', recipeId] });
    qc.invalidateQueries({ queryKey: ['recipe'] });
  };

  const save = useMutation({
    mutationFn: () => (editing ? reviewApi.update(editing.id, rating, body.trim() || undefined) : reviewApi.create(recipeId, rating, body.trim() || undefined)),
    onSuccess: () => {
      toast.success(editing ? 'Review updated.' : 'Thanks for your review!');
      setEditing(null); setRating(0); setBody(''); setFormError(null);
      refresh();
    },
    onError: (e) => setFormError(errorMessage(e)),
  });
  const remove = useMutation({
    mutationFn: (id: number) => reviewApi.remove(id),
    onSuccess: () => { toast.success('Review deleted.'); setToDelete(null); refresh(); },
    onError: (e) => toast.error(errorMessage(e)),
  });

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    if (rating < 1) return setFormError('Choose a rating from 1 to 5 stars.');
    if (body.length > 2000) return setFormError('Reviews can be at most 2000 characters.');
    save.mutate();
  };

  const startEdit = (r: Review) => { setEditing(r); setRating(r.rating); setBody(r.body ?? ''); setFormError(null); };
  const showForm = published && user && !isAuthor && (!mine || editing);

  return (
    <section aria-labelledby="reviews-heading" className="card p-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <h2 id="reviews-heading" className="text-2xl">Ratings &amp; reviews</h2>
        {stats.data && <RatingStars value={Number(stats.data.average)} count={stats.data.count} size="md" />}
      </div>

      {stats.data && stats.data.count > 0 && stats.data.histogram && (
        <div className="mt-4 max-w-sm space-y-1" aria-label="Rating distribution">
          {[5, 4, 3, 2, 1].map((n) => {
            const c = Number(stats.data!.histogram?.[String(n)] ?? 0);
            const pct = stats.data!.count ? Math.round((c / stats.data!.count) * 100) : 0;
            return (
              <div key={n} className="flex items-center gap-2 text-xs text-ink-500">
                <span className="w-3">{n}</span>
                <div className="h-2 flex-1 overflow-hidden rounded-full bg-cream-200">
                  <div className="h-full rounded-full bg-terracotta-500" style={{ width: `${pct}%` }} />
                </div>
                <span className="w-8 text-right">{c}</span>
              </div>
            );
          })}
        </div>
      )}

      {showForm && (
        <form onSubmit={submit} className="mt-6 rounded-xl bg-cream-50 p-4 ring-1 ring-cream-200">
          <p className="mb-2 text-sm font-medium">{editing ? 'Edit your review' : 'Rate this recipe'}</p>
          <RatingInput value={rating} onChange={setRating} disabled={save.isPending} />
          <div className="mt-3">
            <TextAreaField aria-label="Review text (optional)" placeholder="How did it turn out? (optional)" value={body}
              onChange={(e) => setBody(e.target.value)} maxLength={2000} rows={3} />
          </div>
          {formError && <p role="alert" className="mt-2 text-sm text-red-600">{formError}</p>}
          <div className="mt-3 flex gap-2">
            <Button type="submit" size="sm" loading={save.isPending}>{editing ? 'Save changes' : 'Post review'}</Button>
            {editing && <Button size="sm" variant="ghost" onClick={() => { setEditing(null); setRating(0); setBody(''); }}>Cancel</Button>}
          </div>
        </form>
      )}
      {!user && published && (
        <p className="mt-6 rounded-xl bg-cream-50 p-4 text-sm text-ink-700 ring-1 ring-cream-200">
          <Link to="/login" className="font-medium text-forest-700 underline">Sign in</Link> to rate and review this recipe.
        </p>
      )}
      {user && isAuthor && <p className="mt-4 text-sm text-ink-500">You can't review your own recipe.</p>}

      <div className="mt-6">
        {list.isPending ? <Spinner label="Loading reviews" /> : list.isError ? (
          <ErrorState message={errorMessage(list.error)} onRetry={() => list.refetch()} />
        ) : list.data.content.length === 0 ? (
          <p className="text-sm text-ink-500">No reviews yet. Be the first to share how it went.</p>
        ) : (
          <ul className="divide-y divide-cream-200">
            {list.data.content.map((r) => (
              <li key={r.id} className="py-4">
                <div className="flex items-start gap-3">
                  <Avatar name={r.author.displayName} src={r.author.avatarUrl} size={36} />
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
                      <Link to={`/users/${r.author.id}`} className="text-sm font-medium hover:underline">{r.author.displayName}</Link>
                      <RatingStars value={r.rating} />
                      <span className="text-xs text-ink-500">{timeAgo(r.createdAt)}</span>
                    </div>
                    {r.body && <p className="mt-1.5 whitespace-pre-line break-words text-sm text-ink-700">{r.body}</p>}
                    <div className="mt-2 flex gap-4">
                      {r.mine && (
                        <button onClick={() => startEdit(r)} className="inline-flex items-center gap-1 text-xs text-ink-500 hover:text-forest-700">
                          <Pencil className="h-3 w-3" aria-hidden /> Edit
                        </button>
                      )}
                      {(r.mine || isAdmin) && (
                        <button onClick={() => setToDelete(r)} className="inline-flex items-center gap-1 text-xs text-ink-500 hover:text-red-600">
                          <Trash2 className="h-3 w-3" aria-hidden /> Delete
                        </button>
                      )}
                      {!r.mine && <ReportButton targetType="REVIEW" targetId={r.id} compact />}
                    </div>
                  </div>
                </div>
              </li>
            ))}
          </ul>
        )}
        {list.data && <Pagination page={page} totalPages={list.data.totalPages} onChange={setPage} />}
      </div>

      <ConfirmDialog open={!!toDelete} title="Delete review?" message="This permanently removes the review and updates the recipe's rating."
        confirmLabel="Delete" danger loading={remove.isPending} onCancel={() => setToDelete(null)} onConfirm={() => toDelete && remove.mutate(toDelete.id)} />
    </section>
  );
}
