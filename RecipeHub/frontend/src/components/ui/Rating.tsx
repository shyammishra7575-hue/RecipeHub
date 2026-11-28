import { Star } from 'lucide-react';
import { useState } from 'react';

export function RatingStars({ value, count, size = 'sm' }: { value: number; count?: number; size?: 'sm' | 'md' }) {
  const px = size === 'sm' ? 'h-3.5 w-3.5' : 'h-5 w-5';
  const rounded = Math.round(value * 2) / 2;
  return (
    <span className="inline-flex items-center gap-1" aria-label={`Rated ${value.toFixed(1)} out of 5${count !== undefined ? `, ${count} reviews` : ''}`}>
      <span className="flex" aria-hidden>
        {[1, 2, 3, 4, 5].map((i) => (
          <Star key={i} className={`${px} ${i <= rounded ? 'fill-terracotta-500 text-terracotta-500' : i - 0.5 === rounded ? 'fill-terracotta-200 text-terracotta-500' : 'text-cream-300'}`} />
        ))}
      </span>
      {count !== undefined && (
        <span className="text-xs text-ink-500">
          {count > 0 ? `${value.toFixed(1)} (${count})` : 'No ratings yet'}
        </span>
      )}
    </span>
  );
}

export function RatingInput({ value, onChange, disabled }: { value: number; onChange: (v: number) => void; disabled?: boolean }) {
  const [hover, setHover] = useState(0);
  const shown = hover || value;
  return (
    <div role="radiogroup" aria-label="Your rating" className="flex gap-1" onMouseLeave={() => setHover(0)}>
      {[1, 2, 3, 4, 5].map((i) => (
        <button
          key={i}
          type="button"
          role="radio"
          aria-checked={value === i}
          aria-label={`${i} star${i > 1 ? 's' : ''}`}
          disabled={disabled}
          onMouseEnter={() => setHover(i)}
          onClick={() => onChange(i)}
          className="rounded p-0.5 transition-transform hover:scale-110 disabled:opacity-50"
        >
          <Star className={`h-7 w-7 ${i <= shown ? 'fill-terracotta-500 text-terracotta-500' : 'text-cream-300'}`} />
        </button>
      ))}
    </div>
  );
}
