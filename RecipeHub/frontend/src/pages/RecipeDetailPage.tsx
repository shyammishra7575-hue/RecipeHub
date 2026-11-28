import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, ChefHat, Clock, Link2, Minus, Pencil, Plus, Printer, Sparkles, Trash2, Users } from 'lucide-react';
import { recipeApi } from '../api/endpoints';
import { ApiError, errorMessage } from '../api/client';
import { SafeImage, Avatar } from '../components/ui/SafeImage';
import { RatingStars } from '../components/ui/Rating';
import { Badge } from '../components/ui/Chip';
import { Button } from '../components/ui/Button';
import { ConfirmDialog } from '../components/ui/Dialog';
import { ErrorState, Skeleton } from '../components/ui/Feedback';
import { useToast } from '../components/ui/Toast';
import { FavoriteButton } from '../components/recipes/FavoriteButton';
import { RecipeCard } from '../components/recipes/RecipeCard';
import { ReviewsSection } from '../features/recipes/ReviewsSection';
import { CommentsSection } from '../features/recipes/CommentsSection';
import { ReportButton } from '../features/recipes/ReportButton';
import { useAuth } from '../features/auth/AuthContext';
import { formatDate, formatMinutes } from '../utils/format';
import { formatQuantity, scaleQuantity } from '../utils/scale';
import { label } from '../utils/labels';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import NotFoundPage from './NotFoundPage';
import AccessDeniedPage from './AccessDeniedPage';

