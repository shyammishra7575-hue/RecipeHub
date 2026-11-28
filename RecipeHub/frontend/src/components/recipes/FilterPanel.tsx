import type { ReactNode } from 'react';
import { CATEGORIES, CUISINES, DIETARY_TAGS, DIFFICULTIES, TIME_OPTIONS, label } from '../../utils/labels';
import { Chip } from '../ui/Chip';
import { Button } from '../ui/Button';
import { TagInput } from './TagInput';
import type { Filters } from './filters';

interface Props {
  filters: Filters;
  onChange: (next: Filters) => void;
  onReset: () => void;
}

function toggle<T>(list: T[], value: T): T[] {
  return list.includes(value) ? list.filter((v) => v !== value) : [...list, value];
}

function Group({ title, children }: { title: string; children: ReactNode }) {
  return (
    <fieldset className="border-t border-cream-200 pt-4 first:border-0 first:pt-0">
      <legend className="mb-2.5 text-sm font-semibold text-ink-900">{title}</legend>
      <div className="flex flex-wrap gap-1.5">{children}</div>
    </fieldset>
  );
}

/** All filters combine with AND on the server. Every change resets to page 1. */
export function FilterPanel({ filters, onChange, onReset }: Props) {
  const set = (patch: Partial<Filters>) => onChange({ ...filters, ...patch, page: 0 });
  return (
    <div className="space-y-4" aria-label="Recipe filters">
      <TagInput id="filter-ingredients" label="Must include ingredients" values={filters.ingredients}
        onChange={(ingredients) => set({ ingredients })} placeholder="e.g. chicken, garlic" />
      <Group title="Total time">
        {TIME_OPTIONS.map((t) => (
          <Chip key={t.value} active={filters.maxMinutes === t.value}
            onClick={() => set({ maxMinutes: filters.maxMinutes === t.value ? undefined : t.value })}>{t.label}</Chip>
        ))}
      </Group>
      <Group title="Dietary">
        {DIETARY_TAGS.map((d) => <Chip key={d} active={filters.diet.includes(d)} onClick={() => set({ diet: toggle(filters.diet, d) })}>{label(d)}</Chip>)}
      </Group>
      <Group title="Category">
        {CATEGORIES.map((c) => <Chip key={c} active={filters.category.includes(c)} onClick={() => set({ category: toggle(filters.category, c) })}>{label(c)}</Chip>)}
      </Group>
      <Group title="Cuisine">
        {CUISINES.map((c) => <Chip key={c} active={filters.cuisine.includes(c)} onClick={() => set({ cuisine: toggle(filters.cuisine, c) })}>{label(c)}</Chip>)}
      </Group>
      <Group title="Difficulty">
        {DIFFICULTIES.map((d) => <Chip key={d} active={filters.difficulty.includes(d)} onClick={() => set({ difficulty: toggle(filters.difficulty, d) })}>{label(d)}</Chip>)}
      </Group>
      <Button variant="ghost" size="sm" onClick={onReset} className="w-full">Clear all filters</Button>
    </div>
  );
}
