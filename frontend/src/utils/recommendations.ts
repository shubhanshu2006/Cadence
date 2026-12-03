import type { SongItem } from '../types';
import { radioSongs } from './musicCatalog';

const pending = new Map<string, Promise<SongItem[]>>();

export function uniqueSongs(songs: SongItem[]): SongItem[] {
  const seen = new Set<string>();
  return songs.filter((song) => {
    if (!song?.id || seen.has(song.id)) return false;
    seen.add(song.id);
    return true;
  });
}

export function mixSongs(groups: SongItem[][], limit: number): SongItem[] {
  const result: SongItem[] = [];
  const seen = new Set<string>();
  for (let index = 0; groups.some((group) => index < group.length); index++) {
    for (const group of groups) {
      const song = group[index];
      if (!song || seen.has(song.id)) continue;
      seen.add(song.id);
      result.push(song);
      if (result.length === limit) return result;
    }
  }
  return result;
}

export function getRelatedSongs(song: SongItem): Promise<SongItem[]> {
  const existing = pending.get(song.id);
  if (existing) return existing;
  const artist = song.artists?.find((item) => item.name && item.name !== 'Various Artists')?.name;
  const seed = artist || song.title;
  const request = radioSongs(song.id, seed)
    .then(uniqueSongs)
    .catch(() => [])
    .finally(() => pending.delete(song.id));
  pending.set(song.id, request);
  return request;
}
