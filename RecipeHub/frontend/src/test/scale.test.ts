import { describe, it, expect } from 'vitest';
import { scaleQuantity, formatQuantity } from '../utils/scale';

describe('scaleQuantity', () => {
  it('scales proportionally', () => {
    expect(scaleQuantity(2, 4, 8)).toBe(4);
  });

  it('returns null for null/undefined', () => {
    expect(scaleQuantity(null, 4, 8)).toBeNull();
    expect(scaleQuantity(undefined, 4, 8)).toBeNull();
  });

  it('returns original for zero base', () => {
    expect(scaleQuantity(3, 0, 4)).toBe(3);
  });

  it('handles fractional result', () => {
    expect(scaleQuantity(1, 4, 6)).toBeCloseTo(1.5);
  });
});

describe('formatQuantity', () => {
  it('returns empty for null', () => {
    expect(formatQuantity(null)).toBe('');
  });

  it('shows whole numbers', () => {
    expect(formatQuantity(3)).toBe('3');
  });

  it('renders ½', () => {
    expect(formatQuantity(0.5)).toBe('½');
  });

  it('renders 1½', () => {
    expect(formatQuantity(1.5)).toBe('1½');
  });

  it('rounds large values', () => {
    expect(formatQuantity(25.3)).toBe('25');
  });

  it('renders ¼', () => {
    expect(formatQuantity(0.25)).toBe('¼');
  });

  it('renders ¾', () => {
    expect(formatQuantity(2.75)).toBe('2¾');
  });
});
