import type { RecipeSummary } from '../types';

export function recipe(over: Partial<RecipeSummary> = {}): RecipeSummary {
  return {
    id: 1, slug: 'creamy-tomato-pasta', title: 'Creamy Tomato Pasta', description: 'Weeknight pasta in a silky tomato sauce.',
    imageUrl: '/images/seed/pasta.svg', cuisine: 'ITALIAN', category: 'DINNER', difficulty: 'EASY',
    prepMinutes: 10, cookMinutes: 15, totalMinutes: 25, servings: 4, dietaryTags: ['VEGETARIAN'],
    avgRating: 4.5, reviewCount: 3, favoriteCount: 7, status: 'PUBLISHED', hidden: false, aiGenerated: false,
    author: { id: 2, displayName: 'Maria' }, createdAt: '2026-05-01T10:00:00Z', favorited: false,
    ...over,
  };
}
