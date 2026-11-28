import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, ArrowRight, Bot, ChefHat, Clock, Heart, RefreshCw, Replace, Save, Sparkles, Utensils } from 'lucide-react';
import { aiApi, recipeApi, type AiSuggestInput } from '../api/endpoints';
import { ApiError, errorMessage } from '../api/client';
import { Button } from '../components/ui/Button';
import { SelectField, TextAreaField, TextField } from '../components/ui/Field';
import { Badge, Chip } from '../components/ui/Chip';
import { EmptyState, ErrorState, Spinner } from '../components/ui/Feedback';
import { ConfirmDialog } from '../components/ui/Dialog';
import { useToast } from '../components/ui/Toast';
import { TagInput } from '../components/recipes/TagInput';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { CUISINES, DIETARY_TAGS, DIFFICULTIES, label } from '../utils/labels';
import { formatMinutes } from '../utils/format';
import type { AiMode, AiSuggestion, Cuisine, DietaryTag, Difficulty, RecipeInput } from '../types';

const MODES: { value: AiMode; title: string; text: string; icon: typeof Bot }[] = [
  { value: 'INGREDIENTS', title: 'What can I cook?', text: 'Recipes from the ingredients you have.', icon: Utensils },
  { value: 'LEFTOVERS', title: 'Use up leftovers', text: 'Waste less by using what needs eating.', icon: ChefHat },
  { value: 'PERSONALIZED', title: 'For my taste', text: 'Ideas based on your saved favorites.', icon: Heart },
];

/** Turns an AI suggestion into a recipe draft. Nothing is published: the user reviews it on the edit page first. */
function suggestionToDraft(s: AiSuggestion): RecipeInput {
  const description = s.description?.trim().length >= 10 ? s.description.trim() : `${s.title}. ${s.description ?? ''}`.trim();
  return {
    title: s.title.slice(0, 120),
    description: description.padEnd(10, '.').slice(0, 2000),
    cuisine: s.cuisine ?? 'OTHER',
    category: s.category ?? 'DINNER',
    difficulty: s.difficulty ?? 'MEDIUM',
    prepMinutes: s.prepMinutes ?? 0,
    cookMinutes: s.cookMinutes ?? 0,
    servings: s.servings || 2,
    dietaryTags: [...(s.dietaryTags ?? [])],
    ingredients: s.ingredients.map((i) => ({ name: i.name, quantity: i.quantity != null ? Number(i.quantity) : null, unit: i.unit ?? null })),
    instructions: s.instructions,
    status: 'DRAFT',
    aiGenerated: true,
  };
}

