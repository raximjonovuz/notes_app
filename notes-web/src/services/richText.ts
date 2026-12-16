import type { RichDocumentV3, V3TextBlock, V3ImageBlock } from '../types/note';

export interface ChecklistItem {
  id: string;
  text: string;
  checked: boolean;
}

// One visual line of a V3 text block. The Android app stores exactly one
// paragraph per line, in line order, so the web has to keep that shape.
interface Line {
  id: string;
  block: number;
  text: string;
  kind: string;
  checked: boolean;
  spans: any[];
}

const isImageBlock = (b: any): b is V3ImageBlock => b?.t === 'img';
const isTextBlock = (b: any): b is V3TextBlock => typeof b?.text === 'string' && !b.uri;

function readLines(doc: RichDocumentV3): Line[] {
  const out: Line[] = [];
  (doc.blocks as any[]).forEach((block, blockIndex) => {
    if (!isTextBlock(block)) return;
    let offset = 0;
    block.text.split('\n').forEach((raw, lineIndex) => {
      const start = offset;
      const end = start + raw.length;
      offset = end + 1;
      const paragraph: any = block.paragraphs?.[lineIndex];
      const markdown = paragraph ? null : parseChecklistLine(raw);
      out.push({
        id: `chk_${blockIndex}_${lineIndex}`,
        block: blockIndex,
        text: markdown?.isChecklist ? markdown.text : raw,
        kind: paragraph?.kind ?? (markdown?.isChecklist ? 'CHECKLIST' : 'BODY'),
        checked: paragraph ? !!paragraph.checked : !!markdown?.checked,
        spans: ((block.spans ?? []) as any[])
          .filter(s => s.start < end && s.end > start)
          .map(s => ({ ...s, start: Math.max(s.start, start) - start, end: Math.min(s.end, end) - start })),
      });
    });
  });
  return out;
}

// Keep formatting attached to the same characters after a line was edited.
function retextLine(line: Line, text: string): Line {
  if (line.text === text) return line;
  const old = line.text;
  const limit = Math.min(old.length, text.length);
  let prefix = 0;
  while (prefix < limit && old[prefix] === text[prefix]) prefix++;
  let suffix = 0;
  while (suffix < limit - prefix && old[old.length - 1 - suffix] === text[text.length - 1 - suffix]) suffix++;
  const oldEnd = old.length - suffix;
  const delta = text.length - old.length;
  const spans = line.spans
    .map(s => ({
      ...s,
      start: s.start < prefix ? s.start : s.start >= oldEnd ? s.start + delta : prefix,
      end: s.end <= prefix ? s.end : s.end >= oldEnd ? s.end + delta : text.length - suffix,
    }))
    .filter(s => s.start < s.end);
  return { ...line, text, spans };
}

// How likely `text` is an edited version of `old`: shared start and end.
function similarity(old: string, text: string): number {
  if (old === text) return 2 * old.length + 2;
  const limit = Math.min(old.length, text.length);
  let prefix = 0;
  while (prefix < limit && old[prefix] === text[prefix]) prefix++;
  let suffix = 0;
  while (suffix < limit - prefix && old[old.length - 1 - suffix] === text[text.length - 1 - suffix]) suffix++;
  return prefix + suffix + 0.5;
}

// Pairs old body lines with new ones, in order, choosing the most similar set.
function alignBody(oldLines: Line[], newTexts: string[]): Array<number | null> {
  const n = oldLines.length;
  const m = newTexts.length;
  const best = Array.from({ length: n + 1 }, () => new Array<number>(m + 1).fill(0));
  const pair = (i: number, j: number) => best[i + 1][j + 1] + similarity(oldLines[i].text, newTexts[j]);
  for (let i = n - 1; i >= 0; i--) {
    for (let j = m - 1; j >= 0; j--) {
      best[i][j] = Math.max(pair(i, j), best[i + 1][j], best[i][j + 1]);
    }
  }
  const source = new Array<number | null>(m).fill(null);
  for (let i = 0, j = 0; i < n && j < m;) {
    if (best[i][j] === pair(i, j)) source[j++] = i++;
    else if (best[i][j] === best[i + 1][j]) i++;
    else j++;
  }
  return source;
}

/**
 * Applies the web editor's plain view (body text, checklist, images) on top of
 * the stored document, so that formatting and blocks the web cannot show
 * (audio, for example) survive. Returns `raw` itself when nothing changed.
 */