export function RecipeDetailPage() {
  const { key = '' } = useParams();
  const isId = /^\d+$/.test(key);
  const navigate = useNavigate();
  const toast = useToast();
  const qc = useQueryClient();
  const { user } = useAuth();

  const q = useQuery({
    queryKey: ['recipe', key],
    queryFn: () => (isId ? recipeApi.get(Number(key)) : recipeApi.getBySlug(key)),
  });
  const recipe = q.data;
  useDocumentTitle(recipe?.title);

  const related = useQuery({
    queryKey: ['recipe', recipe?.id, 'related'],
    queryFn: () => recipeApi.related(recipe!.id),
    enabled: !!recipe && recipe.status === 'PUBLISHED',
  });

  const [servings, setServings] = useState(0);
  const [checked, setChecked] = useState<Set<number>>(new Set());
  const [confirmDelete, setConfirmDelete] = useState(false);
  useEffect(() => {
    if (recipe) setServings(recipe.servings);
  }, [recipe?.id, recipe?.servings]); // eslint-disable-line react-hooks/exhaustive-deps

  const del = useMutation({
    mutationFn: () => recipeApi.remove(recipe!.id),
    onSuccess: () => {
      toast.success('Recipe deleted.');
      qc.invalidateQueries({ queryKey: ['recipes'] });
      navigate('/my-recipes');
    },
    onError: (e) => toast.error(errorMessage(e)),
  });

  if (q.isPending) {
    return (
      <div className="container-page py-10" role="status" aria-label="Loading recipe">
        <Skeleton className="h-10 w-2/3" />
        <Skeleton className="mt-4 h-5 w-1/2" />
        <Skeleton className="mt-8 aspect-[16/7] w-full" />
      </div>
    );
  }
  if (q.isError) {
    if (q.error instanceof ApiError && q.error.status === 404) return <NotFoundPage what="recipe" />;
    if (q.error instanceof ApiError && q.error.status === 403) return <AccessDeniedPage />;
    return <div className="container-page py-10"><ErrorState title="Could not load this recipe" message={errorMessage(q.error)} onRetry={() => q.refetch()} /></div>;
  }

  const r = recipe!;
  const isAuthor = user?.id === r.author.id;
  const published = r.status === 'PUBLISHED' && !r.hidden;

  const copyLink = async () => {
    const url = `${window.location.origin}/recipes/${r.id}/${r.slug}`;
    try {
      await navigator.clipboard.writeText(url);
      toast.success('Link copied to clipboard.');
    } catch {
      toast.info(url);
    }
  };

  return (
    <article className="container-page py-8">
      {r.status === 'DRAFT' && (
        <div className="mb-6 flex items-center gap-2 rounded-xl border border-cream-300 bg-cream-50 p-4 text-sm text-ink-700">
          <Pencil className="h-4 w-4" aria-hidden /> This is a private draft. Only you can see it until you publish.
        </div>
      )}
      {r.hidden && (
        <div role="alert" className="mb-6 flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden />
          <span>A moderator has hidden this recipe from the community{r.hiddenReason ? `: ${r.hiddenReason}` : '.'}</span>
        </div>
      )}

      <header className="grid gap-8 lg:grid-cols-[1.1fr_1fr] lg:items-center">
        <div>
          <p className="text-sm font-semibold uppercase tracking-wide text-terracotta-600">{label(r.cuisine)} · {label(r.category)}</p>
          <h1 className="mt-2 text-4xl leading-tight sm:text-5xl">{r.title}</h1>
          <div className="mt-3 flex flex-wrap items-center gap-3">
            <RatingStars value={Number(r.avgRating)} count={r.reviewCount} size="md" />
            {r.aiGenerated && <Badge tone="purple"><Sparkles className="h-3 w-3" aria-hidden />Created with AI assistance</Badge>}
          </div>
          <p className="mt-4 whitespace-pre-line text-lg text-ink-700">{r.description}</p>
          <Link to={`/users/${r.author.id}`} className="mt-5 inline-flex items-center gap-2.5 rounded-full py-1 pr-3 hover:bg-cream-200">
            <Avatar name={r.author.displayName} src={r.author.avatarUrl} size={36} />
            <span className="text-sm">by <span className="font-medium">{r.author.displayName}</span>
              <span className="text-ink-500"> · {formatDate(r.publishedAt ?? r.createdAt)}</span></span>
          </Link>
          <div className="mt-6 flex flex-wrap gap-2 print:hidden">
            {published && <FavoriteButton recipeId={r.id} favorited={r.favorited} count={r.favoriteCount} variant="button" />}
            <Button variant="secondary" onClick={copyLink}><Link2 className="h-4 w-4" aria-hidden />Copy link</Button>
            <Button variant="secondary" onClick={() => window.print()}><Printer className="h-4 w-4" aria-hidden />Print</Button>
            {r.canEdit && <Button variant="secondary" onClick={() => navigate(`/recipes/${r.id}/edit`)}><Pencil className="h-4 w-4" aria-hidden />Edit</Button>}
            {isAuthor && <Button variant="ghost" className="text-red-600" onClick={() => setConfirmDelete(true)}><Trash2 className="h-4 w-4" aria-hidden />Delete</Button>}
          </div>
        </div>
        <div className="overflow-hidden rounded-3xl bg-cream-200 shadow-[var(--shadow-card)]">
          <SafeImage src={r.imageUrl} alt={r.title} className="aspect-[4/3] w-full" />
        </div>
      </header>

      <dl className="mt-8 grid grid-cols-2 gap-3 sm:grid-cols-4">
        {[
          { icon: Clock, k: 'Prep', v: formatMinutes(r.prepMinutes) },
          { icon: Clock, k: 'Cook', v: formatMinutes(r.cookMinutes) },
          { icon: ChefHat, k: 'Difficulty', v: label(r.difficulty) },
          { icon: Users, k: 'Total', v: formatMinutes(r.totalMinutes) },
        ].map(({ icon: Icon, k, v }) => (
          <div key={k} className="card flex items-center gap-3 p-4">
            <Icon className="h-5 w-5 text-forest-600" aria-hidden />
            <div><dt className="text-xs text-ink-500">{k}</dt><dd className="font-medium">{v}</dd></div>
          </div>
        ))}
      </dl>
      {r.dietaryTags.length > 0 && (
        <div className="mt-4 flex flex-wrap items-center gap-1.5">
          {r.dietaryTags.map((t) => <Badge key={t} tone="green">{label(t)}</Badge>)}
          <span className="text-xs text-ink-500">Tags are set by the author and are not verified.</span>
        </div>
      )}

      <div className="mt-10 grid gap-8 lg:grid-cols-[380px_1fr]">
        <section aria-labelledby="ingredients-heading" className="card h-fit p-6 lg:sticky lg:top-24">
          <div className="flex items-center justify-between gap-3">
            <h2 id="ingredients-heading" className="text-2xl">Ingredients</h2>
            <div className="flex items-center gap-1 rounded-xl bg-cream-100 p-1 ring-1 ring-cream-300 print:hidden">
              <button onClick={() => setServings((s) => Math.max(1, s - 1))} disabled={servings <= 1} aria-label="Fewer servings"
                className="rounded-lg p-1.5 hover:bg-white disabled:opacity-40"><Minus className="h-4 w-4" /></button>
              <span className="min-w-20 text-center text-sm font-medium" aria-live="polite" data-testid="servings">{servings} servings</span>
              <button onClick={() => setServings((s) => Math.min(100, s + 1))} disabled={servings >= 100} aria-label="More servings"
                className="rounded-lg p-1.5 hover:bg-white disabled:opacity-40"><Plus className="h-4 w-4" /></button>
            </div>
          </div>
          {servings !== r.servings && (
            <p className="mt-2 text-xs text-ink-500">
              Scaled from {r.servings}. <button className="underline" onClick={() => setServings(r.servings)}>Reset</button>
            </p>
          )}
          <ul className="mt-4 space-y-2.5">
            {r.ingredients.map((ing, i) => {
              const qty = formatQuantity(scaleQuantity(ing.quantity === null || ing.quantity === undefined ? null : Number(ing.quantity), r.servings, servings));
              return (
                <li key={i}>
                  <label className="flex cursor-pointer items-start gap-3 text-sm">
                    <input type="checkbox" checked={checked.has(i)} className="mt-0.5 h-4 w-4 accent-forest-700"
                      onChange={() => setChecked((s) => { const n = new Set(s); if (n.has(i)) n.delete(i); else n.add(i); return n; })} />
                    <span className={checked.has(i) ? 'text-ink-300 line-through' : ''}>
                      {qty && <span className="font-semibold">{qty} </span>}
                      {ing.unit && <span className="font-semibold">{ing.unit} </span>}
                      {ing.name}
                      {ing.note && <span className="text-ink-500">, {ing.note}</span>}
                    </span>
                  </label>
                </li>
              );
            })}
          </ul>
          {r.nutrition && (
            <div className="mt-6 border-t border-cream-200 pt-4">
              <h3 className="text-sm font-semibold">Nutrition per serving</h3>
              <dl className="mt-2 grid grid-cols-4 gap-2 text-center text-xs">
                {[['kcal', r.nutrition.calories], ['protein', r.nutrition.proteinG], ['carbs', r.nutrition.carbsG], ['fat', r.nutrition.fatG]].map(([k, v]) => (
                  <div key={k as string} className="rounded-lg bg-cream-100 p-2">
                    <dd className="font-semibold">{v ?? '–'}{v !== null && v !== undefined && k !== 'kcal' ? 'g' : ''}</dd>
                    <dt className="text-ink-500">{k}</dt>
                  </div>
                ))}
              </dl>
              <p className="mt-2 text-xs text-ink-500">Author's estimate, not verified.</p>
            </div>
          )}
        </section>

        <div className="space-y-8">
          <section aria-labelledby="steps-heading" className="card p-6">
            <h2 id="steps-heading" className="text-2xl">Method</h2>
            <ol className="mt-5 space-y-6">
              {r.instructions.map((step, i) => (
                <li key={i} className="flex gap-4">
                  <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-forest-700 font-display font-semibold text-white">{i + 1}</span>
                  <p className="whitespace-pre-line pt-1 leading-relaxed text-ink-700">{step}</p>
                </li>
              ))}
            </ol>
            {!isAuthor && published && <div className="mt-6 border-t border-cream-200 pt-4"><ReportButton targetType="RECIPE" targetId={r.id} /></div>}
          </section>
          {r.status === 'PUBLISHED' && (
            <div className="print:hidden space-y-8">
              <ReviewsSection recipeId={r.id} isAuthor={isAuthor} published={published} />
              <CommentsSection recipeId={r.id} published={published} />
            </div>
          )}
        </div>
      </div>

      {related.data && related.data.length > 0 && (
        <section className="mt-16 print:hidden" aria-labelledby="related-heading">
          <h2 id="related-heading" className="mb-6 text-3xl">You might also like</h2>
          <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-4">{related.data.slice(0, 4).map((x) => <RecipeCard key={x.id} recipe={x} />)}</div>
        </section>
      )}

      <ConfirmDialog open={confirmDelete} title="Delete this recipe?" danger confirmLabel="Delete permanently" loading={del.isPending}
        message={<>This permanently deletes <strong>{r.title}</strong> with its reviews, comments and favorites. This cannot be undone.</>}
        onCancel={() => setConfirmDelete(false)} onConfirm={() => del.mutate()} />
    </article>
  );
}
