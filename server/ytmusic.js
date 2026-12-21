import { Innertube, Platform, UniversalCache } from 'youtubei.js';

// Enable JS signature/n-param deciphering for WEB_REMIX streams
Platform.shim.eval = async (data, env) => {
  const properties = [];
  if (env.n) properties.push(`n: exportedVars.nFunction(${JSON.stringify(env.n)})`);
  if (env.sig) properties.push(`sig: exportedVars.sigFunction(${JSON.stringify(env.sig)})`);
  const code = `${data.output}\nreturn { ${properties.join(', ')} };`;
  return new Function(code)();
};

let innertubePromise = null;

/**
 * Returns a singleton Innertube instance with caching enabled.
 */
export async function getClient() {
  if (!innertubePromise) {
    innertubePromise = Innertube.create({
      cache: new UniversalCache(false),
      generate_session_locally: true,
      ...(process.env.YOUTUBE_COOKIE ? { cookie: process.env.YOUTUBE_COOKIE } : {}),
    }).catch((err) => {
      innertubePromise = null;
      throw err;
    });
  }
  return innertubePromise;
}

/**
 * Extracts the highest-resolution thumbnail URL from various youtubei.js node shapes.
 */
function pickThumbnail(node) {
  const thumbs =
    node?.thumbnail?.contents ||
    node?.thumbnails ||
    node?.thumbnail ||
    [];
  if (Array.isArray(thumbs) && thumbs.length > 0) {
    // Pick the largest thumbnail
    const sorted = [...thumbs].sort((a, b) => (b.width || 0) - (a.width || 0));
    return sorted[0]?.url || '';
  }
  if (typeof thumbs === 'string') return thumbs;
  return '';
}

/**
 * Extracts a clean text string from Text / Run objects or plain strings.
 */
function textOf(val) {
  if (!val) return '';
  if (typeof val === 'string') return val;
  if (typeof val.toString === 'function' && val.toString() !== '[object Object]') {
    return val.toString();
  }
  if (Array.isArray(val.runs)) {
    return val.runs.map((r) => r.text).join('');
  }
  return val.text || '';
}

/**
 * Normalizes a youtubei.js music item (song, video, album, playlist, artist) into a uniform DTO.
 */
export function normalizeItem(item) {
  if (!item) return null;

  const id =
    item.id ||
    item.video_id ||
    item.browse_id ||
    item.endpoint?.payload?.videoId ||
    item.endpoint?.payload?.browseId ||
    null;

  if (!id) return null;

  // Moods & genres navigation buttons
  if (item.type === 'MusicNavigationButton' || item.button_text) {
    const label = textOf(item.button_text) || textOf(item.title) || 'Mood';
    return {
      id: `${id}:${item.endpoint?.payload?.params || label}`,
      videoId: null,
      browseId: item.endpoint?.payload?.browseId || id,
      params: item.endpoint?.payload?.params || null,
      type: 'mood',
      title: label,
      subtitle: 'Mood & Genre',
      artists: [],
      album: null,
      duration: '',
      durationSeconds: 0,
      thumbnail: '',
      isExplicit: false,
    };
  }

  let itemType = (item.item_type || item.type || '').toLowerCase();
  if (itemType.includes('song')) itemType = 'song';
  else if (itemType.includes('video')) itemType = 'video';
  else if (itemType.includes('album')) itemType = 'album';
  else if (itemType.includes('playlist')) itemType = 'playlist';
  else if (itemType.includes('artist')) itemType = 'artist';
  else if (item.video_id || item.endpoint?.payload?.videoId) itemType = 'song';
  else if (String(id).startsWith('VL') || String(id).startsWith('PL') || String(id).startsWith('RD')) itemType = 'playlist';
  else if (String(id).startsWith('MPRE')) itemType = 'album';
  else if (String(id).startsWith('UC')) itemType = 'artist';
  else itemType = 'song';

  const artistsArr = Array.isArray(item.artists)
    ? item.artists.map((a) => ({
        name: a.name || textOf(a),
        id: a.channel_id || a.endpoint?.payload?.browseId || null,
      }))
    : [];

  const title = textOf(item.title) || textOf(item.name) || 'Untitled';
  const subtitle =
    textOf(item.subtitle) ||
    artistsArr.map((a) => a.name).filter(Boolean).join(', ') ||
    textOf(item.author) ||
    '';

  const duration =
    item.duration?.text ||
    (typeof item.duration === 'string' ? item.duration : '') ||
    '';

  const durationSeconds = item.duration?.seconds || 0;

  return {
    id,
    videoId: itemType === 'song' || itemType === 'video' ? item.video_id || item.id || id : null,
    browseId: itemType !== 'song' && itemType !== 'video' ? item.browse_id || item.id || id : null,
    type: itemType,
    title,
    subtitle,
    artists: artistsArr,
    album: item.album ? { name: textOf(item.album.name || item.album), id: item.album.id || null } : null,
    duration,
    durationSeconds,
    thumbnail: pickThumbnail(item),
    isExplicit: Boolean(
      Array.isArray(item.badges) &&
        item.badges.some((b) => b?.label?.toLowerCase?.().includes('explicit'))
    ),
  };
}

