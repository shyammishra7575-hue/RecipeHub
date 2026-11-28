import { Link } from 'react-router-dom';
import { Clock, Sparkles } from 'lucide-react';
import type { RecipeSummary } from '../../types';
import { SafeImage } from '../ui/SafeImage';
import { RatingStars } from '../ui/Rating';
import { Badge } from '../ui/Chip';
import { formatMinutes } from '../../utils/format';
import { label } from '../../utils/labels';
import { FavoriteButton } from './FavoriteButton';

export function RecipeCard({ recipe, showStatus = false }: { recipe: RecipeSummary; showStatus?: boolean }) {
  return (
    <article className="card group relative flex flex-col overflow-hidden transition-shadow hover:shadow-[var(--shadow-card-hover)]">
      <div className="relative aspect-[4/3] overflow-hidden bg-cream-200">
        <SafeImage src={recipe.imageUrl} alt={recipe.title} className="h-full w-full transition-transform duration-500 group-hover:scale-[1.03]" />
        <div className="absolute left-3 top-3 flex flex-wrap gap-1.5">
          {showStatus && (
            <Badge tone={recipe.status === 'PUBLISHED' ? 'green' : 'neutral'}>{recipe.status === 'PUBLISHED' ? 'Published' : 'Draft'}</Badge>
          )}
          {recipe.hidden && <Badge tone="red">Hidden by moderator</Badge>}
          {recipe.aiGenerated && (
            <Badge tone="purple"><Sparkles className="h-3 w-3" aria-hidden />AI-assisted</Badge>
          )}
        </div>
        {recipe.status === 'PUBLISHED' && !recipe.hidden && (
          <div className="absolute right-3 top-3 z-10">
            <FavoriteButton recipeId={recipe.id} favorited={recipe.favorited} count={recipe.favoriteCount} />
          </div>
        )}
      </div>
      <div className="flex flex-1 flex-col p-4">
        <p className="text-xs font-medium uppercase tracking-wide text-terracotta-600">
          {label(recipe.cuisine)} · {label(recipe.category)}
        </p>
        <h3 className="mt-1 line-clamp-2 text-lg leading-snug">
          <Link to={`/recipes/${recipe.id}/${recipe.slug}`} className="after:absolute after:inset-0 focus:outline-none">
            {recipe.title}
          </Link>
        </h3>
        <p className="mt-1.5 line-clamp-2 text-sm text-ink-500">{recipe.description}</p>
        <div className="mt-auto flex items-center justify-between pt-4 text-sm text-ink-500">
          <span className="inline-flex items-center gap-1"><Clock className="h-3.5 w-3.5" aria-hidden />{formatMinutes(recipe.totalMinutes)}</span>
          <RatingStars value={Number(recipe.avgRating)} count={recipe.reviewCount} />
        </div>
      </div>
    </article>
  );
}

export function RecipeGrid({ recipes, showStatus }: { recipes: RecipeSummary[]; showStatus?: boolean }) {
  return (
    <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
      {recipes.map((r) => <RecipeCard key={r.id} recipe={r} showStatus={showStatus} />)}
    </div>
  );
}
