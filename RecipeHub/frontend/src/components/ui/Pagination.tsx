import { ChevronLeft, ChevronRight } from 'lucide-react';

interface Props {
  page: number; // zero-based
  totalPages: number;
  onChange: (page: number) => void;
}

/** Accessible pager with first/last, neighbours and ellipses. Hidden when there is one page. */
export function Pagination({ page, totalPages, onChange }: Props) {
  if (totalPages <= 1) return null;
  const pages: (number | '…')[] = [];
  for (let i = 0; i < totalPages; i++) {
    if (i === 0 || i === totalPages - 1 || Math.abs(i - page) <= 1) pages.push(i);
    else if (pages[pages.length - 1] !== '…') pages.push('…');
  }
  const btn = 'inline-flex h-9 min-w-9 items-center justify-center rounded-lg px-2 text-sm transition-colors';
  return (
    <nav aria-label="Pagination" className="mt-10 flex items-center justify-center gap-1">
      <button className={`${btn} text-ink-700 hover:bg-cream-200 disabled:opacity-40`} onClick={() => onChange(page - 1)}
        disabled={page === 0} aria-label="Previous page">
        <ChevronLeft className="h-4 w-4" />
      </button>
      {pages.map((p, idx) =>
        p === '…' ? (
          <span key={`e${idx}`} className="px-1 text-ink-300">…</span>
        ) : (
          <button key={p} onClick={() => onChange(p)} aria-current={p === page ? 'page' : undefined}
            className={`${btn} ${p === page ? 'bg-forest-700 font-semibold text-white' : 'text-ink-700 hover:bg-cream-200'}`}>
            {p + 1}
          </button>
        ),
      )}
      <button className={`${btn} text-ink-700 hover:bg-cream-200 disabled:opacity-40`} onClick={() => onChange(page + 1)}
        disabled={page >= totalPages - 1} aria-label="Next page">
        <ChevronRight className="h-4 w-4" />
      </button>
    </nav>
  );
}
