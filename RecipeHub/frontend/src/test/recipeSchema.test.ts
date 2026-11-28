import { describe, it, expect } from 'vitest';
import { recipeSchema, emptyRecipe, toRecipeInput } from '../features/recipes/recipeSchema';

describe('recipeSchema', () => {
  it('rejects empty title', () => {
    const result = recipeSchema.safeParse({ ...emptyRecipe, title: '' });
    expect(result.success).toBe(false);
  });

  it('accepts valid recipe', () => {
    const valid = {
      ...emptyRecipe,
      title: 'Test Recipe',
      description: 'A great recipe',
      cuisine: 'ITALIAN',
      category: 'DINNER',
      difficulty: 'EASY',
      prepMinutes: '10',
      cookMinutes: '20',
      servings: '4',
      ingredients: [{ name: 'pasta', quantity: '200', unit: 'g', note: '' }],
      instructions: [{ text: 'Cook it' }],
    };
    const result = recipeSchema.safeParse(valid);
    expect(result.success).toBe(true);
  });

  it('rejects duplicate ingredient names', () => {
    const dup = {
      ...emptyRecipe,
      title: 'Test',
      description: 'Desc',
      cuisine: 'ITALIAN',
      category: 'DINNER',
      difficulty: 'EASY',
      prepMinutes: '10',
      cookMinutes: '20',
      servings: '4',
      ingredients: [
        { name: 'salt', quantity: '1', unit: 'tsp', note: '' },
        { name: 'salt', quantity: '2', unit: 'tsp', note: '' },
      ],
      instructions: [{ text: 'Mix' }],
    };
    const result = recipeSchema.safeParse(dup);
    expect(result.success).toBe(false);
  });
});

describe('toRecipeInput', () => {
  it('converts string numbers to actual numbers', () => {
    const values = {
      ...emptyRecipe,
      title: 'Test',
      description: 'Desc',
      cuisine: 'ITALIAN',
      category: 'DINNER',
      difficulty: 'EASY',
      prepMinutes: '15',
      cookMinutes: '30',
      servings: '4',
      dietaryTags: ['VEGAN'],
      ingredients: [{ name: 'flour', quantity: '200', unit: 'g', note: '' }],
      instructions: [{ text: 'Mix it' }],
      calories: '',
      proteinG: '',
      carbsG: '',
      fatG: '',
      imageUrl: '',
    } as any;
    const input = toRecipeInput(values, 'DRAFT');
    expect(input.prepMinutes).toBe(15);
    expect(input.cookMinutes).toBe(30);
    expect(input.servings).toBe(4);
    expect(input.status).toBe('DRAFT');
    expect(input.ingredients[0].quantity).toBe(200);
  });
});
