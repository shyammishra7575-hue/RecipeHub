import type { Category, Cuisine, DietaryTag, Difficulty, SortOption } from '../types';

export const CUISINES: Cuisine[] = ['ITALIAN', 'MEXICAN', 'INDIAN', 'CHINESE', 'JAPANESE', 'THAI', 'FRENCH', 'MEDITERRANEAN',
  'AMERICAN', 'MIDDLE_EASTERN', 'KOREAN', 'GREEK', 'SPANISH', 'VIETNAMESE', 'OTHER'];
export const CATEGORIES: Category[] = ['BREAKFAST', 'LUNCH', 'DINNER', 'DESSERT', 'SNACK', 'APPETIZER', 'SOUP', 'SALAD',
  'BEVERAGE', 'SIDE'];
export const DIFFICULTIES: Difficulty[] = ['EASY', 'MEDIUM', 'HARD'];
export const DIETARY_TAGS: DietaryTag[] = ['VEGETARIAN', 'VEGAN', 'GLUTEN_FREE', 'DAIRY_FREE', 'NUT_FREE', 'LOW_CARB', 'KETO',
  'HIGH_PROTEIN', 'PESCATARIAN', 'HALAL'];
export const SORT_OPTIONS: { value: SortOption; label: string }[] = [
  { value: 'NEWEST', label: 'Newest' },
  { value: 'RATING', label: 'Highest rated' },
  { value: 'POPULAR', label: 'Most popular' },
  { value: 'QUICKEST', label: 'Quickest' },
];
export const TIME_OPTIONS = [
  { value: 15, label: 'Under 15 min' },
  { value: 30, label: 'Under 30 min' },
  { value: 60, label: 'Under 1 hour' },
  { value: 120, label: 'Under 2 hours' },
];

/** "MIDDLE_EASTERN" -> "Middle Eastern" */
export function label(value: string): string {
  return value
    .toLowerCase()
    .split('_')
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(' ');
}

export const CATEGORY_EMOJI: Record<Category, string> = {
  BREAKFAST: '🍳', LUNCH: '🥪', DINNER: '🍝', DESSERT: '🍰', SNACK: '🥨', APPETIZER: '🥟', SOUP: '🍲', SALAD: '🥗',
  BEVERAGE: '🍹', SIDE: '🥔',
};