export function updateNoteContent(
  raw: string,
  displayText: string,
  checklists: ChecklistItem[],
  images: string[]
): string {
  const parsed = parseNoteContent(raw);
  const key = (items: ChecklistItem[]) => JSON.stringify(items.map(i => [i.text, i.checked]));
  if (
    displayText === parsed.displayText &&
    key(checklists) === key(parsed.checklists) &&
    JSON.stringify(images) === JSON.stringify(parsed.images)
  ) {
    return raw;
  }
  const doc = parsed.v3Doc;
  if (!doc) return buildV3Content(displayText, checklists, images);

  const lines = readLines(doc);
  const replaced = new Map<Line, Line>();
  const after = new Map<Line | null, Line[]>();
  const insert = (anchor: Line | null, line: Line) => after.set(anchor, [...(after.get(anchor) ?? []), line]);
  const fresh = (text: string, kind: string, checked: boolean): Line =>
    ({ id: '', block: -1, text, kind, checked, spans: [] });

  const oldBody = lines.filter(l => l.kind !== 'CHECKLIST');
  const newTexts = displayText === '' && oldBody.length === 0 ? [] : displayText.split('\n');
  const source = alignBody(oldBody, newTexts);
  let anchor: Line | null = null;
  newTexts.forEach((text, j) => {
    const i = source[j];
    if (i === null) {
      insert(anchor, fresh(text, 'BODY', false));
    } else {
      anchor = oldBody[i];
      replaced.set(anchor, retextLine(anchor, text));
    }
  });

  const oldChecks = new Map(lines.filter(l => l.kind === 'CHECKLIST').map(l => [l.id, l]));
  let checkAnchor: Line | null = lines[lines.length - 1] ?? null;
  checklists.forEach(item => {
    const line = oldChecks.get(item.id);
    if (line) {
      checkAnchor = line;
      replaced.set(line, { ...retextLine(line, item.text), checked: item.checked });
    } else {
      insert(checkAnchor, fresh(item.text, 'CHECKLIST', item.checked));
    }
  });

  const writeText = (block: any, content: Line[]) => {
    let offset = 0;
    const paragraphs: any[] = [];
    const spans: any[] = [];
    for (const line of content) {
      const end = offset + line.text.length;
      paragraphs.push({ start: offset, end, kind: line.kind, checked: line.checked });
      line.spans.forEach(s => spans.push({ ...s, start: s.start + offset, end: s.end + offset }));
      offset = end + 1;
    }
    return { ...block, t: 'text', text: content.map(l => l.text).join('\n'), paragraphs, spans };
  };

  const remainingImages = [...images];
  let pendingHead = after.get(null) ?? [];
  const blocks: any[] = [];
  (doc.blocks as any[]).forEach((block, blockIndex) => {
    if (isImageBlock(block)) {
      const found = remainingImages.indexOf(block.uri);
      if (found >= 0) {
        remainingImages.splice(found, 1);
        blocks.push(block);
      }
      return;
    }
    if (!isTextBlock(block)) {
      blocks.push(block);
      return;
    }
    const content = [...pendingHead];
    pendingHead = [];
    for (const line of lines.filter(l => l.block === blockIndex)) {
      const kept = replaced.get(line);
      if (kept) content.push(kept);
      content.push(...(after.get(line) ?? []));
    }
    if (content.length > 0) blocks.push(writeText(block, content));
  });
  if (pendingHead.length > 0) blocks.unshift(writeText({}, pendingHead));
  remainingImages.forEach(uri => blocks.push({ t: 'img', uri }));

  return JSON.stringify({ ...doc, blocks });
}

