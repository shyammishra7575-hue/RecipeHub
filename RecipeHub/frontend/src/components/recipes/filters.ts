import type { Category, Cuisine, DietaryTag, Difficulty, SortOption } from '../../types';
import type { SearchParams } from '../../api/endpoints';
import { CATEGORIES, CUISINES, DIETARY_TAGS, DIFFICULTIES } from '../../utils/labels';

export interface Filters {
  q: string;
  ingredients: string[];
  cuisine: Cuisine[];
  category: Category[];
  diet: DietaryTag[];
  difficulty: Difficulty[];
  maxMinutes?: number;
  sort: SortOption;
  page: number;
}

const SORTS: SortOption[] = ['NEWEST', 'RATING', 'POPULAR', 'QUICKEST'];

function pick<T extends string>(values: string[], allowed: readonly T[]): T[] {
  return values.filter((v): v is T => (allowed as readonly string[]).includes(v));
}

/** URL -> filters. Unknown values are dropped so a hand-edited URL cannot break the page. */
export function filtersFromParams(sp: URLSearchParams): Filters {
  const max = Number(sp.get('maxMinutes'));
  const page = Number(sp.get('page'));
  const sort = sp.get('sort') as SortOption;
  return {
    q: sp.get('q') ?? '',
    ingredients: sp.getAll('ingredients').map((s) => s.trim().toLowerCase()).filter(Boolean).slice(0, 10),
    cuisine: pick(sp.getAll('cuisine'), CUISINES),
    category: pick(sp.getAll('category'), CATEGORIES),
    diet: pick(sp.getAll('diet'), DIETARY_TAGS),
    difficulty: pick(sp.getAll('difficulty'), DIFFICULTIES),
    maxMinutes: Number.isFinite(max) && max > 0 ? max : undefined,
    sort: SORTS.includes(sort) ? sort : 'NEWEST',
    page: Number.isInteger(page) && page > 0 ? page : 0,
  };
}

export function filtersToParams(f: Filters): URLSearchParams {
  const sp = new URLSearchParams();
  if (f.q) sp.set('q', f.q);
  f.ingredients.forEach((i) => sp.append('ingredients', i));
  f.cuisine.forEach((v) => sp.append('cuisine', v));
  f.category.forEach((v) => sp.append('category', v));
  f.diet.forEach((v) => sp.append('diet', v));
  f.difficulty.forEach((v) => sp.append('difficulty', v));
  if (f.maxMinutes) sp.set('maxMinutes', String(f.maxMinutes));
  if (f.sort !== 'NEWEST') sp.set('sort', f.sort);
  if (f.page > 0) sp.set('page', String(f.page));
  return sp;
}

export function filtersToSearch(f: Filters, size = 12): SearchParams {
  return {
    q: f.q || undefined,
    ingredients: f.ingredients.length ? f.ingredients : undefined,
    cuisine: f.cuisine.length ? f.cuisine : undefined,
    category: f.category.length ? f.category : undefined,
    diet: f.diet.length ? f.diet : undefined,
    difficulty: f.difficulty.length ? f.difficulty : undefined,
    maxMinutes: f.maxMinutes,
    sort: f.sort,
    page: f.page,
    size,
  };
}

export function activeFilterCount(f: Filters): number {
  return f.ingredients.length + f.cuisine.length + f.category.length + f.diet.length + f.difficulty.length + (f.maxMinutes ? 1 : 0);
}
