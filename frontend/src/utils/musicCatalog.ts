import { Capacitor, registerPlugin } from '@capacitor/core';
import type { SongItem } from '../types';
import { apiFetch } from './api';

interface MusicCatalog {
  search(options: { query: string }): Promise<{ items: SongItem[] }>;
  radio(options: { videoId: string }): Promise<{ items: SongItem[] }>;
}

const catalog = registerPlugin<MusicCatalog>('MusicCatalog');

async function lookup(endpoint: string, nativeLookup: () => Promise<{ items: SongItem[] }>) {
  if (Capacitor.getPlatform() === 'android') {
    return (await nativeLookup()).items;
  }
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 12000);
  try {
    const response = await apiFetch(endpoint, { signal: controller.signal });
    if (!response.ok) throw new Error(`Music lookup failed (${response.status})`);
    const { items } = await response.json();
    return Array.isArray(items) ? items as SongItem[] : [];
  } finally {
    clearTimeout(timer);
  }
}

export async function searchSongs(query: string) {
  return lookup('/api/search?' + new URLSearchParams({ q: query }), () => catalog.search({ query }));
}

export async function radioSongs(videoId: string, seed: string) {
  const items = await lookup('/api/radio/next?' + new URLSearchParams({ videoId, seed }), () => catalog.radio({ videoId }));
  return items.filter((item) => item.id !== videoId);
}
