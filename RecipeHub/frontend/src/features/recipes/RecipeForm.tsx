import { useState } from 'react';
import { Controller, useFieldArray, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { ArrowDown, ArrowUp, Plus, Trash2 } from 'lucide-react';
import { recipeSchema, type RecipeFormValues } from './recipeSchema';
import { TextAreaField, TextField, SelectField } from '../../components/ui/Field';
import { Button } from '../../components/ui/Button';
import { Chip } from '../../components/ui/Chip';
import { ImageUploader } from '../../components/recipes/ImageUploader';
import { CATEGORIES, CUISINES, DIETARY_TAGS, DIFFICULTIES, label } from '../../utils/labels';
import type { FieldError, RecipeStatus } from '../../types';

interface Props {
  defaultValues: RecipeFormValues;
  onSubmit: (values: RecipeFormValues, status: RecipeStatus) => Promise<void>;
  /** Shown on the publish button; e.g. "Publish" or "Save & publish". */
  publishLabel?: string;
  draftLabel?: string;
  serverErrors?: FieldError[];
  onCancel?: () => void;
}

function Section({ title, description, children }: { title: string; description?: string; children: React.ReactNode }) {
  return (
    <section className="card p-6">
      <h2 className="text-xl">{title}</h2>
      {description && <p className="mt-1 text-sm text-ink-500">{description}</p>}
      <div className="mt-5 space-y-5">{children}</div>
    </section>
  );
}

export function RecipeForm({ defaultValues, onSubmit, publishLabel = 'Publish recipe', draftLabel = 'Save as draft', serverErrors = [], onCancel }: Props) {
  const { register, control, handleSubmit, formState: { errors, isSubmitting } } = useForm<RecipeFormValues>({
    resolver: zodResolver(recipeSchema),
    defaultValues,
    mode: 'onTouched',
  });
  const ingredients = useFieldArray({ control, name: 'ingredients' });
  const steps = useFieldArray({ control, name: 'instructions' });
  const [pending, setPending] = useState<RecipeStatus | null>(null);

  const submitAs = (status: RecipeStatus) => handleSubmit(async (values) => {
    setPending(status);
    try {
      await onSubmit(values, status);
    } finally {
      setPending(null);
    }
  }, () => {
    // Move focus to the first invalid field so keyboard and screen-reader users land on the problem.
    setTimeout(() => (document.querySelector('[aria-invalid="true"]') as HTMLElement | null)?.focus(), 0);
  });

  const listError = (e: unknown) => (e as { message?: string; root?: { message?: string } } | undefined)?.message
    ?? (e as { root?: { message?: string } } | undefined)?.root?.message;

  return (
    <form noValidate onSubmit={(e) => { e.preventDefault(); submitAs('PUBLISHED')(); }} className="space-y-6">
      {serverErrors.length > 0 && (
        <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          <p className="font-medium">The server rejected some fields:</p>
          <ul className="mt-1 list-disc pl-5">{serverErrors.map((e, i) => <li key={i}>{e.field}: {e.message}</li>)}</ul>
        </div>
      )}

      <Section title="The basics">
        <TextField label="Title" required placeholder="e.g. Weeknight lemon chicken" {...register('title')} error={errors.title?.message} />
        <TextAreaField label="Description" required rows={3} placeholder="What makes this recipe worth cooking?"
          {...register('description')} error={errors.description?.message} />
        <Controller control={control} name="imageUrl" render={({ field }) => (
          <div>
            <ImageUploader value={field.value || null} onChange={(url) => field.onChange(url ?? '')} />
            {errors.imageUrl?.message && <p role="alert" className="mt-1.5 text-sm text-red-600">{errors.imageUrl.message}</p>}
          </div>
        )} />
        <div className="grid gap-4 sm:grid-cols-3">
          <SelectField label="Cuisine" required {...register('cuisine')} error={errors.cuisine?.message}>
            <option value="">Choose…</option>
            {CUISINES.map((c) => <option key={c} value={c}>{label(c)}</option>)}
          </SelectField>
          <SelectField label="Category" required {...register('category')} error={errors.category?.message}>
            <option value="">Choose…</option>
            {CATEGORIES.map((c) => <option key={c} value={c}>{label(c)}</option>)}
          </SelectField>
          <SelectField label="Difficulty" required {...register('difficulty')} error={errors.difficulty?.message}>
            {DIFFICULTIES.map((d) => <option key={d} value={d}>{label(d)}</option>)}
          </SelectField>
        </div>
        <div className="grid gap-4 sm:grid-cols-3">
          <TextField label="Prep time (min)" required inputMode="numeric" {...register('prepMinutes')} error={errors.prepMinutes?.message} />
          <TextField label="Cook time (min)" required inputMode="numeric" {...register('cookMinutes')} error={errors.cookMinutes?.message} />
          <TextField label="Servings" required inputMode="numeric" {...register('servings')} error={errors.servings?.message} />
        </div>
        <Controller control={control} name="dietaryTags" render={({ field }) => (
          <fieldset>
            <legend className="label">Dietary tags</legend>
            <div className="flex flex-wrap gap-1.5">
              {DIETARY_TAGS.map((d) => (
                <Chip key={d} active={field.value.includes(d)}
                  onClick={() => field.onChange(field.value.includes(d) ? field.value.filter((x) => x !== d) : [...field.value, d])}>
                  {label(d)}
                </Chip>
              ))}
            </div>
            <p className="mt-1.5 text-xs text-ink-500">Tags are the author's claim and are not verified. Readers with allergies should check every ingredient.</p>
          </fieldset>
        )} />
      </Section>

      <Section title="Ingredients" description="Quantities are scaled automatically when readers change the servings.">
        <ul className="space-y-3">
          {ingredients.fields.map((f, i) => {
            const e = errors.ingredients?.[i];
            return (
              <li key={f.id} className="grid grid-cols-12 items-start gap-2">
                <div className="col-span-12 sm:col-span-5">
                  <TextField aria-label={`Ingredient ${i + 1} name`} placeholder="Ingredient" {...register(`ingredients.${i}.name`)} error={e?.name?.message} />
                </div>
                <div className="col-span-4 sm:col-span-2">
                  <TextField aria-label={`Ingredient ${i + 1} quantity`} placeholder="Qty" inputMode="decimal" {...register(`ingredients.${i}.quantity`)} error={e?.quantity?.message} />
                </div>
                <div className="col-span-3 sm:col-span-2">
                  <TextField aria-label={`Ingredient ${i + 1} unit`} placeholder="Unit" {...register(`ingredients.${i}.unit`)} error={e?.unit?.message} />
                </div>
                <div className="col-span-4 sm:col-span-2">
                  <TextField aria-label={`Ingredient ${i + 1} note`} placeholder="Note" {...register(`ingredients.${i}.note`)} error={e?.note?.message} />
                </div>
                <div className="col-span-1 flex justify-end pt-1.5">
                  <button type="button" onClick={() => ingredients.remove(i)} disabled={ingredients.fields.length === 1}
                    aria-label={`Remove ingredient ${i + 1}`} className="rounded-lg p-1.5 text-ink-300 hover:bg-red-50 hover:text-red-600 disabled:opacity-30">
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </li>
            );
          })}
        </ul>
        {listError(errors.ingredients) && <p role="alert" className="text-sm text-red-600">{listError(errors.ingredients)}</p>}
        <Button variant="secondary" size="sm" onClick={() => ingredients.append({ name: '', quantity: '', unit: '', note: '' })}
          disabled={ingredients.fields.length >= 60}>
          <Plus className="h-4 w-4" aria-hidden /> Add ingredient
        </Button>
      </Section>

      <Section title="Steps">
        <ol className="space-y-3">
          {steps.fields.map((f, i) => (
            <li key={f.id} className="flex items-start gap-3">
              <span className="mt-2 flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-forest-700 text-sm font-semibold text-white">{i + 1}</span>
              <div className="flex-1">
                <TextAreaField aria-label={`Step ${i + 1}`} rows={2} placeholder="Describe this step" {...register(`instructions.${i}.text`)}
                  error={errors.instructions?.[i]?.text?.message} />
              </div>
              <div className="flex flex-col gap-0.5 pt-1">
                <button type="button" onClick={() => steps.move(i, i - 1)} disabled={i === 0} aria-label={`Move step ${i + 1} up`}
                  className="rounded p-1 text-ink-300 hover:text-ink-700 disabled:opacity-30"><ArrowUp className="h-4 w-4" /></button>
                <button type="button" onClick={() => steps.move(i, i + 1)} disabled={i === steps.fields.length - 1} aria-label={`Move step ${i + 1} down`}
                  className="rounded p-1 text-ink-300 hover:text-ink-700 disabled:opacity-30"><ArrowDown className="h-4 w-4" /></button>
                <button type="button" onClick={() => steps.remove(i)} disabled={steps.fields.length === 1} aria-label={`Remove step ${i + 1}`}
                  className="rounded p-1 text-ink-300 hover:text-red-600 disabled:opacity-30"><Trash2 className="h-4 w-4" /></button>
              </div>
            </li>
          ))}
        </ol>
        {listError(errors.instructions) && <p role="alert" className="text-sm text-red-600">{listError(errors.instructions)}</p>}
        <Button variant="secondary" size="sm" onClick={() => steps.append({ text: '' })} disabled={steps.fields.length >= 50}>
          <Plus className="h-4 w-4" aria-hidden /> Add step
        </Button>
      </Section>

      <Section title="Nutrition per serving (optional)" description="Only fill this in if you know the values. They are shown as the author's estimate.">
        <div className="grid gap-4 sm:grid-cols-4">
          <TextField label="Calories" inputMode="numeric" {...register('calories')} error={errors.calories?.message} />
          <TextField label="Protein (g)" inputMode="decimal" {...register('proteinG')} error={errors.proteinG?.message} />
          <TextField label="Carbs (g)" inputMode="decimal" {...register('carbsG')} error={errors.carbsG?.message} />
          <TextField label="Fat (g)" inputMode="decimal" {...register('fatG')} error={errors.fatG?.message} />
        </div>
      </Section>

      <div className="sticky bottom-0 z-10 -mx-4 flex flex-wrap justify-end gap-2 border-t border-cream-300 bg-cream-100/95 px-4 py-4 backdrop-blur sm:mx-0 sm:rounded-2xl sm:border">
        {onCancel && <Button variant="ghost" onClick={onCancel} disabled={isSubmitting}>Cancel</Button>}
        <Button variant="secondary" onClick={() => submitAs('DRAFT')()} loading={pending === 'DRAFT'} disabled={isSubmitting}>{draftLabel}</Button>
        <Button type="submit" loading={pending === 'PUBLISHED'} disabled={isSubmitting}>{publishLabel}</Button>
      </div>
    </form>
  );
}
