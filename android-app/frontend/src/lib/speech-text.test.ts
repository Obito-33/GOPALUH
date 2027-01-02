import { describe, expect, it } from 'vitest';
import { speechChunks } from './speech-text';

describe('speechChunks', () => {
  it('keeps short mixed Tamil and English speech intact', () => {
    expect(speechChunks('  Settings-ஐ திறங்க.  ')).toEqual(['Settings-ஐ திறங்க.']);
  });
  it('prefers sentence boundaries and retains all words', () => {
    expect(speechChunks('Hello there. அடுத்து பேசலாம். Thank you.', 20))
      .toEqual(['Hello there.', 'அடுத்து பேசலாம்.', 'Thank you.']);
  });
  it('bounds long unbroken text without splitting surrogate pairs', () => {
    const text = 'a😀'.repeat(30);
    const chunks = speechChunks(text, 8);
    expect(chunks.join('')).toBe(text);
    expect(chunks.every((chunk) => chunk.length <= 8 && !/[\uD800-\uDBFF]$/.test(chunk))).toBe(true);
  });
  it('handles empty input and invalid limits', () => {
    expect(speechChunks('  ')).toEqual([]);
    expect(() => speechChunks('hello', 1)).toThrow(RangeError);
  });
});
