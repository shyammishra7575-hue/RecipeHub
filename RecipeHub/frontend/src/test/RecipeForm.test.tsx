import { describe, it, expect, vi } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWith } from './renderWith';
import { mockApi } from './mockApi';
import { RecipeForm } from '../features/recipes/RecipeForm';
import { emptyRecipe } from '../features/recipes/recipeSchema';

describe('RecipeForm', () => {
  it('blocks publishing an empty recipe and shows field errors', async () => {
    mockApi({});
    const onSubmit = vi.fn(async (_values: unknown, _status: string) => {});
    renderWith(<RecipeForm defaultValues={emptyRecipe} onSubmit={onSubmit} />);
    await userEvent.click(await screen.findByRole('button', { name: 'Publish recipe' }));
    expect((await screen.findAllByRole('alert')).length).toBeGreaterThan(1);
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('submits a draft with the chosen status once required fields are valid', async () => {
    mockApi({});
    const onSubmit = vi.fn(async (_values: unknown, _status: string) => {});
    renderWith(<RecipeForm onSubmit={onSubmit} defaultValues={{
      ...emptyRecipe, title: 'Simple Soup', description: 'A warming bowl of soup.', cuisine: 'OTHER', category: 'SOUP',
      difficulty: 'EASY', prepMinutes: '5', cookMinutes: '20', servings: '2',
      ingredients: [{ name: 'carrot', quantity: '2', unit: '', note: '' }], instructions: [{ text: 'Simmer everything.' }],
    } as typeof emptyRecipe} />);
    await userEvent.click(await screen.findByRole('button', { name: 'Save as draft' }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledTimes(1));
    expect(onSubmit.mock.calls[0][1]).toBe('DRAFT');
  });
});
