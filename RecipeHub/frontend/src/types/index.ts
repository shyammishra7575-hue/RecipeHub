export type Role = 'USER' | 'ADMIN';
export type Cuisine =
  | 'ITALIAN' | 'MEXICAN' | 'INDIAN' | 'CHINESE' | 'JAPANESE' | 'THAI' | 'FRENCH' | 'MEDITERRANEAN'
  | 'AMERICAN' | 'MIDDLE_EASTERN' | 'KOREAN' | 'GREEK' | 'SPANISH' | 'VIETNAMESE' | 'OTHER';
export type Category =
  | 'BREAKFAST' | 'LUNCH' | 'DINNER' | 'DESSERT' | 'SNACK' | 'APPETIZER' | 'SOUP' | 'SALAD' | 'BEVERAGE' | 'SIDE';
export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';
export type DietaryTag =
  | 'VEGETARIAN' | 'VEGAN' | 'GLUTEN_FREE' | 'DAIRY_FREE' | 'NUT_FREE' | 'LOW_CARB' | 'KETO' | 'HIGH_PROTEIN'
  | 'PESCATARIAN' | 'HALAL';
export type RecipeStatus = 'DRAFT' | 'PUBLISHED';
export type SortOption = 'NEWEST' | 'RATING' | 'POPULAR' | 'QUICKEST';

export interface User {
  id: number;
  email: string;
  displayName: string;
  bio?: string;
  avatarUrl?: string;
  role: Role;
  createdAt: string;
}

export interface Author {
  id: number;
  displayName: string;
  avatarUrl?: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface RecipeSummary {
  id: number;
  slug: string;
  title: string;
  description: string;
  imageUrl?: string;
  cuisine: Cuisine;
  category: Category;
  difficulty: Difficulty;
  prepMinutes: number;
  cookMinutes: number;
  totalMinutes: number;
  servings: number;
  dietaryTags: DietaryTag[];
  avgRating: number;
  reviewCount: number;
  favoriteCount: number;
  status: RecipeStatus;
  hidden: boolean;
  aiGenerated: boolean;
  author: Author;
  createdAt: string;
  favorited: boolean;
}

export interface IngredientView {
  name: string;
  quantity?: number | null;
  unit?: string | null;
  note?: string | null;
}

export interface Nutrition {
  calories?: number | null;
  proteinG?: number | null;
  carbsG?: number | null;
  fatG?: number | null;
}

export interface RecipeDetail extends Omit<RecipeSummary, 'description'> {
  description: string;
  ingredients: IngredientView[];
  instructions: string[];
  nutrition?: Nutrition;
  viewCount: number;
  hiddenReason?: string;
  updatedAt: string;
  publishedAt?: string;
  canEdit: boolean;
  myRating?: number;
}

export interface RecipeInput {
  title: string;
  description: string;
  imageUrl?: string | null;
  cuisine: Cuisine;
  category: Category;
  prepMinutes: number;
  cookMinutes: number;
  difficulty: Difficulty;
  servings: number;
  dietaryTags: DietaryTag[];
  ingredients: { name: string; quantity?: number | null; unit?: string | null; note?: string | null }[];
  instructions: string[];
  nutrition?: Nutrition | null;
  status?: RecipeStatus;
  aiGenerated?: boolean;
}

export interface Review {
  id: number;
  recipeId: number;
  rating: number;
  body?: string;
  author: Author;
  createdAt: string;
  updatedAt: string;
  mine: boolean;
}

export interface RatingStats {
  average: number;
  count: number;
  histogram?: Record<string, number>;
}

export interface Comment {
  id: number;
  recipeId: number;
  body: string;
  author: Author;
  edited: boolean;
  hidden: boolean;
  createdAt: string;
  updatedAt: string;
  mine: boolean;
}

export interface Notification {
  id: number;
  type: 'REVIEW' | 'COMMENT' | 'FAVORITE' | 'MODERATION';
  message: string;
  link?: string;
  read: boolean;
  createdAt: string;
}

export interface PublicProfile {
  id: number;
  displayName: string;
  bio?: string;
  avatarUrl?: string;
  memberSince: string;
  publishedRecipes: number;
}

export type AiMode = 'INGREDIENTS' | 'LEFTOVERS' | 'PERSONALIZED';

export interface AiSuggestion {
  title: string;
  description: string;
  cuisine: Cuisine;
  category: Category;
  difficulty: Difficulty;
  prepMinutes: number;
  cookMinutes: number;
  servings: number;
  dietaryTags: DietaryTag[];
  ingredients: { name: string; quantity?: number | null; unit?: string | null }[];
  instructions: string[];
  matchedIngredients: string[];
  missingIngredients: string[];
  existingRecipeId?: number;
  existingRecipeSlug?: string;
  imageUrl?: string;
  matchScore?: number;
}

export interface AiSuggestResponse {
  engine: 'LLM' | 'RULE_BASED';
  provider?: string;
  model?: string;
  label: string;
  disclaimer: string;
  notice?: string;
  suggestions: AiSuggestion[];
}

export interface AiSubstitutionResponse {
  engine: 'LLM' | 'RULE_BASED';
  provider?: string;
  model?: string;
  label: string;
  disclaimer: string;
  ingredient: string;
  substitutions: { substitute: string; ratio: string; notes: string }[];
  notice?: string;
}

export interface AiStatus {
  llmEnabled: boolean;
  provider?: string;
  model?: string;
  activeEngine: 'LLM' | 'RULE_BASED';
  description: string;
}

export interface AdminStats {
  users: number;
  admins: number;
  recipes: number;
  publishedRecipes: number;
  hiddenRecipes: number;
  reviews: number;
  comments: number;
  hiddenComments: number;
  openReports: number;
}

export interface AdminUser {
  id: number;
  email: string;
  displayName: string;
  role: Role;
  enabled: boolean;
  createdAt: string;
}

export interface Report {
  id: number;
  targetType: 'RECIPE' | 'COMMENT' | 'REVIEW';
  targetId: number;
  targetPreview: string;
  targetLink?: string;
  reason: string;
  status: 'OPEN' | 'RESOLVED' | 'DISMISSED';
  resolution?: string;
  reporterName: string;
  createdAt: string;
  resolvedAt?: string;
}

export interface FieldError {
  field: string;
  message: string;
}
