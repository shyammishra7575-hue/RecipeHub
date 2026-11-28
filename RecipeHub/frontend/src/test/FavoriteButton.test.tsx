import { describe, it, expect, beforeEach } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWith } from './renderWith';
import { mockApi, demoUser } from './mockApi';
import { FavoriteButton } from '../components/recipes/FavoriteButton';

describe('FavoriteButton', () => {
  beforeEach(() => { document.cookie = 'XSRF-TOKEN=t'; });

  it('toggles on with an optimistic count and calls PUT', async () => {
    const { calls } = mockApi({ 'PUT /recipes/5/favorite': { body: { recipeId: 5, favorited: true, favoriteCount: 8 } } }, { user: demoUser });
    renderWith(<FavoriteButton recipeId={5} favorited={false} count={7} variant="button" />);
    const btn = await screen.findByRole('button', { name: 'Save to favorites' });
    await waitFor(() => expect(calls.some((c) => c.path === '/auth/me')).toBe(true));
    await userEvent.click(btn);
    expect(await screen.findByRole('button', { name: 'Remove from favorites' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByTestId('favorite-count')).toHaveTextContent('8');
    await waitFor(() => expect(calls.some((c) => c.method === 'PUT' && c.path === '/recipes/5/favorite')).toBe(true));
  });

  it('rolls back when the server rejects the change', async () => {
    mockApi({ 'PUT /recipes/5/favorite': { status: 500, body: { message: 'boom' } } }, { user: demoUser });
    renderWith(<FavoriteButton recipeId={5} favorited={false} count={7} variant="button" />);
    await screen.findByRole('button', { name: 'Save to favorites' });
    await new Promise((r) => setTimeout(r, 0));
    await userEvent.click(screen.getByRole('button', { name: 'Save to favorites' }));
    await waitFor(() => expect(screen.getByRole('button', { name: 'Save to favorites' })).toHaveAttribute('aria-pressed', 'false'));
    expect(screen.getByTestId('favorite-count')).toHaveTextContent('7');
  });

  it('sends signed-out users to the login page instead of calling the API', async () => {
    const { calls } = mockApi({});
    renderWith(<FavoriteButton recipeId={5} favorited={false} count={7} variant="button" />, { route: '/recipes/5', path: '/recipes/5' });
    await waitFor(() => expect(calls.some((c) => c.path === '/auth/me')).toBe(true));
    await userEvent.click(await screen.findByRole('button', { name: 'Save to favorites' }));
    expect(await screen.findByTestId('navigated')).toBeInTheDocument();
    expect(calls.some((c) => c.path.endsWith('/favorite'))).toBe(false);
  });
});