/**
 * Normalizes a shelf/section of items from Home or Explore feeds.
 */
function normalizeSection(section) {
  const title = textOf(section?.header?.title) || textOf(section?.title) || 'Recommended';
  const rawItems = section?.contents || section?.items || [];
  const items = rawItems.map(normalizeItem).filter(Boolean);
  if (items.length === 0) return null;
  const isMoods = items.every((it) => it.type === 'mood');
  return { title, items, ...(isMoods ? { layout: 'moods' } : {}) };
}

export async function getMoodDetails(title) {
  const [playlistsRes, songsRes] = await Promise.allSettled([
    searchMusic(`${title} mood playlist`, 'playlist'),
    searchMusic(`${title} music`, 'song'),
  ]);

  const sections = [];
  if (playlistsRes.status === 'fulfilled') {
    const items = playlistsRes.value.groups.flatMap((g) => g.items).slice(0, 12);
    if (items.length > 0) sections.push({ title: `${title} Playlists`, items });
  }
  if (songsRes.status === 'fulfilled') {
    const items = songsRes.value.groups.flatMap((g) => g.items).slice(0, 15);
    if (items.length > 0) sections.push({ title: `${title} Tracks`, items, layout: 'tracks' });
  }

  return {
    id: title,
    title,
    subtitle: 'Moods & Genres',
    thumbnail: sections[0]?.items?.[0]?.thumbnail || '',
    sections,
  };
}

export async function getHomeFeed() {
  const yt = await getClient();
  const feed = await yt.music.getHomeFeed();
  const sections = (feed.sections || []).map(normalizeSection).filter(Boolean);
  return { sections };
}

const LANGUAGE_QUERIES = {
  english: 'English',
  hindi: 'Hindi Bollywood',
  malayalam: 'Malayalam',
  tamil: 'Tamil',
  telugu: 'Telugu',
  punjabi: 'Punjabi',
  kannada: 'Kannada',
  korean: 'K-Pop Korean',
  spanish: 'Spanish Latin',
};

export async function getLanguageFeed(lang) {
  const key = String(lang || '').toLowerCase();
  const label = LANGUAGE_QUERIES[key];
  if (!label) {
    return getHomeFeed();
  }

  const [songsRes, playlistsRes, albumsRes] = await Promise.allSettled([
    searchMusic(`${label} hit songs`, 'song'),
    searchMusic(`${label} hits playlist`, 'playlist'),
    searchMusic(`${label} album`, 'album'),
  ]);

  const sections = [];

  if (playlistsRes.status === 'fulfilled') {
    const items = playlistsRes.value.groups.flatMap((g) => g.items).slice(0, 12);
    if (items.length > 0) {
      sections.push({ title: `${label} Playlists`, items, layout: 'grid' });
    }
  }

  if (songsRes.status === 'fulfilled') {
    const items = songsRes.value.groups.flatMap((g) => g.items).slice(0, 15);
    if (items.length > 0) {
      sections.push({ title: `Top ${label} Songs`, items, layout: 'tracks' });
    }
  }

  if (albumsRes.status === 'fulfilled') {
    const items = albumsRes.value.groups.flatMap((g) => g.items).slice(0, 12);
    if (items.length > 0) {
      sections.push({ title: `${label} Albums`, items, layout: 'grid' });
    }
  }

  return { lang: key, sections };
}