export default function AiAssistantPage() {
  useDocumentTitle('AI Assistant');
  const toast = useToast();
  const navigate = useNavigate();
  const qc = useQueryClient();

  const [mode, setMode] = useState<AiMode>('INGREDIENTS');
  const [ingredients, setIngredients] = useState<string[]>([]);
  const [diet, setDiet] = useState<DietaryTag[]>([]);
  const [maxMinutes, setMaxMinutes] = useState('');
  const [cuisine, setCuisine] = useState('');
  const [difficulty, setDifficulty] = useState('');
  const [servings, setServings] = useState('');
  const [notes, setNotes] = useState('');
  const [toSave, setToSave] = useState<AiSuggestion | null>(null);
  const [subIngredient, setSubIngredient] = useState('');

  const status = useQuery({ queryKey: ['ai', 'status'], queryFn: aiApi.status, staleTime: 5 * 60_000 });
  const llm = status.data?.llmEnabled ?? false;

  const suggest = useMutation({ mutationFn: (input: AiSuggestInput) => aiApi.suggest(input) });
  const subs = useMutation({ mutationFn: aiApi.substitutions });
  const save = useMutation({
    mutationFn: (s: AiSuggestion) => recipeApi.create(suggestionToDraft(s)),
    onSuccess: (r) => {
      qc.invalidateQueries({ queryKey: ['recipes'] });
      toast.success('Saved as a private draft. Review it before publishing.');
      navigate(`/recipes/${r.id}/edit`);
    },
    onError: (e) => toast.error(errorMessage(e)),
  });

  const needsIngredients = mode !== 'PERSONALIZED';
  const canSubmit = !needsIngredients || ingredients.length > 0;

  function buildInput(engine: 'AUTO' | 'RULE_BASED'): AiSuggestInput {
    return {
      mode,
      ingredients: ingredients.length ? ingredients : undefined,
      dietaryTags: diet.length ? diet : undefined,
      maxMinutes: maxMinutes ? Number(maxMinutes) : undefined,
      cuisine: (cuisine || undefined) as Cuisine | undefined,
      difficulty: (difficulty || undefined) as Difficulty | undefined,
      servings: servings ? Number(servings) : undefined,
      notes: notes.trim() || undefined,
      engine,
    };
  }

  const providerDown = suggest.error instanceof ApiError && suggest.error.status === 503;
  const result = suggest.data;

  return (
    <div className="container-page max-w-5xl py-10">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="flex items-center gap-3 text-4xl"><Bot className="h-9 w-9 text-terracotta-500" aria-hidden /> AI Assistant</h1>
          <p className="mt-1 max-w-2xl text-ink-500">Tell us what's in your kitchen and get ideas. Suggestions are a starting point, not advice.</p>
        </div>
        {status.data && (
          <Badge tone={llm ? 'purple' : 'neutral'}>
            {llm ? `AI model: ${status.data.model}` : 'AI model off: ingredient matching only'}
          </Badge>
        )}
      </div>
      {status.data && !llm && (
        <p className="mt-3 rounded-xl bg-cream-200 px-4 py-3 text-sm text-ink-700">
          {status.data.description} New recipes are not invented in this mode; you'll see community recipes that fit.
        </p>
      )}

      <form className="card mt-8 space-y-6 p-6"
        onSubmit={(e) => { e.preventDefault(); if (canSubmit) suggest.mutate(buildInput('AUTO')); }}>
        <fieldset>
          <legend className="label">What would you like help with?</legend>
          <div className="grid gap-3 sm:grid-cols-3">
            {MODES.map(({ value, title, text, icon: Icon }) => (
              <label key={value}
                className={`flex cursor-pointer gap-3 rounded-xl p-4 ring-1 transition ${mode === value ? 'bg-forest-50 ring-2 ring-forest-500' : 'ring-cream-300 hover:bg-cream-50'}`}>
                <input type="radio" name="mode" value={value} checked={mode === value} onChange={() => setMode(value)} className="sr-only" />
                <Icon className="mt-0.5 h-5 w-5 shrink-0 text-forest-700" aria-hidden />
                <span><span className="block font-medium">{title}</span><span className="text-xs text-ink-500">{text}</span></span>
              </label>
            ))}
          </div>
        </fieldset>

        <TagInput id="ai-ingredients" label={needsIngredients ? 'Ingredients you have' : 'Ingredients you have (optional)'}
          values={ingredients} onChange={setIngredients} max={25} placeholder="e.g. chicken, rice, spinach. Press Enter after each" />

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <SelectField label="Max total time" value={maxMinutes} onChange={(e) => setMaxMinutes(e.target.value)}>
            <option value="">Any time</option>
            {[15, 30, 45, 60, 120].map((m) => <option key={m} value={m}>{formatMinutes(m)} or less</option>)}
          </SelectField>
          <SelectField label="Cuisine" value={cuisine} onChange={(e) => setCuisine(e.target.value)}>
            <option value="">Any cuisine</option>
            {CUISINES.map((c) => <option key={c} value={c}>{label(c)}</option>)}
          </SelectField>
          <SelectField label="Difficulty" value={difficulty} onChange={(e) => setDifficulty(e.target.value)}>
            <option value="">Any difficulty</option>
            {DIFFICULTIES.map((d) => <option key={d} value={d}>{label(d)}</option>)}
          </SelectField>
          <SelectField label="Servings" value={servings} onChange={(e) => setServings(e.target.value)}>
            <option value="">Any</option>
            {[1, 2, 4, 6, 8].map((n) => <option key={n} value={n}>{n}</option>)}
          </SelectField>
        </div>

        <fieldset>
          <legend className="label">Dietary preferences</legend>
          <div className="flex flex-wrap gap-2">
            {DIETARY_TAGS.map((t) => (
              <Chip key={t} active={diet.includes(t)}
                onClick={() => setDiet((d) => (d.includes(t) ? d.filter((x) => x !== t) : [...d, t]))}>
                {label(t)}
              </Chip>
            ))}
          </div>
          <p className="mt-2 text-xs text-ink-500">Diet filters are matched on labels, not verified. Always check ingredients for allergies.</p>
        </fieldset>

        {llm && (
          <TextAreaField label="Anything else? (optional)" rows={2} maxLength={300} value={notes}
            onChange={(e) => setNotes(e.target.value)} placeholder="e.g. kid-friendly, not too spicy" />
        )}

        <div className="flex flex-wrap items-center gap-3">
          <Button type="submit" variant="accent" size="lg" loading={suggest.isPending} disabled={!canSubmit}>
            <Sparkles className="h-4 w-4" aria-hidden /> Get suggestions
          </Button>
          {!canSubmit && <span className="text-sm text-ink-500">Add at least one ingredient.</span>}
        </div>
      </form>

      <section aria-live="polite" className="mt-10">
        {suggest.isPending && <Spinner label={llm ? 'Asking the AI model. This can take up to a minute' : 'Finding recipes'} />}

        {suggest.isError && (
          providerDown ? (
            <div role="alert" className="rounded-2xl border border-amber-200 bg-amber-50 p-6">
              <h2 className="flex items-center gap-2 text-lg"><AlertTriangle className="h-5 w-5 text-amber-600" aria-hidden /> The AI model is unavailable right now</h2>
              <p className="mt-2 text-sm text-ink-700">{suggest.error.message} No suggestions were generated.</p>
              <div className="mt-4 flex flex-wrap gap-2">
                <Button variant="secondary" onClick={() => suggest.mutate(buildInput('AUTO'))}><RefreshCw className="h-4 w-4" aria-hidden /> Try again</Button>
                <Button onClick={() => suggest.mutate(buildInput('RULE_BASED'))}>Match community recipes instead</Button>
              </div>
            </div>
          ) : (
            <ErrorState message={errorMessage(suggest.error)} onRetry={() => suggest.mutate(buildInput('AUTO'))} />
          )
        )}

        {result && !suggest.isPending && (
          <>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-2xl">Suggestions</h2>
              <Badge tone={result.engine === 'LLM' ? 'purple' : 'neutral'}>{result.label}</Badge>
            </div>
            <p className="mt-3 flex gap-2 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden /> {result.disclaimer}
            </p>
            {result.suggestions.length === 0 ? (
              <div className="mt-6">
                <EmptyState title="No matches" message={result.notice ?? 'Try fewer filters or different ingredients.'} />
              </div>
            ) : (
              <ul className="mt-6 grid gap-5 md:grid-cols-2">
                {result.suggestions.map((s, i) => (
                  <SuggestionCard key={`${s.title}-${i}`} s={s} isLlm={result.engine === 'LLM'} onSave={() => setToSave(s)} />
                ))}
              </ul>
            )}
          </>
        )}
      </section>

      <section className="card mt-12 p-6" aria-labelledby="subs-heading">
        <h2 id="subs-heading" className="flex items-center gap-2 text-2xl"><Replace className="h-5 w-5 text-forest-700" aria-hidden /> Ingredient swaps</h2>
        <p className="mt-1 text-sm text-ink-500">Out of something? Find a substitute{diet.length ? ' that fits your selected diet' : ''}.</p>
        <form className="mt-4 flex flex-col gap-3 sm:flex-row sm:items-end"
          onSubmit={(e) => {
            e.preventDefault();
            if (subIngredient.trim()) subs.mutate({ ingredient: subIngredient.trim(), dietaryTags: diet.length ? diet : undefined, engine: 'AUTO' });
          }}>
          <div className="flex-1">
            <TextField label="Ingredient" value={subIngredient} maxLength={60} onChange={(e) => setSubIngredient(e.target.value)} placeholder="e.g. butter, eggs, buttermilk" />
          </div>
          <Button type="submit" variant="secondary" loading={subs.isPending} disabled={!subIngredient.trim()}>Find swaps</Button>
        </form>
        {subs.isError && (
          <div className="mt-4 flex flex-wrap items-center gap-3">
            <p role="alert" className="text-sm text-red-600">{errorMessage(subs.error)}</p>
            {subs.error instanceof ApiError && subs.error.status === 503 && (
              <Button size="sm" variant="secondary"
                onClick={() => subs.mutate({ ingredient: subIngredient.trim(), dietaryTags: diet.length ? diet : undefined, engine: 'RULE_BASED' })}>
                Use the built-in table instead
              </Button>
            )}
          </div>
        )}
        {subs.data && (
          <div className="mt-5">
            <div className="flex flex-wrap items-center gap-2 text-sm">
              <span className="font-medium">Swaps for “{subs.data.ingredient}”</span>
              <Badge tone={subs.data.engine === 'LLM' ? 'purple' : 'neutral'}>{subs.data.label}</Badge>
            </div>
            {subs.data.substitutions.length === 0 ? (
              <p className="mt-3 text-sm text-ink-500">{subs.data.notice}</p>
            ) : (
              <ul className="mt-3 divide-y divide-cream-200 rounded-xl ring-1 ring-cream-300">
                {subs.data.substitutions.map((x, i) => (
                  <li key={i} className="p-4 text-sm">
                    <p className="font-medium text-ink-900">{x.substitute}{x.ratio && <span className="font-normal text-ink-500"> · {x.ratio}</span>}</p>
                    {x.notes && <p className="mt-1 text-ink-500">{x.notes}</p>}
                  </li>
                ))}
              </ul>
            )}
            <p className="mt-3 text-xs text-ink-500">{subs.data.disclaimer}</p>
          </div>
        )}
      </section>

      <ConfirmDialog
        open={toSave !== null}
        title="Save as a private draft?"
        message={
          <>
            <p>“{toSave?.title}” will be added to <strong>My recipes</strong> as a draft labelled <strong>AI-assisted</strong>. Only you can see it.</p>
            <p className="mt-2">You'll go to the editor to check quantities, steps and allergens. It is not published until you choose to publish it.</p>
          </>
        }
        confirmLabel="Save draft"
        loading={save.isPending}
        onCancel={() => setToSave(null)}
        onConfirm={() => { if (toSave) save.mutate(toSave); setToSave(null); }}
      />
    </div>
  );
}

