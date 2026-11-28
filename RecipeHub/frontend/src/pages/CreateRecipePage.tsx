import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { recipeApi } from '../api/endpoints';
import { ApiError, errorMessage } from '../api/client';
import { RecipeForm } from '../features/recipes/RecipeForm';
import { emptyRecipe, toRecipeInput } from '../features/recipes/recipeSchema';
import { useToast } from '../components/ui/Toast';
import type { FieldError } from '../types';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

export function CreateRecipePage() {
  useDocumentTitle('New recipe');
  const navigate = useNavigate();
  const toast = useToast();
  const qc = useQueryClient();
  const [serverErrors, setServerErrors] = useState<FieldError[]>([]);

  return (
    <div className="container-page max-w-4xl py-10">
      <h1 className="text-4xl">Share a recipe</h1>
      <p className="mt-2 text-ink-500">Save a draft any time. Drafts are private until you publish.</p>
      <div className="mt-8">
        <RecipeForm defaultValues={emptyRecipe} serverErrors={serverErrors} onCancel={() => navigate(-1)}
          onSubmit={async (values, status) => {
            setServerErrors([]);
            try {
              const created = await recipeApi.create(toRecipeInput(values, status));
              qc.invalidateQueries({ queryKey: ['recipes'] });
              toast.success(status === 'PUBLISHED' ? 'Recipe published!' : 'Draft saved.');
              navigate(`/recipes/${created.id}/${created.slug}`);
            } catch (e) {
              if (e instanceof ApiError && e.fieldErrors.length) setServerErrors(e.fieldErrors);
              toast.error(errorMessage(e));
            }
          }} />
      </div>
    </div>
  );
}
