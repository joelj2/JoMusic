const isNative = typeof window !== 'undefined' && Boolean(window.Capacitor?.isNativePlatform?.());
const DEFAULT_NATIVE_API = import.meta.env.VITE_API_URL || 'https://jomusic.onrender.com/api';

export function getApiBase() {
  if (!isNative) return '/api';
  try {
    const saved = localStorage.getItem('jomusic_api_url');
    if (saved) return saved.replace(/\/+$/, '');
  } catch {}
  return DEFAULT_NATIVE_API;
}

export function setApiBase(url) {
  const cleaned = String(url || '').trim().replace(/\/+$/, '');
  try {
    if (cleaned) localStorage.setItem('jomusic_api_url', cleaned);
    else localStorage.removeItem('jomusic_api_url');
  } catch {}
}

async function request(path) {
  const res = await fetch(`${getApiBase()}${path}`);
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export const api = {
  getHome: (lang = 'all') =>
    request(lang && lang !== 'all' ? `/home?lang=${encodeURIComponent(lang)}` : '/home'),
  getExplore: () => request('/explore'),
  getMood: (title) => request(`/mood?title=${encodeURIComponent(title)}`),
  search: (q, type = 'all') =>
    request(`/search?q=${encodeURIComponent(q)}&type=${encodeURIComponent(type)}`),
  getSuggestions: (q) => request(`/suggestions?q=${encodeURIComponent(q)}`),
  getAlbum: (id) => request(`/album/${encodeURIComponent(id)}`),
  getPlaylist: (id) => request(`/playlist/${encodeURIComponent(id)}`),
  getArtist: (id) => request(`/artist/${encodeURIComponent(id)}`),
  getUpNext: (videoId) => request(`/upnext/${encodeURIComponent(videoId)}`),
  getLyrics: (videoId) => request(`/lyrics/${encodeURIComponent(videoId)}`),
  getStreamUrl: (videoId, startSeconds = 0) =>
    `${getApiBase()}/stream/${encodeURIComponent(videoId)}${startSeconds > 0 ? `?t=${Math.floor(startSeconds)}` : ''}`,
  getDownloadUrl: (videoId, track) => {
    const params = new URLSearchParams();
    if (track?.title) params.set('title', track.title);
    if (track?.subtitle) params.set('artist', track.subtitle);
    const qs = params.toString();
    return `${getApiBase()}/download/${encodeURIComponent(videoId)}${qs ? `?${qs}` : ''}`;
  },
  downloadTrack: async (videoId, track) => {
    const url = api.getDownloadUrl(videoId, track);
    const res = await fetch(url);
    const contentType = res.headers.get('content-type') || '';
    if (!res.ok || !contentType.includes('audio')) {
      const msg = await res.text().catch(() => 'Download failed');
      throw new Error(msg || `Download failed (${res.status})`);
    }
    const blob = await res.blob();
    const blobUrl = URL.createObjectURL(blob);
    const name = track?.subtitle ? `${track.subtitle} - ${track.title}` : track?.title || 'track';
    const a = document.createElement('a');
    a.href = blobUrl;
    a.download = `${name.replace(/[<>:"/\\|?*]/g, '')}.mp3`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(blobUrl);
  },
};
