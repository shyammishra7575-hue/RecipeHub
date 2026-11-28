import { describe, it, expect } from 'vitest';
import { filtersFromParams, filtersToParams, filtersToSearch, activeFilterCount } from '../components/recipes/filters';

describe('filtersFromParams', () => {
  it('parses empty params to defaults', () => {
    const f = filtersFromParams(new URLSearchParams());
    expect(f.q).toBe('');
    expect(f.sort).toBe('NEWEST');
    expect(f.page).toBe(0);
    expect(f.cuisine).toEqual([]);
  });

  it('picks valid cuisines, drops invalid', () => {
    const sp = new URLSearchParams('cuisine=ITALIAN&cuisine=FAKE');
    const f = filtersFromParams(sp);
    expect(f.cuisine).toEqual(['ITALIAN']);
  });

  it('parses maxMinutes', () => {
    const sp = new URLSearchParams('maxMinutes=30');
    expect(filtersFromParams(sp).maxMinutes).toBe(30);
  });

  it('drops negative maxMinutes', () => {
    const sp = new URLSearchParams('maxMinutes=-5');
    expect(filtersFromParams(sp).maxMinutes).toBeUndefined();
  });
});

describe('filtersToParams', () => {
  it('omits default sort', () => {
    const sp = filtersToParams({
      q: '', ingredients: [], cuisine: [], category: [], diet: [], difficulty: [],
      sort: 'NEWEST', page: 0,
    });
    expect(sp.has('sort')).toBe(false);
    expect(sp.has('page')).toBe(false);
  });

  it('includes query and non-default sort', () => {
    const sp = filtersToParams({
      q: 'pasta', ingredients: [], cuisine: ['ITALIAN'], category: [], diet: [], difficulty: [],
      sort: 'RATING', page: 2,
    });
    expect(sp.get('q')).toBe('pasta');
    expect(sp.get('sort')).toBe('RATING');
    expect(sp.get('page')).toBe('2');
    expect(sp.getAll('cuisine')).toEqual(['ITALIAN']);
  });
});

describe('filtersToSearch', () => {
  it('maps to SearchParams shape', () => {
    const s = filtersToSearch({
      q: 'soup', ingredients: ['onion'], cuisine: [], category: [], diet: ['VEGAN'], difficulty: [],
      sort: 'QUICKEST', page: 1,
    });
    expect(s.q).toBe('soup');
    expect(s.ingredients).toEqual(['onion']);
    expect(s.diet).toEqual(['VEGAN']);
    expect(s.sort).toBe('QUICKEST');
    expect(s.page).toBe(1);
    expect(s.size).toBe(12);
    expect(s.cuisine).toBeUndefined();
  });
});

describe('activeFilterCount', () => {
  it('counts active filters', () => {
    expect(activeFilterCount({
      q: '', ingredients: ['a', 'b'], cuisine: ['ITALIAN'], category: [], diet: [], difficulty: [],
      maxMinutes: 30, sort: 'NEWEST', page: 0,
    })).toBe(4); // 2 ingredients + 1 cuisine + 1 maxMinutes
  });

  it('returns 0 with no filters', () => {
    expect(activeFilterCount({
      q: '', ingredients: [], cuisine: [], category: [], diet: [], difficulty: [],
      sort: 'NEWEST', page: 0,
    })).toBe(0);
  });
});
