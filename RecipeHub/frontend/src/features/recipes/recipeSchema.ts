import { z } from 'zod';
import { CATEGORIES, CUISINES, DIETARY_TAGS, DIFFICULTIES } from '../../utils/labels';
import type { RecipeDetail, RecipeInput, RecipeStatus } from '../../types';

/*
 * Form values keep numbers as strings (what <input> produces) so the form type and the
 * validated type are identical; conversion happens once in toRecipeInput().
 * Rules mirror the server's Bean Validation, which remains the source of truth.
 */
const intIn = (min: number, max: number, name: string) =>
  z.string().trim().min(1, `${name} is required`)
    .refine((v) => /^\d+$/.test(v), `${name} must be a whole number`)
    .refine((v) => Number(v) >= min && Number(v) <= max, `${name} must be between ${min} and ${max}`);

const optionalDecimal = (max: number, name: string) =>
  z.string().trim().refine((v) => v === '' || (/^\d+(\.\d{1,3})?$/.test(v) && Number(v) <= max), `${name} must be a number up to ${max}`);

export const recipeSchema = z.object({
  title: z.string().trim().min(3, 'Title must be at least 3 characters').max(120, 'Title must be 120 characters or fewer'),
  description: z.string().trim().min(10, 'Description must be at least 10 characters').max(2000, 'Description must be 2000 characters or fewer'),
  imageUrl: z.string().trim().max(500).refine(
    (v) => v === '' || /^https?:\/\/\S+$/.test(v) || /^\/api\/v1\/images\/[a-f0-9-]{36}\.(jpg|png|webp)$/.test(v) || /^\/images\/seed\/[a-z0-9-]+\.svg$/.test(v),
    'Image must be an http(s) URL or an uploaded image',
  ),
  cuisine: z.enum(CUISINES as [string, ...string[]], { message: 'Choose a cuisine' }),
  category: z.enum(CATEGORIES as [string, ...string[]], { message: 'Choose a category' }),
  difficulty: z.enum(DIFFICULTIES as [string, ...string[]], { message: 'Choose a difficulty' }),
  prepMinutes: intIn(0, 1440, 'Prep time'),
  cookMinutes: intIn(0, 1440, 'Cook time'),
  servings: intIn(1, 100, 'Servings'),
  dietaryTags: z.array(z.enum(DIETARY_TAGS as [string, ...string[]])).max(10),
  ingredients: z.array(z.object({
    name: z.string().trim().min(1, 'Ingredient name is required').max(80, 'Name is too long'),
    quantity: z.string().trim().refine((v) => v === '' || (/^\d+(\.\d{1,3})?$/.test(v) && Number(v) > 0), 'Quantity must be a positive number'),
    unit: z.string().trim().max(20, 'Unit is too long'),
    note: z.string().trim().max(120, 'Note is too long'),
  })).min(1, 'Add at least one ingredient').max(60, 'At most 60 ingredients'),
  instructions: z.array(z.object({
    text: z.string().trim().min(3, 'Each step needs at least 3 characters').max(2000, 'Step is too long'),
  })).min(1, 'Add at least one step').max(50, 'At most 50 steps'),
  calories: z.string().trim().refine((v) => v === '' || (/^\d+$/.test(v) && Number(v) <= 20000), 'Calories must be a whole number up to 20000'),
  proteinG: optionalDecimal(5000, 'Protein'),
  carbsG: optionalDecimal(5000, 'Carbs'),
  fatG: optionalDecimal(5000, 'Fat'),
}).refine((v) => new Set(v.ingredients.map((i) => i.name.trim().toLowerCase())).size === v.ingredients.length, {
  message: 'Each ingredient can only be listed once',
  path: ['ingredients'],
});

export type RecipeFormValues = z.infer<typeof recipeSchema>;

export const emptyRecipe: RecipeFormValues = {
  title: '', description: '', imageUrl: '', cuisine: '', category: '', difficulty: 'EASY',
  prepMinutes: '10', cookMinutes: '20', servings: '4', dietaryTags: [],
  ingredients: [{ name: '', quantity: '', unit: '', note: '' }],
  instructions: [{ text: '' }],
  calories: '', proteinG: '', carbsG: '', fatG: '',
};

const num = (v: string) => (v.trim() === '' ? null : Number(v));
const str = (v: string) => (v.trim() === '' ? null : v.trim());

export function toRecipeInput(v: RecipeFormValues, status: RecipeStatus, aiGenerated = false): RecipeInput {
  const nutrition = { calories: num(v.calories), proteinG: num(v.proteinG), carbsG: num(v.carbsG), fatG: num(v.fatG) };
  const hasNutrition = Object.values(nutrition).some((x) => x !== null);
  return {
    title: v.title.trim(),
    description: v.description.trim(),
    imageUrl: str(v.imageUrl),
    cuisine: v.cuisine as RecipeInput['cuisine'],
    category: v.category as RecipeInput['category'],
    difficulty: v.difficulty as RecipeInput['difficulty'],
    prepMinutes: Number(v.prepMinutes),
    cookMinutes: Number(v.cookMinutes),
    servings: Number(v.servings),
    dietaryTags: v.dietaryTags as RecipeInput['dietaryTags'],
    ingredients: v.ingredients.map((i) => ({ name: i.name.trim(), quantity: num(i.quantity), unit: str(i.unit), note: str(i.note) })),
    instructions: v.instructions.map((s) => s.text.trim()),
    nutrition: hasNutrition ? nutrition : null,
    status,
    aiGenerated,
  };
}

const s = (n: number | null | undefined) => (n === null || n === undefined ? '' : String(n));

export function fromRecipe(r: Pick<RecipeDetail, 'title' | 'description' | 'imageUrl' | 'cuisine' | 'category' | 'difficulty' | 'prepMinutes' | 'cookMinutes' | 'servings' | 'dietaryTags' | 'ingredients' | 'instructions' | 'nutrition'>): RecipeFormValues {
  return {
    title: r.title, description: r.description, imageUrl: r.imageUrl ?? '', cuisine: r.cuisine, category: r.category,
    difficulty: r.difficulty, prepMinutes: String(r.prepMinutes), cookMinutes: String(r.cookMinutes), servings: String(r.servings),
    dietaryTags: [...(r.dietaryTags ?? [])],
    ingredients: r.ingredients.length
      ? r.ingredients.map((i) => ({ name: i.name, quantity: s(i.quantity), unit: i.unit ?? '', note: i.note ?? '' }))
      : emptyRecipe.ingredients,
    instructions: r.instructions.length ? r.instructions.map((text) => ({ text })) : emptyRecipe.instructions,
    calories: s(r.nutrition?.calories), proteinG: s(r.nutrition?.proteinG), carbsG: s(r.nutrition?.carbsG), fatG: s(r.nutrition?.fatG),
  };
}
