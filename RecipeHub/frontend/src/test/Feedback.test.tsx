import { describe, it, expect } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWith } from './renderWith';
import { Spinner, EmptyState, ErrorState, GridSkeleton } from '../components/ui/Feedback';
import { SearchX } from 'lucide-react';

describe('Feedback components', () => {
  it('Spinner renders with label', () => {
    renderWith(<Spinner label="Loading" />);
    expect(screen.getByRole('status')).toHaveTextContent('Loading');
  });

  it('EmptyState renders icon, title, message', () => {
    renderWith(<EmptyState icon={<SearchX />} title="Nothing" message="No items" />);
    expect(screen.getByText('Nothing')).toBeInTheDocument();
    expect(screen.getByText('No items')).toBeInTheDocument();
  });

  it('ErrorState has a retry button', async () => {
    let called = false;
    const user = userEvent.setup();
    renderWith(<ErrorState onRetry={() => { called = true; }} />);
    const el = screen.getByRole('alert');
    expect(el).toBeInTheDocument();
    await user.click(screen.getByText('Try again'));
    expect(called).toBe(true);
  });

  it('GridSkeleton renders skeletons', () => {
    renderWith(<GridSkeleton count={3} />);
    expect(screen.getByRole('status', { name: 'Loading recipes' })).toBeInTheDocument();
    expect(screen.getAllByTestId('recipe-skeleton')).toHaveLength(3);
  });
});
