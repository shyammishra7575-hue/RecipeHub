import { describe, it, expect } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWith } from './renderWith';
import { mockApi, page } from './mockApi';
import { recipe } from './fixtures';
import { ExplorePage } from '../pages/ExplorePage';

const searchCalls = (calls: ReturnType<typeof mockApi>['calls']) => calls.filter((c) => c.method === 'GET' && c.path === '/recipes');

describe('ExplorePage', () => {
  it('sends every URL filter to the API in one combined query', async () => {
    const { calls } = mockApi({ 'GET /recipes': { body: page([recipe()]) } });
    renderWith(<ExplorePage />, { route: '/explore?q=pasta&cuisine=ITALIAN&diet=VEGETARIAN&maxMinutes=30&ingredients=tomato&sort=RATING' });
    expect(await screen.findByText('Creamy Tomato Pasta')).toBeInTheDocument();
    const sp = searchCalls(calls).at(-1)!.url.searchParams;
    expect(sp.get('q')).toBe('pasta');
    expect(sp.getAll('cuisine')).toEqual(['ITALIAN']);
    expect(sp.getAll('diet')).toEqual(['VEGETARIAN']);
    expect(sp.get('maxMinutes')).toBe('30');
    expect(sp.getAll('ingredients')).toEqual(['tomato']);
    expect(sp.get('sort')).toBe('RATING');
  });

  it('adds a clicked filter on top of the existing ones', async () => {
    const { calls } = mockApi({ 'GET /recipes': { body: page([recipe()]) } });
    renderWith(<ExplorePage />, { route: '/explore?cuisine=ITALIAN' });
    await screen.findByText('Creamy Tomato Pasta');
    const panel = screen.getAllByLabelText('Recipe filters')[0];
    await userEvent.click(within(panel).getByRole('button', { name: 'Vegan' }));
    await waitFor(() => {
      const sp = searchCalls(calls).at(-1)!.url.searchParams;
      expect(sp.getAll('cuisine')).toEqual(['ITALIAN']);
      expect(sp.getAll('diet')).toEqual(['VEGAN']);
      expect(sp.get('page')).toBe('0');
    });
  });

  it('shows loading skeletons, then an empty state', async () => {
    mockApi({ 'GET /recipes': { body: page([]) } });
    renderWith(<ExplorePage />, { route: '/explore?q=zzz' });
    expect(screen.getByRole('status', { name: 'Loading recipes' })).toBeInTheDocument();
    expect(await screen.findByText('No recipes match')).toBeInTheDocument();
  });

  it('shows an error state with retry when the API fails', async () => {
    let fail = true;
    mockApi({ 'GET /recipes': () => (fail ? { status: 500, body: { message: 'Database unavailable' } } : { body: page([recipe()]) }) });
    renderWith(<ExplorePage />, { route: '/explore' });
    expect(await screen.findByText('Could not load recipes')).toBeInTheDocument();
    fail = false;
    await userEvent.click(screen.getByRole('button', { name: /try again/i }));
    expect(await screen.findByText('Creamy Tomato Pasta')).toBeInTheDocument();
  });
});
