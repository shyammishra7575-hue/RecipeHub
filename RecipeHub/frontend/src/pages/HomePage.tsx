import { Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowRight, Clock, Sparkles } from 'lucide-react';
import { metaApi, recipeApi } from '../api/endpoints';
import { errorMessage } from '../api/client';
import { SearchBar } from '../components/recipes/SearchBar';
import { RecipeGrid } from '../components/recipes/RecipeCard';
import { EmptyState, ErrorState, GridSkeleton, Skeleton } from '../components/ui/Feedback';
import { Button } from '../components/ui/Button';
import { useAuth } from '../features/auth/AuthContext';
import { CATEGORY_EMOJI, label } from '../utils/labels';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

function SectionHeader({ title, subtitle, to }: { title: string; subtitle?: string; to?: string }) {
  return (
    <div className="mb-6 flex items-end justify-between gap-4">
      <div>
        <h2 className="text-3xl">{title}</h2>
        {subtitle && <p className="mt-1 text-ink-500">{subtitle}</p>}
      </div>
      {to && (
        <Link to={to} className="inline-flex shrink-0 items-center gap-1 text-sm font-medium text-forest-700 hover:underline">
          See all <ArrowRight className="h-4 w-4" aria-hidden />
        </Link>
      )}
    </div>
  );
}

