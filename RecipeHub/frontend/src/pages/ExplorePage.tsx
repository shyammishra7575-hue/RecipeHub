import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { SlidersHorizontal, X } from 'lucide-react';
import { recipeApi } from '../api/endpoints';
import { errorMessage } from '../api/client';
import { SearchBar } from '../components/recipes/SearchBar';
import { FilterPanel } from '../components/recipes/FilterPanel';
import { RecipeGrid } from '../components/recipes/RecipeCard';
import { activeFilterCount, filtersFromParams, filtersToParams, filtersToSearch, type Filters } from '../components/recipes/filters';
import { EmptyState, ErrorState, GridSkeleton } from '../components/ui/Feedback';
import { Pagination } from '../components/ui/Pagination';
import { Button } from '../components/ui/Button';
import { SORT_OPTIONS, label } from '../utils/labels';
import type { SortOption } from '../types';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

export function ExplorePage() {
  useDocumentTitle('Explore');
  const [params, setParams] = useSearchParams();
  const filters = filtersFromParams(params);
  const [panelOpen, setPanelOpen] = useState(false);

  const update = (next: Filters) => {
    setParams(filtersToParams(next));
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };
  const reset = () => update({ ...filtersFromParams(new URLSearchParams()), q: filters.q });

  const query = useQuery({
    queryKey: ['recipes', 'search', filtersToSearch(filters)],
    queryFn: () => recipeApi.search(filtersToSearch(filters)),
    placeholderData: keepPreviousData,
  });

  const count = activeFilterCount(filters);
  const chips: { key: string; text: string; remove: () => void }[] = [
    ...filters.ingredients.map((i) => ({ key: `i-${i}`, text: `with ${i}`, remove: () => update({ ...filters, page: 0, ingredients: filters.ingredients.filter((x) => x !== i) }) })),
    ...filters.diet.map((d) => ({ key: `d-${d}`, text: label(d), remove: () => update({ ...filters, page: 0, diet: filters.diet.filter((x) => x !== d) }) })),
    ...filters.category.map((c) => ({ key: `c-${c}`, text: label(c), remove: () => update({ ...filters, page: 0, category: filters.category.filter((x) => x !== c) }) })),
    ...filters.cuisine.map((c) => ({ key: `u-${c}`, text: label(c), remove: () => update({ ...filters, page: 0, cuisine: filters.cuisine.filter((x) => x !== c) }) })),
    ...filters.difficulty.map((d) => ({ key: `f-${d}`, text: label(d), remove: () => update({ ...filters, page: 0, difficulty: filters.difficulty.filter((x) => x !== d) }) })),
    ...(filters.maxMinutes ? [{ key: 'time', text: `≤ ${filters.maxMinutes} min`, remove: () => update({ ...filters, page: 0, maxMinutes: undefined }) }] : []),
  ];

  return (
    <div className="container-page py-10">
      <h1 className="text-4xl">Explore recipes</h1>
      <div className="mt-6 flex flex-col gap-3 sm:flex-row">
        <div className="flex-1"><SearchBar initial={filters.q} onSearch={(q) => update({ ...filters, q, page: 0 })} /></div>
        <div className="flex gap-2">
          <label htmlFor="sort" className="sr-only">Sort by</label>
          <select id="sort" value={filters.sort} onChange={(e) => update({ ...filters, sort: e.target.value as SortOption, page: 0 })}
            className="input h-11 w-auto py-0">
            {SORT_OPTIONS.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
          </select>
          <Button variant="secondary" className="h-11 lg:hidden" onClick={() => setPanelOpen(true)} aria-expanded={panelOpen}>
            <SlidersHorizontal className="h-4 w-4" aria-hidden /> Filters{count ? ` (${count})` : ''}
          </Button>
        </div>
      </div>

      {chips.length > 0 && (
        <div className="mt-4 flex flex-wrap items-center gap-2" aria-label="Active filters">
          {chips.map((c) => (
            <button key={c.key} onClick={c.remove} className="inline-flex items-center gap-1 rounded-full bg-forest-700 px-3 py-1 text-sm text-white hover:bg-forest-800"
              aria-label={`Remove filter ${c.text}`}>
              {c.text} <X className="h-3.5 w-3.5" aria-hidden />
            </button>
          ))}
          <button onClick={reset} className="text-sm text-ink-500 underline hover:text-ink-900">Clear all</button>
        </div>
      )}

      <div className="mt-8 grid gap-8 lg:grid-cols-[280px_1fr]">
        <aside className="hidden lg:block">
          <div className="card sticky top-24 max-h-[calc(100vh-7rem)] overflow-y-auto p-5">
            <FilterPanel filters={filters} onChange={update} onReset={reset} />
          </div>
        </aside>

        {panelOpen && (
          <div className="fixed inset-0 z-50 lg:hidden" role="dialog" aria-modal="true" aria-label="Filters">
            <div className="absolute inset-0 bg-ink-900/40" onClick={() => setPanelOpen(false)} />
            <div className="absolute inset-y-0 right-0 flex w-full max-w-sm flex-col bg-cream-50 shadow-2xl">
              <div className="flex items-center justify-between border-b border-cream-300 px-5 py-4">
                <h2 className="text-xl">Filters</h2>
                <button onClick={() => setPanelOpen(false)} aria-label="Close filters" className="rounded p-1 hover:bg-cream-200"><X className="h-5 w-5" /></button>
              </div>
              <div className="flex-1 overflow-y-auto p-5"><FilterPanel filters={filters} onChange={update} onReset={reset} /></div>
              <div className="border-t border-cream-300 p-4">
                <Button className="w-full" onClick={() => setPanelOpen(false)}>
                  Show {query.data ? query.data.totalElements : ''} results
                </Button>
              </div>
            </div>
          </div>
        )}

        <div>
          {query.isPending ? <GridSkeleton count={9} /> : query.isError ? (
            <ErrorState title="Could not load recipes" message={errorMessage(query.error)} onRetry={() => query.refetch()} />
          ) : query.data.content.length === 0 ? (
            <EmptyState title="No recipes match" message="Try removing a filter or searching for something broader."
              action={count > 0 || filters.q ? <Button variant="secondary" onClick={() => update(filtersFromParams(new URLSearchParams()))}>Reset search</Button> : undefined} />
          ) : (
            <>
              <p className="mb-4 text-sm text-ink-500" aria-live="polite">
                {query.data.totalElements} {query.data.totalElements === 1 ? 'recipe' : 'recipes'}{query.isFetching ? ' · updating…' : ''}
              </p>
              <RecipeGrid recipes={query.data.content} />
              <Pagination page={query.data.page} totalPages={query.data.totalPages} onChange={(page) => update({ ...filters, page })} />
            </>
          )}
        </div>
      </div>
    </div>
  );
}
