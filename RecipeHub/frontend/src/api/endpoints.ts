import { apiRequest } from './client';
import type {
  AdminStats, AdminUser, AiStatus, AiSubstitutionResponse, AiSuggestResponse, AiMode, Category, Comment, Cuisine,
  DietaryTag, Difficulty, Notification, Page, PublicProfile, RatingStats, RecipeDetail, RecipeInput, RecipeSummary,
  Report, Review, Role, SortOption, User,
} from '../types';

export interface SearchParams {
  q?: string;
  ingredients?: string[];
  cuisine?: Cuisine[];
  category?: Category[];
  diet?: DietaryTag[];
  difficulty?: Difficulty[];
  maxMinutes?: number;
  sort?: SortOption;
  page?: number;
  size?: number;
}

export const authApi = {
  me: () => apiRequest<User>('/auth/me', { noRefresh: false }),
  login: (email: string, password: string) =>
    apiRequest<{ user: User }>('/auth/login', { method: 'POST', body: { email, password }, noRefresh: true }),
  register: (data: { email: string; displayName: string; password: string; confirmPassword: string }) =>
    apiRequest<{ user: User }>('/auth/register', { method: 'POST', body: data, noRefresh: true }),
  logout: () => apiRequest<void>('/auth/logout', { method: 'POST', noRefresh: true }),
};

export const userApi = {
  updateProfile: (data: { displayName: string; bio?: string | null; avatarUrl?: string | null }) =>
    apiRequest<User>('/users/me', { method: 'PUT', body: data }),
  changePassword: (data: { currentPassword: string; newPassword: string; confirmPassword: string }) =>
    apiRequest<void>('/users/me/password', { method: 'PUT', body: data }),
  profile: (id: number) => apiRequest<PublicProfile>(`/users/${id}`),
  recipes: (id: number, page = 0) => apiRequest<Page<RecipeSummary>>(`/users/${id}/recipes`, { query: { page, size: 12 } }),
};

export const recipeApi = {
  search: (p: SearchParams) =>
    apiRequest<Page<RecipeSummary>>('/recipes', {
      query: { ...p },
    }),
  get: (id: number) => apiRequest<RecipeDetail>(`/recipes/${id}`),
  getBySlug: (slug: string) => apiRequest<RecipeDetail>(`/recipes/slug/${encodeURIComponent(slug)}`),
  related: (id: number) => apiRequest<RecipeSummary[]>(`/recipes/${id}/related`),
  mine: (page = 0) => apiRequest<Page<RecipeSummary>>('/recipes/mine', { query: { page, size: 12 } }),
  recommendations: (limit = 8) =>
    apiRequest<{ basis: 'FAVORITES' | 'TOP_RATED'; recipes: RecipeSummary[] }>('/recipes/recommendations', { query: { limit } }),
  create: (data: RecipeInput) => apiRequest<RecipeDetail>('/recipes', { method: 'POST', body: data }),
  update: (id: number, data: RecipeInput) => apiRequest<RecipeDetail>(`/recipes/${id}`, { method: 'PUT', body: data }),
  publish: (id: number) => apiRequest<RecipeDetail>(`/recipes/${id}/publish`, { method: 'POST' }),
  unpublish: (id: number) => apiRequest<RecipeDetail>(`/recipes/${id}/unpublish`, { method: 'POST' }),
  remove: (id: number) => apiRequest<void>(`/recipes/${id}`, { method: 'DELETE' }),
};

export const metaApi = {
  categories: () => apiRequest<{ category: Category; count: number }[]>('/meta/categories'),
  ingredientSuggestions: (prefix: string) => apiRequest<string[]>('/meta/ingredients', { query: { prefix } }),
};

export const favoriteApi = {
  list: (page = 0) => apiRequest<Page<RecipeSummary>>('/favorites', { query: { page, size: 12 } }),
  add: (id: number) => apiRequest<{ recipeId: number; favorited: boolean; favoriteCount: number }>(`/recipes/${id}/favorite`, { method: 'PUT' }),
  remove: (id: number) => apiRequest<{ recipeId: number; favorited: boolean; favoriteCount: number }>(`/recipes/${id}/favorite`, { method: 'DELETE' }),
};