export function parseNoteContent(raw: string): {
  isV3: boolean;
  v3Doc: RichDocumentV3 | null;
  displayText: string;
  checklists: ChecklistItem[];
  images: string[];
  audios?: string[];
} {
  if (!raw || typeof raw !== 'string') {
    return { isV3: false, v3Doc: null, displayText: '', checklists: [], images: [] };
  }

  const trimmed = raw.trimStart();
  if (trimmed.startsWith('{"v":3') || trimmed.startsWith('{"v": 3')) {
    try {
      const doc = JSON.parse(trimmed) as RichDocumentV3;
      if (doc && doc.v === 3 && Array.isArray(doc.blocks)) {
        const images = doc.blocks.filter(isImageBlock).map(b => b.uri);
        const lines = readLines(doc);
        const checklists: ChecklistItem[] = lines
          .filter(l => l.kind === 'CHECKLIST')
          .map(l => ({ id: l.id, text: l.text, checked: l.checked }));
        const displayText = lines.filter(l => l.kind !== 'CHECKLIST').map(l => l.text).join('\n');

        const audios = (doc.blocks as any[]).filter(b => b?.t === 'audio').map(b => b.uri as string);

        return { isV3: true, v3Doc: doc, displayText, checklists, images, audios };
      }
    } catch {
      // fallback to plain text parsing
    }
  }

  // Parse V2 JSON document envelope: {"v":2,"blocks":[...]}
  if (trimmed.startsWith('{"v":2') || trimmed.startsWith('{"v": 2') || (trimmed.startsWith('{') && trimmed.includes('"blocks"'))) {
    try {
      const doc = JSON.parse(trimmed);
      if (doc && Array.isArray(doc.blocks)) {
        const checklists: ChecklistItem[] = [];
        const normalLines: string[] = [];
        const images: string[] = [];

        const audios: string[] = [];

        doc.blocks.forEach((b: any, bIdx: number) => {
          if (!b) return;
          if (b.t === 'audio') {
            if (b.uri) audios.push(b.uri);
            return;
          }
          // Image block: { t: "img", uri: "..." } or { type: "image", uri: "..." }
          if (b.uri || b.t === 'img' || b.type === 'image') {
            const uri = b.uri || '';
            if (uri) images.push(uri);
            return;
          }
          // Text block: { t: "text", text: "...", check: false/true, ... }
          const text = typeof b.text === 'string' ? b.text : '';
          const isCheck = !!b.check;
          const lines = text.split('\n');

          lines.forEach((l: string, lIdx: number) => {
            const chk = parseChecklistLine(l);
            if (chk.isChecklist) {
              checklists.push({
                id: `chk_v2_${bIdx}_${lIdx}`,
                text: chk.text,
                checked: chk.checked,
              });
            } else if (isCheck) {
              checklists.push({
                id: `chk_v2_${bIdx}_${lIdx}`,
                text: l,
                checked: false,
              });
            } else {
              normalLines.push(l);
            }
          });
        });

        return {
          isV3: false,
          v3Doc: null,
          displayText: normalLines.join('\n'),
          checklists,
          images,
          audios,
        };
      }
    } catch {
      // fallback to plain text parsing
    }
  }

  // Plain text / markdown checklists fallback
  const lines = raw.split('\n');
  const checklists: ChecklistItem[] = [];
  const normalLines: string[] = [];
  const images: string[] = [];

  lines.forEach((l, idx) => {
    // Check for images like IMAGE|url
    if (l.startsWith('IMAGE|')) {
      images.push(l.substring(6).trim());
      return;
    }
    const chk = parseChecklistLine(l);
    if (chk.isChecklist) {
      checklists.push({
        id: `chk_${idx}`,
        text: chk.text,
        checked: chk.checked,
      });
    } else {
      normalLines.push(l);
    }
  });

  return {
    isV3: false,
    v3Doc: null,
    displayText: normalLines.join('\n'),
    checklists,
    images,
  };
}

export function parseChecklistLine(line: string): { isChecklist: boolean; checked: boolean; text: string } {
  const trimmed = line.trimStart();
  if (trimmed.startsWith('- [ ] ') || trimmed.startsWith('- [ ]')) {
    return { isChecklist: true, checked: false, text: trimmed.replace(/^- \[\s?\]\s?/, '') };
  }
  if (trimmed.startsWith('- [x] ') || trimmed.startsWith('- [x]') || trimmed.startsWith('- [X] ') || trimmed.startsWith('- [X]')) {
    return { isChecklist: true, checked: true, text: trimmed.replace(/^- \[[xX]\s?\]\s?/, '') };
  }
  return { isChecklist: false, checked: false, text: line };
}

export function buildV3Content(
  plainText: string,
  checklists: ChecklistItem[],
  images: string[] = []
): string {
  // If no checklists and no images, return plain text
  if (checklists.length === 0 && images.length === 0) {
    return plainText;
  }

  // Construct RichDocumentV3
  let fullText = '';
  const paragraphs: Array<{ start: number; end: number; kind: 'BODY' | 'CHECKLIST'; checked?: boolean }> = [];

  if (plainText.trim()) {
    for (const line of plainText.split('\n')) {
      if (fullText.length > 0 || paragraphs.length > 0) fullText += '\n';
      const start = fullText.length;
      fullText += line;
      paragraphs.push({ start, end: fullText.length, kind: 'BODY' });
    }
  }

  for (const item of checklists) {
    if (!item.text && item.text !== '') continue;
    if (fullText.length > 0 || paragraphs.length > 0) fullText += '\n';
    const start = fullText.length;
    fullText += item.text;
    paragraphs.push({
      start,
      end: fullText.length,
      kind: 'CHECKLIST',
      checked: item.checked,
    });
  }

  const blocks: any[] = [];
  if (fullText.length > 0 || paragraphs.length > 0) {
    blocks.push({
      t: 'text',
      text: fullText,
      paragraphs,
      spans: [],
    });
  }

  for (const img of images) {
    blocks.push({
      t: 'img',
      uri: img,
    });
  }

  const doc: RichDocumentV3 = {
    v: 3,
    blocks,
  };

  return JSON.stringify(doc);
}
