import type { ReactNode } from 'react';
import { render } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ToastProvider } from '../components/ui/Toast';
import { AuthProvider } from '../features/auth/AuthContext';

/** Renders inside the same providers as main.tsx, with an in-memory router. */
export function renderWith(ui: ReactNode, { route = '/', path }: { route?: string; path?: string } = {}) {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false, gcTime: Infinity }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={[route]}>
        <ToastProvider>
          <AuthProvider>
            {path ? (
              <Routes>
                <Route path={path} element={ui} />
                <Route path="*" element={<div data-testid="navigated" />} />
              </Routes>
            ) : ui}
          </AuthProvider>
        </ToastProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}
