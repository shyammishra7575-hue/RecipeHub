import { useEffect, useState } from 'react';
import { Heart } from 'lucide-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { favoriteApi } from '../../api/endpoints';
import { errorMessage } from '../../api/client';
import { useAuth } from '../../features/auth/AuthContext';
import { useToast } from '../ui/Toast';

interface Props {
  recipeId: number;
  favorited: boolean;
  count?: number;
  variant?: 'icon' | 'button';
}

/** Toggles a favorite on the server (optimistic UI, rolled back if the request fails). */
export function FavoriteButton({ recipeId, favorited, count, variant = 'icon' }: Props) {
  const { user } = useAuth();
  const navigate = useNavigate();
  const toast = useToast();
  const qc = useQueryClient();
  const [state, setState] = useState({ favorited, count: count ?? 0 });

  useEffect(() => setState({ favorited, count: count ?? 0 }), [favorited, count]);

  const mutation = useMutation({
    mutationFn: (next: boolean) => (next ? favoriteApi.add(recipeId) : favoriteApi.remove(recipeId)),
    onMutate: (next) => {
      const prev = state;
      setState({ favorited: next, count: Math.max(0, state.count + (next ? 1 : -1)) });
      return { prev };
    },
    onSuccess: (res) => {
      setState({ favorited: res.favorited, count: res.favoriteCount });
      qc.invalidateQueries({ queryKey: ['favorites'] });
      qc.invalidateQueries({ queryKey: ['recipe'] });
      qc.invalidateQueries({ queryKey: ['recipes'] });
    },
    onError: (e, _next, ctx) => {
      if (ctx) setState(ctx.prev);
      toast.error(errorMessage(e));
    },
  });

  const toggle = (e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    if (!user) {
      toast.info('Sign in to save favorites.');
      navigate('/login', { state: { from: window.location.pathname } });
      return;
    }
    if (!mutation.isPending) mutation.mutate(!state.favorited);
  };

  const label = state.favorited ? 'Remove from favorites' : 'Save to favorites';
  if (variant === 'button') {
    return (
      <button onClick={toggle} aria-pressed={state.favorited} aria-label={label} disabled={mutation.isPending}
        className={`inline-flex h-10 items-center gap-2 rounded-xl px-4 text-sm font-medium ring-1 transition-colors disabled:opacity-70 ${
          state.favorited ? 'bg-terracotta-50 text-terracotta-700 ring-terracotta-200' : 'bg-white text-ink-700 ring-cream-300 hover:ring-terracotta-400'}`}>
        <Heart className={`h-4 w-4 ${state.favorited ? 'fill-terracotta-500 text-terracotta-500' : ''}`} aria-hidden />
        {state.favorited ? 'Saved' : 'Save'}
        <span className="text-ink-500" data-testid="favorite-count">{state.count}</span>
      </button>
    );
  }
  return (
    <button onClick={toggle} aria-pressed={state.favorited} aria-label={label} disabled={mutation.isPending}
      className="flex h-9 w-9 items-center justify-center rounded-full bg-white/90 shadow-sm backdrop-blur transition hover:scale-105 disabled:opacity-70">
      <Heart className={`h-4 w-4 ${state.favorited ? 'fill-terracotta-500 text-terracotta-500' : 'text-ink-700'}`} aria-hidden />
    </button>
  );
}
