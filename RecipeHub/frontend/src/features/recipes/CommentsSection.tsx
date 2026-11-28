import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { EyeOff, Pencil, Trash2 } from 'lucide-react';
import { commentApi } from '../../api/endpoints';
import { errorMessage } from '../../api/client';
import type { Comment } from '../../types';
import { useAuth } from '../auth/AuthContext';
import { Button } from '../../components/ui/Button';
import { TextAreaField } from '../../components/ui/Field';
import { Avatar } from '../../components/ui/SafeImage';
import { ConfirmDialog } from '../../components/ui/Dialog';
import { ErrorState, Spinner } from '../../components/ui/Feedback';
import { Pagination } from '../../components/ui/Pagination';
import { useToast } from '../../components/ui/Toast';
import { timeAgo } from '../../utils/format';
import { ReportButton } from './ReportButton';

const MAX = 1000;

export function CommentsSection({ recipeId, published }: { recipeId: number; published: boolean }) {
  const { user, isAdmin } = useAuth();
  const qc = useQueryClient();
  const toast = useToast();
  const [page, setPage] = useState(0);
  const [body, setBody] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editBody, setEditBody] = useState('');
  const [toDelete, setToDelete] = useState<Comment | null>(null);

  const list = useQuery({ queryKey: ['comments', recipeId, page], queryFn: () => commentApi.list(recipeId, page) });
  const refresh = () => qc.invalidateQueries({ queryKey: ['comments', recipeId] });

  const create = useMutation({
    mutationFn: () => commentApi.create(recipeId, body.trim()),
    onSuccess: () => { setBody(''); setError(null); setPage(0); refresh(); },
    onError: (e) => setError(errorMessage(e)),
  });
  const update = useMutation({
    mutationFn: () => commentApi.update(editingId!, editBody.trim()),
    onSuccess: () => { setEditingId(null); refresh(); toast.success('Comment updated.'); },
    onError: (e) => toast.error(errorMessage(e)),
  });
  const remove = useMutation({
    mutationFn: (id: number) => commentApi.remove(id),
    onSuccess: () => { setToDelete(null); refresh(); toast.success('Comment deleted.'); },
    onError: (e) => toast.error(errorMessage(e)),
  });

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!body.trim()) return setError('Write something first.');
    if (body.length > MAX) return setError(`Comments can be at most ${MAX} characters.`);
    create.mutate();
  };

  return (
    <section aria-labelledby="comments-heading" className="card p-6">
      <h2 id="comments-heading" className="text-2xl">Comments {list.data ? <span className="text-base text-ink-500">({list.data.totalElements})</span> : null}</h2>

      {published && user && (
        <form onSubmit={submit} className="mt-4">
          <TextAreaField aria-label="Add a comment" placeholder="Ask a question or share a tip…" value={body} onChange={(e) => setBody(e.target.value)}
            rows={3} maxLength={MAX} error={error ?? undefined} hint={`${body.length}/${MAX}`} />
          <Button type="submit" size="sm" className="mt-2" loading={create.isPending}>Post comment</Button>
        </form>
      )}
      {published && !user && (
        <p className="mt-4 text-sm text-ink-700"><Link to="/login" className="font-medium text-forest-700 underline">Sign in</Link> to join the conversation.</p>
      )}

      <div className="mt-6">
        {list.isPending ? <Spinner label="Loading comments" /> : list.isError ? (
          <ErrorState message={errorMessage(list.error)} onRetry={() => list.refetch()} />
        ) : list.data.content.length === 0 ? (
          <p className="text-sm text-ink-500">No comments yet.</p>
        ) : (
          <ul className="space-y-5">
            {list.data.content.map((c) => (
              <li key={c.id} className="flex gap-3">
                <Avatar name={c.author.displayName} src={c.author.avatarUrl} size={32} />
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2 text-sm">
                    <Link to={`/users/${c.author.id}`} className="font-medium hover:underline">{c.author.displayName}</Link>
                    <span className="text-xs text-ink-500">{timeAgo(c.createdAt)}{c.edited ? ' · edited' : ''}</span>
                    {c.hidden && <span className="inline-flex items-center gap-1 text-xs text-red-600"><EyeOff className="h-3 w-3" aria-hidden />Hidden</span>}
                  </div>
                  {editingId === c.id ? (
                    <div className="mt-2">
                      <TextAreaField aria-label="Edit comment" value={editBody} onChange={(e) => setEditBody(e.target.value)} rows={2} maxLength={MAX} />
                      <div className="mt-2 flex gap-2">
                        <Button size="sm" onClick={() => update.mutate()} loading={update.isPending} disabled={!editBody.trim()}>Save</Button>
                        <Button size="sm" variant="ghost" onClick={() => setEditingId(null)}>Cancel</Button>
                      </div>
                    </div>
                  ) : (
                    <p className="mt-1 whitespace-pre-line break-words text-sm text-ink-700">{c.body}</p>
                  )}
                  <div className="mt-1.5 flex gap-4">
                    {c.mine && editingId !== c.id && (
                      <button onClick={() => { setEditingId(c.id); setEditBody(c.body); }} className="inline-flex items-center gap-1 text-xs text-ink-500 hover:text-forest-700">
                        <Pencil className="h-3 w-3" aria-hidden /> Edit
                      </button>
                    )}
                    {(c.mine || isAdmin) && (
                      <button onClick={() => setToDelete(c)} className="inline-flex items-center gap-1 text-xs text-ink-500 hover:text-red-600">
                        <Trash2 className="h-3 w-3" aria-hidden /> Delete
                      </button>
                    )}
                    {!c.mine && <ReportButton targetType="COMMENT" targetId={c.id} compact />}
                  </div>
                </div>
              </li>
            ))}
          </ul>
        )}
        {list.data && <Pagination page={page} totalPages={list.data.totalPages} onChange={setPage} />}
      </div>
      <ConfirmDialog open={!!toDelete} title="Delete comment?" message="This cannot be undone." confirmLabel="Delete" danger
        loading={remove.isPending} onCancel={() => setToDelete(null)} onConfirm={() => toDelete && remove.mutate(toDelete.id)} />
    </section>
  );
}
