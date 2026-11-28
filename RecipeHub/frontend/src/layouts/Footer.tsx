import { Link } from 'react-router-dom';
import { ChefHat } from 'lucide-react';

export function Footer() {
  return (
    <footer className="mt-20 border-t border-cream-300 bg-cream-50">
      <div className="container-page grid gap-8 py-10 sm:grid-cols-3">
        <div>
          <div className="flex items-center gap-2">
            <ChefHat className="h-5 w-5 text-forest-700" aria-hidden />
            <span className="font-display text-lg font-semibold">RecipeHub</span>
          </div>
          <p className="mt-2 max-w-xs text-sm text-ink-500">Discover, cook, and share recipes from a community of home cooks.</p>
        </div>
        <nav aria-label="Footer" className="grid grid-cols-2 gap-2 text-sm">
          <Link to="/explore" className="text-ink-700 hover:text-forest-700">Explore recipes</Link>
          <Link to="/ai" className="text-ink-700 hover:text-forest-700">AI Assistant</Link>
          <Link to="/recipes/new" className="text-ink-700 hover:text-forest-700">Share a recipe</Link>
          <Link to="/favorites" className="text-ink-700 hover:text-forest-700">Favorites</Link>
        </nav>
        <p className="text-xs leading-relaxed text-ink-500">
          Nutrition and allergen details are provided by recipe authors or generated automatically and are not verified.
          Always check labels if you cook for someone with allergies.
        </p>
      </div>
      <div className="border-t border-cream-200 py-4 text-center text-xs text-ink-500">© {new Date().getFullYear()} RecipeHub · MIT licensed</div>
    </footer>
  );
}
