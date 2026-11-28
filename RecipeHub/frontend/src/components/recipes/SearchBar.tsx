import { useEffect, useState, type FormEvent } from 'react';
import { Search, X } from 'lucide-react';

interface Props {
  initial?: string;
  onSearch: (q: string) => void;
  placeholder?: string;
  size?: 'md' | 'lg';
}

export function SearchBar({ initial = '', onSearch, placeholder = 'Search recipes, ingredients, cuisines…', size = 'md' }: Props) {
  const [value, setValue] = useState(initial);
  useEffect(() => setValue(initial), [initial]);
  const submit = (e: FormEvent) => {
    e.preventDefault();
    onSearch(value.trim());
  };
  const h = size === 'lg' ? 'h-14 text-base' : 'h-11 text-sm';
  return (
    <form role="search" onSubmit={submit} className="relative w-full">
      <label htmlFor="recipe-search" className="sr-only">Search recipes</label>
      <Search className="pointer-events-none absolute left-4 top-1/2 h-5 w-5 -translate-y-1/2 text-ink-300" aria-hidden />
      <input id="recipe-search" type="search" value={value} onChange={(e) => setValue(e.target.value)} placeholder={placeholder}
        maxLength={100}
        className={`w-full rounded-2xl border border-cream-300 bg-white pl-12 pr-28 shadow-sm placeholder:text-ink-300 focus:border-forest-500 focus:outline-none focus:ring-4 focus:ring-forest-100 ${h}`} />
      {value && (
        <button type="button" onClick={() => { setValue(''); onSearch(''); }} aria-label="Clear search"
          className="absolute right-24 top-1/2 -translate-y-1/2 rounded p-1 text-ink-300 hover:text-ink-700">
          <X className="h-4 w-4" />
        </button>
      )}
      <button type="submit" className="absolute right-2 top-1/2 h-[calc(100%-1rem)] -translate-y-1/2 rounded-xl bg-forest-700 px-4 text-sm font-medium text-white hover:bg-forest-800">
        Search
      </button>
    </form>
  );
}