export const reviewApi = {
  list: (recipeId: number, page = 0) => apiRequest<Page<Review>>(`/recipes/${recipeId}/reviews`, { query: { page, size: 10 } }),
  stats: (recipeId: number) => apiRequest<RatingStats>(`/recipes/${recipeId}/reviews/stats`),
  create: (recipeId: number, rating: number, body?: string) =>
    apiRequest<{ review: Review; stats: RatingStats }>(`/recipes/${recipeId}/reviews`, { method: 'POST', body: { rating, body } }),
  update: (id: number, rating: number, body?: string) =>
    apiRequest<{ review: Review; stats: RatingStats }>(`/reviews/${id}`, { method: 'PUT', body: { rating, body } }),
  remove: (id: number) => apiRequest<RatingStats>(`/reviews/${id}`, { method: 'DELETE' }),
};

export const commentApi = {
  list: (recipeId: number, page = 0) => apiRequest<Page<Comment>>(`/recipes/${recipeId}/comments`, { query: { page, size: 20 } }),
  create: (recipeId: number, body: string) => apiRequest<Comment>(`/recipes/${recipeId}/comments`, { method: 'POST', body: { body } }),
  update: (id: number, body: string) => apiRequest<Comment>(`/comments/${id}`, { method: 'PUT', body: { body } }),
  remove: (id: number) => apiRequest<void>(`/comments/${id}`, { method: 'DELETE' }),
};

export const reportApi = {
  create: (targetType: 'RECIPE' | 'COMMENT' | 'REVIEW', targetId: number, reason: string) =>
    apiRequest<Report>('/reports', { method: 'POST', body: { targetType, targetId, reason } }),
};

export const notificationApi = {
  list: (page = 0) => apiRequest<Page<Notification>>('/notifications', { query: { page, size: 20 } }),
  unreadCount: () => apiRequest<{ count: number }>('/notifications/unread-count'),
  markRead: (id: number) => apiRequest<void>(`/notifications/${id}/read`, { method: 'POST' }),
  markAllRead: () => apiRequest<void>('/notifications/read-all', { method: 'POST' }),
};

export const imageApi = {
  upload: (file: File) => {
    const form = new FormData();
    form.append('file', file);
    return apiRequest<{ url: string; filename: string; contentType: string; size: number }>('/images', { method: 'POST', body: form });
  },
};

export interface AiSuggestInput {
  mode: AiMode;
  ingredients?: string[];
  dietaryTags?: DietaryTag[];
  maxMinutes?: number;
  cuisine?: Cuisine;
  difficulty?: Difficulty;
  servings?: number;
  notes?: string;
  engine?: 'AUTO' | 'RULE_BASED';
}

export const aiApi = {
  status: () => apiRequest<AiStatus>('/ai/status'),
  suggest: (input: AiSuggestInput) => apiRequest<AiSuggestResponse>('/ai/suggestions', { method: 'POST', body: input }),
  substitutions: (input: { ingredient: string; context?: string; dietaryTags?: DietaryTag[]; engine?: 'AUTO' | 'RULE_BASED' }) =>
    apiRequest<AiSubstitutionResponse>('/ai/substitutions', { method: 'POST', body: input }),
};

export const adminApi = {
  stats: () => apiRequest<AdminStats>('/admin/stats'),
  users: (q?: string, page = 0) => apiRequest<Page<AdminUser>>('/admin/users', { query: { q, page, size: 20 } }),
  updateUser: (id: number, data: { enabled?: boolean; role?: Role }) =>
    apiRequest<AdminUser>(`/admin/users/${id}`, { method: 'PATCH', body: data }),
  recipes: (hidden?: boolean, page = 0) => apiRequest<Page<RecipeSummary>>('/admin/recipes', { query: { hidden, page, size: 20 } }),
  setRecipeHidden: (id: number, hidden: boolean, reason?: string) =>
    apiRequest<RecipeSummary>(`/admin/recipes/${id}/visibility`, { method: 'PATCH', body: { hidden, reason } }),
  reports: (status?: 'OPEN' | 'RESOLVED' | 'DISMISSED', page = 0) =>
    apiRequest<Page<Report>>('/admin/reports', { query: { status, page, size: 20 } }),
  resolveReport: (id: number, action: 'DISMISS' | 'HIDE_CONTENT' | 'DELETE_CONTENT', note?: string) =>
    apiRequest<Report>(`/admin/reports/${id}/resolve`, { method: 'POST', body: { action, note } }),
};