export async function getExploreFeed() {
  const yt = await getClient();
  const explore = await yt.music.getExplore();
  const sections = (explore.sections || []).map(normalizeSection).filter(Boolean);
  return { sections };
}

export async function searchMusic(query, type = 'all') {
  const yt = await getClient();
  const options = type && type !== 'all' ? { type } : {};
  const results = await yt.music.search(query, options);

  const groups = [];
  const rawShelves = results.results || results.contents || [];

  const flatItems = [];

  for (const shelf of rawShelves) {
    if (!shelf) continue;

    // MusicCardShelf (Top Result card + optional nested items)
    if (shelf.type === 'MusicCardShelf') {
      const topItem = normalizeItem({
        ...shelf,
        id: shelf.on_tap?.payload?.videoId || shelf.on_tap?.payload?.browseId || shelf.id,
        video_id: shelf.on_tap?.payload?.videoId,
        browse_id: shelf.on_tap?.payload?.browseId,
        endpoint: shelf.on_tap,
      });
      const nested = (shelf.contents || []).map(normalizeItem).filter(Boolean);
      const combined = [topItem, ...nested].filter(Boolean);
      if (combined.length > 0) {
        groups.push({ title: 'Top Result', items: combined });
      }
      continue;
    }

    // ItemSection or MusicShelf wrapping items
    if (Array.isArray(shelf.contents) && shelf.contents.length > 0) {
      const shelfTitle = textOf(shelf.title) || textOf(shelf.header?.title);
      const items = [];
      for (const child of shelf.contents) {
        if (Array.isArray(child?.contents)) {
          items.push(...child.contents.map(normalizeItem).filter(Boolean));
        } else {
          const norm = normalizeItem(child);
          if (norm) items.push(norm);
        }
      }
      if (items.length > 0) {
        if (shelfTitle) {
          groups.push({ title: shelfTitle, items });
        } else {
          flatItems.push(...items);
        }
      }
      continue;
    }

    const single = normalizeItem(shelf);
    if (single) flatItems.push(single);
  }

  if (flatItems.length > 0) {
    groups.push({ title: groups.length > 0 ? 'More Results' : 'Results', items: flatItems });
  }

  // Fallback for direct songs/videos/albums properties if present
  if (groups.length === 0) {
    for (const key of ['songs', 'videos', 'albums', 'artists', 'playlists']) {
      if (results[key]?.contents) {
        const items = results[key].contents.map(normalizeItem).filter(Boolean);
        if (items.length > 0) {
          groups.push({
            title: key.charAt(0).toUpperCase() + key.slice(1),
            items,
          });
        }
      }
    }
  }

  return { query, groups };
}

export async function getSearchSuggestions(query) {
  const yt = await getClient();
  const sections = await yt.music.getSearchSuggestions(query);
  const queries = [];
  const items = [];

  for (const section of sections || []) {
    for (const entry of section?.contents || []) {
      const text = textOf(entry?.suggestion);
      if (text) {
        queries.push(text);
      } else {
        // Fallback name extraction for artist/song suggestions
        const fallbackTitle =
          textOf(entry?.title) ||
          textOf(entry?.name) ||
          textOf(entry?.flex_columns?.[0]?.title) ||
          '';
        const norm = normalizeItem({ ...entry, title: fallbackTitle || entry?.title });
        if (norm) items.push(norm);
      }
    }
  }

  return { queries: queries.slice(0, 6), items: items.slice(0, 5) };
}

