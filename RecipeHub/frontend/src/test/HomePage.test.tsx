import { describe, it, expect } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWith } from './renderWith';
import { mockApi, page } from './mockApi';
import { recipe } from './fixtures';
import { HomePage } from '../pages/HomePage';

describe('HomePage', () => {
  it('renders the hero, categories and recipe sections from the API', async () => {
    mockApi({
      'GET /recipes': { body: page([recipe(), recipe({ id: 2, slug: 'quick-salad', title: 'Quick Salad', category: 'SALAD' })]) },
      'GET /meta/categories': { body: [{ category: 'DINNER', count: 6 }, { category: 'SALAD', count: 2 }] },
    });
    renderWith(<HomePage />, { route: '/', path: '/' });
    expect(screen.getByRole('heading', { level: 1 })).toBeInTheDocument();
    expect(await screen.findByRole('heading', { name: 'Browse by category' })).toBeInTheDocument();
    expect((await screen.findAllByText('Creamy Tomato Pasta')).length).toBeGreaterThan(0);
  });

  it('hero search navigates to explore', async () => {
    mockApi({ 'GET /recipes': { body: page([]) }, 'GET /meta/categories': { body: [] } });
    renderWith(<HomePage />, { route: '/', path: '/' });
    const input = screen.getAllByLabelText('Search recipes')[0];
    await userEvent.type(input, 'curry{enter}');
    expect(await screen.findByTestId('navigated')).toBeInTheDocument();
  });
});
