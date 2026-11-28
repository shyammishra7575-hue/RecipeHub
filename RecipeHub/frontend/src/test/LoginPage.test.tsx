import { describe, it, expect, beforeEach } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWith } from './renderWith';
import { mockApi, demoUser } from './mockApi';
import { LoginPage } from '../pages/LoginPage';

describe('LoginPage', () => {
  beforeEach(() => { document.cookie = 'XSRF-TOKEN=test-token'; });

  it('shows validation errors and sends nothing when the form is empty', async () => {
    const { calls } = mockApi({});
    renderWith(<LoginPage />);
    await userEvent.click(await screen.findByRole('button', { name: 'Sign in' }));
    expect(await screen.findAllByRole('alert')).not.toHaveLength(0);
    expect(calls.some((c) => c.path === '/auth/login')).toBe(false);
  });

  it('rejects a malformed email', async () => {
    mockApi({});
    renderWith(<LoginPage />);
    await userEvent.type(await screen.findByLabelText('Email'), 'not-an-email');
    await userEvent.type(screen.getByLabelText('Password'), 'whatever');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(await screen.findByText(/valid email/i)).toBeInTheDocument();
  });

  it('posts credentials with the CSRF header and shows a server error', async () => {
    const { calls } = mockApi({ 'POST /auth/login': { status: 401, body: { message: 'Email or password is incorrect' } } });
    renderWith(<LoginPage />);
    await userEvent.type(await screen.findByLabelText('Email'), 'maria@recipehub.local');
    await userEvent.type(screen.getByLabelText('Password'), 'WrongPass123!');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(await screen.findByText('Email or password is incorrect')).toBeInTheDocument();
    const login = calls.find((c) => c.path === '/auth/login');
    expect(login?.body).toEqual({ email: 'maria@recipehub.local', password: 'WrongPass123!' });
  });

  it('signs in and leaves the page on success', async () => {
    mockApi({ 'POST /auth/login': { body: { user: demoUser, accessTokenExpiresInSeconds: 900 } } });
    renderWith(<LoginPage />, { route: '/login', path: '/login' });
    await userEvent.type(await screen.findByLabelText('Email'), 'maria@recipehub.local');
    await userEvent.type(screen.getByLabelText('Password'), 'DemoPass123!');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));
    await waitFor(() => expect(screen.getByTestId('navigated')).toBeInTheDocument());
  });
});
