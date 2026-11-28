import { useState, type KeyboardEvent } from 'react';
import { X } from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import { metaApi } from '../../api/endpoints';
import { useDebounce } from '../../hooks/useDebounce';

interface Props {
  id: string;
  values: string[];
  onChange: (values: string[]) => void;
  placeholder?: string;
  max?: number;
  label: string;
}

/** Free-text tag entry (Enter or comma adds), with ingredient autocomplete from the server. */
export function TagInput({ id, values, onChange, placeholder, max = 10, label }: Props) {
  const [text, setText] = useState('');
  const debounced = useDebounce(text.trim().toLowerCase(), 250);
  const suggestions = useQuery({
    queryKey: ['meta', 'ingredients', debounced],
    queryFn: () => metaApi.ingredientSuggestions(debounced),
    enabled: debounced.length >= 2,
    staleTime: 5 * 60_000,
  });

  const add = (raw: string) => {
    const v = raw.trim().toLowerCase().slice(0, 40);
    if (!v || values.includes(v) || values.length >= max) return;
    onChange([...values, v]);
    setText('');
  };
  const onKey = (e: KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Enter' || e.key === ',') {
      e.preventDefault();
      add(text);
    } else if (e.key === 'Backspace' && !text && values.length) {
      onChange(values.slice(0, -1));
    }
  };
  const options = (suggestions.data ?? []).filter((s) => !values.includes(s)).slice(0, 6);

  return (
    <div>
      <label htmlFor={id} className="label">{label}</label>
      <div className="input flex flex-wrap items-center gap-1.5 py-2">
        {values.map((v) => (
          <span key={v} className="inline-flex items-center gap-1 rounded-full bg-forest-50 px-2.5 py-0.5 text-sm text-forest-700 ring-1 ring-forest-100">
            {v}
            <button type="button" onClick={() => onChange(values.filter((x) => x !== v))} aria-label={`Remove ${v}`} className="hover:text-forest-900">
              <X className="h-3 w-3" />
            </button>
          </span>
        ))}
        <input id={id} value={text} onChange={(e) => setText(e.target.value)} onKeyDown={onKey} onBlur={() => text && add(text)}
          placeholder={values.length >= max ? `Up to ${max}` : placeholder} disabled={values.length >= max} list={`${id}-list`}
          className="min-w-24 flex-1 bg-transparent text-sm outline-none placeholder:text-ink-300" />
        <datalist id={`${id}-list`}>
          {options.map((o) => <option key={o} value={o} />)}
        </datalist>
      </div>
      <p className="mt-1 text-xs text-ink-500">Press Enter or comma to add.</p>
    </div>
  );
}
