import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { userApi } from '../api/endpoints';
import { ApiError, errorMessage } from '../api/client';
import { Avatar } from '../components/ui/SafeImage';
import { RecipeGrid } from '../components/recipes/RecipeCard';
import { EmptyState, ErrorState, GridSkeleton, Spinner } from '../components/ui/Feedback';
import { Pagination } from '../components/ui/Pagination';
import { formatDate } from '../utils/format';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import NotFoundPage from './NotFoundPage';

export function PublicProfilePage() {
  const { id } = useParams();
  const userId = Number(id);
  const [page, setPage] = useState(0);
  const profile = useQuery({ queryKey: ['profile', userId], queryFn: () => userApi.profile(userId), enabled: Number.isInteger(userId) });
  const recipes = useQuery({ queryKey: ['recipes', 'by-user', userId, page], queryFn: () => userApi.recipes(userId, page), enabled: profile.isSuccess });
  useDocumentTitle(profile.data?.displayName);

  if (!Number.isInteger(userId)) return <NotFoundPage what="cook" />;
  if (profile.isPending) return <Spinner label="Loading profile" />;
  if (profile.isError) {
    if (profile.error instanceof ApiError && profile.error.status === 404) return <NotFoundPage what="cook" />;
    return <div className="container-page py-10"><ErrorState message={errorMessage(profile.error)} onRetry={() => profile.refetch()} /></div>;
  }
  const p = profile.data;
  return (
    <div className="container-page py-10">
      <header className="flex flex-col items-center gap-4 text-center sm:flex-row sm:text-left">
        <Avatar name={p.displayName} src={p.avatarUrl} size={88} />
        <div>
          <h1 className="text-4xl">{p.displayName}</h1>
          <p className="mt-1 text-sm text-ink-500">Member since {formatDate(p.memberSince)} · {p.publishedRecipes} published {p.publishedRecipes === 1 ? 'recipe' : 'recipes'}</p>
          {p.bio && <p className="mt-3 max-w-2xl whitespace-pre-line text-ink-700">{p.bio}</p>}
        </div>
      </header>
      <section className="mt-10">
        <h2 className="mb-6 text-2xl">Recipes</h2>
        {recipes.isPending ? <GridSkeleton count={4} /> : recipes.isError ? (
          <ErrorState message={errorMessage(recipes.error)} onRetry={() => recipes.refetch()} />
        ) : recipes.data.content.length === 0 ? (
          <EmptyState title="No published recipes yet" />
        ) : (
          <>
            <RecipeGrid recipes={recipes.data.content} />
            <Pagination page={page} totalPages={recipes.data.totalPages} onChange={setPage} />
          </>
        )}
      </section>
    </div>
  );
}