export async function getAlbumDetails(albumId) {
  const yt = await getClient();
  const album = await yt.music.getAlbum(albumId);
  const header = album.header || {};
  const tracks = (album.contents || [])
    .map((track) => {
      const norm = normalizeItem(track);
      if (norm && !norm.thumbnail) {
        norm.thumbnail = pickThumbnail(header);
      }
      return norm;
    })
    .filter(Boolean);

  return {
    id: albumId,
    title: textOf(header.title) || 'Album',
    subtitle: textOf(header.subtitle) || '',
    description: textOf(header.description) || '',
    thumbnail: pickThumbnail(header),
    tracks,
  };
}

export async function getPlaylistDetails(playlistId) {
  const yt = await getClient();
  const playlist = await yt.music.getPlaylist(playlistId);
  const header = playlist.header || {};
  const tracks = (playlist.items || playlist.contents || []).map(normalizeItem).filter(Boolean);

  return {
    id: playlistId,
    title: textOf(header.title) || 'Playlist',
    subtitle: textOf(header.subtitle) || '',
    description: textOf(header.description) || '',
    thumbnail: pickThumbnail(header) || tracks[0]?.thumbnail || '',
    tracks,
  };
}

export async function getArtistDetails(artistId) {
  const yt = await getClient();
  const artist = await yt.music.getArtist(artistId);
  const header = artist.header || {};
  const sections = (artist.sections || []).map(normalizeSection).filter(Boolean);

  return {
    id: artistId,
    name: textOf(header.title) || 'Artist',
    description: textOf(header.description) || '',
    thumbnail: pickThumbnail(header),
    sections,
  };
}

export async function getUpNextQueue(videoId) {
  const yt = await getClient();
  const upNext = await yt.music.getUpNext(videoId);
  const tracks = (upNext.contents || []).map(normalizeItem).filter(Boolean);
  return { tracks };
}

export async function getTrackLyrics(videoId) {
  const yt = await getClient();
  try {
    const lyrics = await yt.music.getLyrics(videoId);
    if (!lyrics) return { lyrics: null, footer: null };
    return {
      lyrics: textOf(lyrics.description) || null,
      footer: textOf(lyrics.footer) || null,
    };
  } catch {
    return { lyrics: null, footer: null };
  }
}

const streamCache = new Map();
const STREAM_TTL_MS = 30 * 60 * 1000; // 30 minutes

export async function resolveAudioStream(videoId, forceRefresh = false) {
  const cached = !forceRefresh ? streamCache.get(videoId) : null;
  if (cached && cached.expiresAt > Date.now()) {
    return cached.data;
  }

  const yt = await getClient();
  const candidates = [];

  try {
    const info = await yt.music.getInfo(videoId);
    const progressive = info.streaming_data?.formats?.[0];
    const format = progressive || info.chooseFormat({ type: 'audio', quality: 'best' });
    if (format) {
      const url = format.url || (await format.decipher(yt.session.player));
      candidates.push({
        url,
        mimeType: format.mime_type || 'audio/mp4',
        contentLength: format.content_length ? Number(format.content_length) : null,
        title: info.basic_info?.title || 'JoMusic Track',
        artist: info.basic_info?.author || '',
      });
    }
  } catch {}

  try {
    const iosInfo = await yt.getBasicInfo(videoId, { client: 'IOS' });
    const iosFormat = iosInfo.chooseFormat({ type: 'audio', quality: 'best' });
    if (iosFormat?.url) {
      candidates.push({
        url: iosFormat.url,
        mimeType: iosFormat.mime_type || 'audio/mp4',
        contentLength: iosFormat.content_length ? Number(iosFormat.content_length) : null,
        title: iosInfo.basic_info?.title || 'JoMusic Track',
        artist: iosInfo.basic_info?.author || '',
      });
    }
  } catch {}

  if (candidates.length === 0) {
    throw new Error('No playable audio format found');
  }

  const data = { ...candidates[0], fallbacks: candidates.slice(1) };
  streamCache.set(videoId, { data, expiresAt: Date.now() + STREAM_TTL_MS });
  return data;
}