export function HomePage() {
  useDocumentTitle();
  const navigate = useNavigate();
  const { user } = useAuth();

  const featured = useQuery({ queryKey: ['recipes', 'home', 'top'], queryFn: () => recipeApi.search({ sort: 'RATING', size: 4 }) });
  const trending = useQuery({ queryKey: ['recipes', 'home', 'popular'], queryFn: () => recipeApi.search({ sort: 'POPULAR', size: 8 }) });
  const quick = useQuery({ queryKey: ['recipes', 'home', 'quick'], queryFn: () => recipeApi.search({ maxMinutes: 30, sort: 'RATING', size: 4 }) });
  const categories = useQuery({ queryKey: ['meta', 'categories'], queryFn: metaApi.categories });
  const recs = useQuery({ queryKey: ['recipes', 'recommendations', user?.id], queryFn: () => recipeApi.recommendations(4), enabled: !!user });

  return (
    <div>
      <section className="relative overflow-hidden border-b border-cream-300 bg-gradient-to-b from-cream-50 to-cream-100">
        <div aria-hidden className="absolute -right-24 -top-24 h-96 w-96 rounded-full bg-terracotta-100/60 blur-3xl" />
        <div aria-hidden className="absolute -bottom-32 -left-24 h-96 w-96 rounded-full bg-forest-100/60 blur-3xl" />
        <div className="container-page relative py-16 sm:py-24">
          <p className="text-sm font-semibold uppercase tracking-widest text-terracotta-600">Discover · Cook · Share</p>
          <h1 className="mt-3 max-w-3xl text-4xl leading-tight sm:text-6xl">
            Find tonight's dinner in the <em className="text-forest-700">ingredients you already have.</em>
          </h1>
          <p className="mt-5 max-w-2xl text-lg text-ink-500">
            Search community recipes by name, cuisine or ingredient, save your favorites, and share what you cook.
          </p>
          <div className="mt-8 max-w-2xl">
            <SearchBar size="lg" onSearch={(q) => navigate(q ? `/explore?q=${encodeURIComponent(q)}` : '/explore')} />
          </div>
          <div className="mt-5 flex flex-wrap items-center gap-3 text-sm">
            <Link to="/ai" className="inline-flex items-center gap-1.5 rounded-full bg-white px-3.5 py-1.5 font-medium text-ink-700 ring-1 ring-cream-300 hover:ring-terracotta-400">
              <Sparkles className="h-4 w-4 text-terracotta-500" aria-hidden /> What can I cook with what I have?
            </Link>
            <Link to="/explore?maxMinutes=30" className="inline-flex items-center gap-1.5 rounded-full bg-white px-3.5 py-1.5 font-medium text-ink-700 ring-1 ring-cream-300 hover:ring-forest-500">
              <Clock className="h-4 w-4 text-forest-600" aria-hidden /> Under 30 minutes
            </Link>
          </div>
        </div>
      </section>

      <div className="container-page space-y-16 py-14">
        <section aria-labelledby="cat-heading">
          <h2 id="cat-heading" className="mb-6 text-3xl">Browse by category</h2>
          {categories.isPending ? (
            <div className="flex flex-wrap gap-3">{Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="h-20 w-32" />)}</div>
          ) : categories.isError ? (
            <ErrorState message={errorMessage(categories.error)} onRetry={() => categories.refetch()} />
          ) : categories.data.length === 0 ? (
            <p className="text-ink-500">No published recipes yet.</p>
          ) : (
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
              {categories.data.map((c) => (
                <Link key={c.category} to={`/explore?category=${c.category}`}
                  className="card flex flex-col items-center gap-1 px-3 py-5 text-center transition hover:-translate-y-0.5 hover:shadow-[var(--shadow-card-hover)]">
                  <span className="text-3xl" aria-hidden>{CATEGORY_EMOJI[c.category]}</span>
                  <span className="font-medium">{label(c.category)}</span>
                  <span className="text-xs text-ink-500">{c.count} {c.count === 1 ? 'recipe' : 'recipes'}</span>
                </Link>
              ))}
            </div>
          )}
        </section>

        {user && (
          <section aria-label="Recommended for you">
            <SectionHeader title="Recommended for you"
              subtitle={recs.data?.basis === 'FAVORITES' ? 'Based on the recipes you have saved.' : 'Top-rated picks. Save some favorites to personalize this.'} />
            {recs.isPending ? <GridSkeleton count={4} /> : recs.isError ? (
              <ErrorState message={errorMessage(recs.error)} onRetry={() => recs.refetch()} />
            ) : recs.data.recipes.length ? <RecipeGrid recipes={recs.data.recipes} /> : <p className="text-ink-500">Nothing to recommend yet.</p>}
          </section>
        )}

        <section aria-label="Top rated">
          <SectionHeader title="Top rated" subtitle="The community's highest-rated recipes." to="/explore?sort=RATING" />
          {featured.isPending ? <GridSkeleton count={4} /> : featured.isError ? (
            <ErrorState message={errorMessage(featured.error)} onRetry={() => featured.refetch()} />
          ) : featured.data.content.length ? <RecipeGrid recipes={featured.data.content} /> : (
            <EmptyState title="No recipes yet" message="Be the first to share one."
              action={<Button onClick={() => navigate(user ? '/recipes/new' : '/register')}>Share a recipe</Button>} />
          )}
        </section>

        <section aria-label="Quick">
          <SectionHeader title="Ready in 30 minutes" subtitle="Fast, well-rated weeknight cooking." to="/explore?maxMinutes=30&sort=RATING" />
          {quick.isPending ? <GridSkeleton count={4} /> : quick.isError ? (
            <ErrorState message={errorMessage(quick.error)} onRetry={() => quick.refetch()} />
          ) : quick.data.content.length ? <RecipeGrid recipes={quick.data.content} /> : <p className="text-ink-500">No quick recipes yet.</p>}
        </section>

        <section aria-label="Trending">
          <SectionHeader title="Trending" subtitle="Most saved and most viewed." to="/explore?sort=POPULAR" />
          {trending.isPending ? <GridSkeleton count={8} /> : trending.isError ? (
            <ErrorState message={errorMessage(trending.error)} onRetry={() => trending.refetch()} />
          ) : trending.data.content.length ? <RecipeGrid recipes={trending.data.content} /> : <p className="text-ink-500">Nothing trending yet.</p>}
        </section>

        <section className="overflow-hidden rounded-3xl bg-forest-800 px-8 py-12 text-white sm:px-12">
          <div className="max-w-xl">
            <h2 className="text-3xl text-white">Cooked something good?</h2>
            <p className="mt-2 text-forest-100">Share it with the community. Drafts stay private until you publish.</p>
            <Button variant="accent" size="lg" className="mt-6" onClick={() => navigate(user ? '/recipes/new' : '/register')}>
              {user ? 'Share a recipe' : 'Create a free account'}
            </Button>
          </div>
        </section>
      </div>
    </div>
  );
}
