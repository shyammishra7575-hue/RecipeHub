import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Sparkles } from 'lucide-react';
import { recipeApi } from '../api/endpoints';
import { ApiError, errorMessage } from '../api/client';
import { RecipeForm } from '../features/recipes/RecipeForm';
import { fromRecipe, toRecipeInput } from '../features/recipes/recipeSchema';
import { ErrorState, Spinner } from '../components/ui/Feedback';
import { useToast } from '../components/ui/Toast';
import type { FieldError } from '../types';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import NotFoundPage from './NotFoundPage';
import AccessDeniedPage from './AccessDeniedPage';

export function EditRecipePage() {
  useDocumentTitle('Edit recipe');
  const { id } = useParams();
  const recipeId = Number(id);
  const navigate = useNavigate();
  const toast = useToast();
  const qc = useQueryClient();
  const [serverErrors, setServerErrors] = useState<FieldError[]>([]);
  const q = useQuery({ queryKey: ['recipe', String(recipeId), 'edit'], queryFn: () => recipeApi.get(recipeId), enabled: Number.isInteger(recipeId), gcTime: 0 });

  if (!Number.isInteger(recipeId)) return <NotFoundPage what="recipe" />;
  if (q.isPending) return <Spinner label="Loading recipe" />;
  if (q.isError) {
    if (q.error instanceof ApiError && q.error.status === 404) return <NotFoundPage what="recipe" />;
    if (q.error instanceof ApiError && q.error.status === 403) return <AccessDeniedPage />;
    return <div className="container-page py-10"><ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /></div>;
  }
  const r = q.data;
  if (!r.canEdit) return <AccessDeniedPage message="Only the author can edit this recipe." />;

  return (
    <div className="container-page max-w-4xl py-10">
      <h1 className="text-4xl">Edit recipe</h1>
      <p className="mt-2 text-ink-500">Currently {r.status === 'PUBLISHED' ? 'published' : 'a private draft'}.</p>
      {r.aiGenerated && (
        <div className="mt-4 flex items-start gap-2 rounded-xl border border-violet-200 bg-violet-50 p-4 text-sm text-violet-900">
          <Sparkles className="mt-0.5 h-4 w-4 shrink-0" aria-hidden />
          This recipe started as an AI suggestion. Check quantities, times, temperatures and allergens before you publish it. It will stay labelled as AI-assisted.
        </div>
      )}
      <div className="mt-8">
        <RecipeForm defaultValues={fromRecipe(r)} serverErrors={serverErrors} onCancel={() => navigate(-1)}
          draftLabel={r.status === 'PUBLISHED' ? 'Save & unpublish' : 'Save draft'}
          publishLabel={r.status === 'PUBLISHED' ? 'Save changes' : 'Save & publish'}
          onSubmit={async (values, status) => {
            setServerErrors([]);
            try {
              const saved = await recipeApi.update(r.id, toRecipeInput(values, status, r.aiGenerated));
              qc.invalidateQueries({ queryKey: ['recipes'] });
              qc.invalidateQueries({ queryKey: ['recipe'] });
              toast.success(status === 'PUBLISHED' ? 'Recipe saved and published.' : 'Draft saved.');
              navigate(`/recipes/${saved.id}/${saved.slug}`);
            } catch (e) {
              if (e instanceof ApiError && e.fieldErrors.length) setServerErrors(e.fieldErrors);
              toast.error(errorMessage(e));
            }
          }} />
      </div>
    </div>
  );
}