function SuggestionCard({ s, isLlm, onSave }: { s: AiSuggestion; isLlm: boolean; onSave: () => void }) {
  const total = (s.prepMinutes ?? 0) + (s.cookMinutes ?? 0);
  const existing = s.existingRecipeId != null;
  return (
    <li className="card flex flex-col p-5">
      <div className="flex flex-wrap items-center gap-2">
        {isLlm && !existing ? <Badge tone="purple">AI-generated idea</Badge> : <Badge tone="green">Community recipe</Badge>}
        {s.matchScore != null && <Badge tone="orange">{Math.round(s.matchScore * 100)}% ingredient match</Badge>}
      </div>
      <h3 className="mt-3 text-xl">{s.title}</h3>
      {s.description && <p className="mt-1 line-clamp-3 text-sm text-ink-500">{s.description}</p>}
      <p className="mt-3 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-ink-500">
        <span className="inline-flex items-center gap-1"><Clock className="h-3.5 w-3.5" aria-hidden /> {formatMinutes(total)}</span>
        {s.cuisine && <span>{label(s.cuisine)}</span>}
        {s.difficulty && <span>{label(s.difficulty)}</span>}
        {s.servings > 0 && <span>Serves {s.servings}</span>}
      </p>
      {s.dietaryTags?.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1">{s.dietaryTags.map((t) => <Badge key={t}>{label(t)}</Badge>)}</div>
      )}
      {s.matchedIngredients?.length > 0 && (
        <p className="mt-3 text-sm"><span className="font-medium text-forest-700">You have:</span> {s.matchedIngredients.join(', ')}</p>
      )}
      {s.missingIngredients?.length > 0 && (
        <p className="mt-1 text-sm"><span className="font-medium text-terracotta-700">You'll also need:</span> {s.missingIngredients.join(', ')}</p>
      )}
      {!existing && s.instructions?.length > 0 && (
        <details className="mt-3 text-sm">
          <summary className="cursor-pointer font-medium text-forest-700">Ingredients and steps</summary>
          <ul className="mt-2 list-disc space-y-0.5 pl-5 text-ink-700">
            {s.ingredients.map((i, k) => <li key={k}>{[i.quantity, i.unit, i.name].filter((x) => x != null && x !== '').join(' ')}</li>)}
          </ul>
          <ol className="mt-2 list-decimal space-y-1 pl-5 text-ink-700">{s.instructions.map((t, k) => <li key={k}>{t}</li>)}</ol>
        </details>
      )}
      <div className="mt-auto pt-4">
        {existing ? (
          <Link to={`/recipes/${s.existingRecipeId}/${s.existingRecipeSlug ?? ''}`}
            className="inline-flex h-9 items-center gap-1.5 rounded-xl bg-forest-700 px-3 text-sm font-medium text-white hover:bg-forest-800">
            View recipe <ArrowRight className="h-4 w-4" aria-hidden />
          </Link>
        ) : (
          <Button size="sm" onClick={onSave}><Save className="h-4 w-4" aria-hidden /> Save as my draft</Button>
        )}
      </div>
    </li>
  );
}
