import type { ReactNode } from 'react';

export function Chip({ children, active, onClick, className = '' }: { children: ReactNode; active?: boolean; onClick?: () => void; className?: string }) {
  const base = 'inline-flex items-center gap-1.5 rounded-full px-3 py-1.5 text-sm font-medium transition-colors';
  if (!onClick) {
    return <span className={`${base} bg-cream-200 text-ink-700 ${className}`}>{children}</span>;
  }
  return (
    <button type="button" onClick={onClick} aria-pressed={active}
      className={`${base} ${active ? 'bg-forest-700 text-white' : 'bg-white text-ink-700 ring-1 ring-cream-300 hover:ring-forest-500'} ${className}`}>
      {children}
    </button>
  );
}

export function Badge({ children, tone = 'neutral' }: { children: ReactNode; tone?: 'neutral' | 'green' | 'orange' | 'red' | 'purple' }) {
  const tones = {
    neutral: 'bg-cream-200 text-ink-700',
    green: 'bg-forest-50 text-forest-700 ring-1 ring-forest-100',
    orange: 'bg-terracotta-50 text-terracotta-700 ring-1 ring-terracotta-100',
    red: 'bg-red-50 text-red-700 ring-1 ring-red-100',
    purple: 'bg-violet-50 text-violet-700 ring-1 ring-violet-100',
  };
  return <span className={`inline-flex items-center gap-1 rounded-md px-2 py-0.5 text-xs font-medium ${tones[tone]}`}>{children}</span>;
}
