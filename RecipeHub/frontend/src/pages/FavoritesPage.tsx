import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Heart } from 'lucide-react';
import { favoriteApi } from '../api/endpoints';
import { errorMessage } from '../api/client';
import { RecipeGrid } from '../components/recipes/RecipeCard';
import { EmptyState, ErrorState, GridSkeleton } from '../components/ui/Feedback';
import { Pagination } from '../components/ui/Pagination';
import { Button } from '../components/ui/Button';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

export function FavoritesPage() {
  useDocumentTitle('Favorites');
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const q = useQuery({ queryKey: ['favorites', page], queryFn: () => favoriteApi.list(page) });
  return (
    <div className="container-page py-10">
      <h1 className="text-4xl">Favorites</h1>
      <p className="mt-1 text-ink-500">Recipes you've saved. They are stored on your account, so they follow you across devices.</p>
      <div className="mt-8">
        {q.isPending ? <GridSkeleton count={4} /> : q.isError ? (
          <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} />
        ) : q.data.content.length === 0 ? (
          <EmptyState icon={<Heart className="h-6 w-6" />} title="No favorites yet" message="Tap the heart on any recipe to save it here."
            action={<Button onClick={() => navigate('/explore')}>Explore recipes</Button>} />
        ) : (
          <>
            <RecipeGrid recipes={q.data.content} />
            <Pagination page={page} totalPages={q.data.totalPages} onChange={setPage} />
          </>
        )}
      </div>
    </div>
  );
}
