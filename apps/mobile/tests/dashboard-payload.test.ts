import { gzipSync } from 'node:zlib';
import { expect, it } from 'vitest';
import type { CareTaskDto } from '../src/api/types';
import { buildAttention, buildUpcomingEvents } from '../src/lib/dashboard';

it('keeps both ordered card lists when the server omits DONE history', () => {
  const now = new Date('2026-11-13T12:00:00Z');
  const tasks = Array.from({ length: 1000 }, (_, i): CareTaskDto => {
    const dueAt = new Date(now.getTime() + (i - 989.5) * 3600000).toISOString();
    return {
      id: i + 1, petId: 1, petName: 'Rex', title: `Walk ${i + 1}`, type: 'OTHER', dueAt,
      status: i < 980 ? 'DONE' : 'PENDING', recurrenceRule: null,
      createdAt: '2026-09-01T10:00:00Z', updatedAt: i < 980 ? dueAt : '2026-09-01T10:00:00Z',
    };
  });
  const upcoming = tasks.filter(task => task.status === 'PENDING');
  const cards = (rows: CareTaskDto[]) => ({
    attention: buildAttention(rows, [], [], 6, now),
    events: buildUpcomingEvents(rows, [], 8, now),
  });
  const result = cards(upcoming);
  expect(result).toEqual(cards(tasks));
  expect(result.attention.overdueCount).toBe(10);
  expect(result.attention.items).toHaveLength(6);
  expect(result.events).toHaveLength(8);
  for (const rows of [tasks, upcoming]) {
    const json = JSON.stringify(rows);
    console.info(rows.length, 'tasks, bytes (JSON, gzip):', Buffer.byteLength(json), gzipSync(json).length);
  }
});
