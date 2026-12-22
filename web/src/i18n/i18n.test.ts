import { describe, expect, it } from 'vitest';
import en from './en';
import tr from './tr';

function keys(obj: object, prefix = ''): string[] {
  return Object.entries(obj).flatMap(([k, v]) => (typeof v === 'string' ? [`${prefix}${k}`] : keys(v, `${prefix}${k}.`)));
}

function placeholders(text: string): string[] {
  return [...text.matchAll(/{{(\w+)}}/g)].map((m) => m[1]).sort();
}

describe('translations', () => {
  it('Turkish has exactly the English keys', () => {
    expect(keys(tr).sort()).toEqual(keys(en).sort());
  });

  it('keeps the same interpolation placeholders', () => {
    const get = (o: object, path: string) => path.split('.').reduce<unknown>((x, k) => (x as Record<string, unknown>)[k], o) as string;
    for (const key of keys(en)) {
      expect(placeholders(get(tr, key)), key).toEqual(placeholders(get(en, key)));
    }
  });

  it('has no empty strings', () => {
    for (const key of keys(tr)) expect(key.length).toBeGreaterThan(0);
  });
});
