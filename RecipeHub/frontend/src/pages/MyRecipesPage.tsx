import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Eye, EyeOff, NotebookPen, Pencil, Plus, Trash2 } from 'lucide-react';
import { recipeApi } from '../api/endpoints';
import { errorMessage } from '../api/client';
import type { RecipeSummary } from '../types';
import { Button } from '../components/ui/Button';
import { Badge } from '../components/ui/Chip';
import { SafeImage } from '../components/ui/SafeImage';
import { ConfirmDialog } from '../components/ui/Dialog';
import { EmptyState, ErrorState, Spinner } from '../components/ui/Feedback';
import { Pagination } from '../components/ui/Pagination';
import { useToast } from '../components/ui/Toast';
import { formatDate, formatMinutes } from '../utils/format';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

export function MyRecipesPage() {
  useDocumentTitle('My recipes');
  const navigate = useNavigate();
  const toast = useToast();
  const qc = useQueryClient();
  const [page, setPage] = useState(0);
  const [toDelete, setToDelete] = useState<RecipeSummary | null>(null);
  const q = useQuery({ queryKey: ['recipes', 'mine', page], queryFn: () => recipeApi.mine(page) });

  const refresh = () => qc.invalidateQueries({ queryKey: ['recipes'] });
  const toggle = useMutation({
    mutationFn: (r: RecipeSummary) => (r.status === 'PUBLISHED' ? recipeApi.unpublish(r.id) : recipeApi.publish(r.id)),
    onSuccess: (r) => { toast.success(r.status === 'PUBLISHED' ? 'Recipe published.' : 'Recipe moved to drafts.'); refresh(); qc.invalidateQueries({ queryKey: ['recipe'] }); },
    onError: (e) => toast.error(errorMessage(e)),
  });
  const del = useMutation({
    mutationFn: (id: number) => recipeApi.remove(id),
    onSuccess: () => { toast.success('Recipe deleted.'); setToDelete(null); refresh(); },
    onError: (e) => toast.error(errorMessage(e)),
  });

  return (
    <div className="container-page py-10">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-4xl">My recipes</h1>
          <p className="mt-1 text-ink-500">Drafts are only visible to you.</p>
        </div>
        <Button onClick={() => navigate('/recipes/new')}><Plus className="h-4 w-4" aria-hidden />New recipe</Button>
      </div>
      <div className="mt-8">
        {q.isPending ? <Spinner label="Loading your recipes" /> : q.isError ? (
          <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} />
        ) : q.data.content.length === 0 ? (
          <EmptyState icon={<NotebookPen className="h-6 w-6" />} title="You haven't written any recipes yet"
            message="Share a family favorite or save a draft to finish later."
            action={<Button onClick={() => navigate('/recipes/new')}>Write your first recipe</Button>} />
        ) : (
          <>
            <ul className="card divide-y divide-cream-200">
              {q.data.content.map((r) => (
                <li key={r.id} className="flex flex-col gap-4 p-4 sm:flex-row sm:items-center">
                  <SafeImage src={r.imageUrl} alt="" className="h-20 w-full shrink-0 rounded-xl sm:w-28" />
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <Link to={`/recipes/${r.id}/${r.slug}`} className="truncate font-display text-lg hover:underline">{r.title}</Link>
                      <Badge tone={r.status === 'PUBLISHED' ? 'green' : 'neutral'}>{r.status === 'PUBLISHED' ? 'Published' : 'Draft'}</Badge>
                      {r.hidden && <Badge tone="red">Hidden by moderator</Badge>}
                      {r.aiGenerated && <Badge tone="purple">AI-assisted</Badge>}
                    </div>
                    <p className="mt-1 text-sm text-ink-500">
                      {formatMinutes(r.totalMinutes)} · {r.reviewCount} reviews · {r.favoriteCount} saves · created {formatDate(r.createdAt)}
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <Button size="sm" variant="secondary" onClick={() => navigate(`/recipes/${r.id}/edit`)}><Pencil className="h-3.5 w-3.5" aria-hidden />Edit</Button>
                    <Button size="sm" variant="secondary" loading={toggle.isPending && toggle.variables?.id === r.id} onClick={() => toggle.mutate(r)}>
                      {r.status === 'PUBLISHED' ? <><EyeOff className="h-3.5 w-3.5" aria-hidden />Unpublish</> : <><Eye className="h-3.5 w-3.5" aria-hidden />Publish</>}
                    </Button>
                    <Button size="sm" variant="ghost" className="text-red-600" onClick={() => setToDelete(r)} aria-label={`Delete ${r.title}`}>
                      <Trash2 className="h-3.5 w-3.5" aria-hidden />Delete
                    </Button>
                  </div>
                </li>
              ))}
            </ul>
            <Pagination page={page} totalPages={q.data.totalPages} onChange={setPage} />
          </>
        )}
      </div>
      <ConfirmDialog open={!!toDelete} title="Delete this recipe?" danger confirmLabel="Delete permanently" loading={del.isPending}
        message={<>This permanently deletes <strong>{toDelete?.title}</strong> along with its reviews, comments and favorites.</>}
        onCancel={() => setToDelete(null)} onConfirm={() => toDelete && del.mutate(toDelete.id)} />
    </div>
  );
}
