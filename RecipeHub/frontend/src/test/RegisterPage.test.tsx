import { describe, it, expect } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWith } from './renderWith';
import { mockApi } from './mockApi';
import { RegisterPage } from '../pages/RegisterPage';

async function fill(password: string, confirm: string) {
  await userEvent.type(await screen.findByLabelText('Display name'), 'Tester');
  await userEvent.type(screen.getByLabelText('Email'), 'tester@example.com');
  await userEvent.type(screen.getByLabelText('Password'), password);
  await userEvent.type(screen.getByLabelText('Confirm password'), confirm);
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }));
}

describe('RegisterPage', () => {
  it('requires matching passwords', async () => {
    const { calls } = mockApi({});
    renderWith(<RegisterPage />);
    await fill('StrongPass1!', 'Different1!');
    expect(await screen.findByText(/do not match/i)).toBeInTheDocument();
    expect(calls.some((c) => c.path === '/auth/register')).toBe(false);
  });

  it('enforces the password strength rule', async () => {
    mockApi({});
    renderWith(<RegisterPage />);
    await fill('short', 'short');
    const alerts = await screen.findAllByRole('alert');
    expect(alerts.some((a) => /8-72 characters/.test(a.textContent ?? ''))).toBe(true);
  });

  it('shows server field errors such as a taken email', async () => {
    mockApi({ 'POST /auth/register': { status: 409, body: { message: 'An account with this email already exists' } } });
    document.cookie = 'XSRF-TOKEN=t';
    renderWith(<RegisterPage />);
    await fill('StrongPass1!', 'StrongPass1!');
    expect(await screen.findByText('An account with this email already exists')).toBeInTheDocument();
  });
});
