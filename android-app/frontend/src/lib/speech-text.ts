/** Split text below Android's TTS input limit, preferring sentence and word breaks. */
export function speechChunks(text: string, limit = 3000): string[] {
  if (!Number.isInteger(limit) || limit < 2) throw new RangeError('Speech limit must be at least 2');
  const chunks: string[] = [];
  let rest = text.trim();
  while (rest.length > limit) {
    let end = limit;
    // Never split a UTF-16 surrogate pair.
    if (/[\uD800-\uDBFF]/.test(rest[end - 1])) end--;
    const head = rest.slice(0, end);
    const sentences = [...head.matchAll(/[.!?…।]["”'’]?(?=\s)/g)];
    const spaces = [...head.matchAll(/\s+/g)];
    const sentence = sentences[sentences.length - 1];
    const space = spaces[spaces.length - 1];
    const cut = sentence && sentence.index! >= end / 2
      ? sentence.index! + sentence[0].length
      : space && space.index! >= end / 2 ? space.index! : end;
    chunks.push(rest.slice(0, cut).trim());
    rest = rest.slice(cut).trimStart();
  }
  if (rest) chunks.push(rest);
  return chunks;
}
