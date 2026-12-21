import express from 'express';
import cors from 'cors';
import path from 'path';
import { fileURLToPath } from 'url';
import { spawn } from 'child_process';
import { Readable } from 'stream';
import ffmpegPath from 'ffmpeg-static';
import {
  getHomeFeed,
  getLanguageFeed,
  getExploreFeed,
  getMoodDetails,
  searchMusic,
  getSearchSuggestions,
  getAlbumDetails,
  getPlaylistDetails,
  getArtistDetails,
  getUpNextQueue,
  getTrackLyrics,
  resolveAudioStream,
} from './ytmusic.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const app = express();
const PORT = process.env.PORT || 3001;

app.use(cors());
app.use(express.json());

// Health check
app.get('/api/health', (_req, res) => {
  res.json({ ok: true, service: 'JoMusic API' });
});

app.get('/api/home', async (req, res) => {
  try {
    const lang = String(req.query.lang || '').trim();
    const data = lang && lang !== 'all' ? await getLanguageFeed(lang) : await getHomeFeed();
    res.json(data);
  } catch (err) {
    console.error('Error /api/home:', err.message);
    res.status(500).json({ error: err.message || 'Failed to load home feed' });
  }
});

app.get('/api/explore', async (_req, res) => {
  try {
    const data = await getExploreFeed();
    res.json(data);
  } catch (err) {
    console.error('Error /api/explore:', err.message);
    res.status(500).json({ error: err.message || 'Failed to load explore feed' });
  }
});

app.get('/api/mood', async (req, res) => {
  const title = String(req.query.title || '').trim();
  if (!title) {
    return res.status(400).json({ error: 'Missing mood title' });
  }
  try {
    const data = await getMoodDetails(title);
    res.json(data);
  } catch (err) {
    console.error('Error /api/mood:', err.message);
    res.status(500).json({ error: err.message || 'Failed to load mood' });
  }
});

app.get('/api/search', async (req, res) => {
  const q = String(req.query.q || '').trim();
  const type = String(req.query.type || 'all').trim();
  if (!q) {
    return res.status(400).json({ error: 'Missing query parameter "q"' });
  }
  try {
    const data = await searchMusic(q, type);
    res.json(data);
  } catch (err) {
    console.error('Error /api/search:', err.message);
    res.status(500).json({ error: err.message || 'Search failed' });
  }
});

app.get('/api/suggestions', async (req, res) => {
  const q = String(req.query.q || '').trim();
  if (!q) {
    return res.json({ queries: [], items: [] });
  }
  try {
    const data = await getSearchSuggestions(q);
    res.json(data);
  } catch (err) {
    console.error('Error /api/suggestions:', err.message);
    res.json({ queries: [], items: [] });
  }
});

app.get('/api/album/:id', async (req, res) => {
  try {
    const data = await getAlbumDetails(req.params.id);
    res.json(data);
  } catch (err) {
    console.error('Error /api/album:', err.message);
    res.status(500).json({ error: err.message || 'Failed to load album' });
  }
});

app.get('/api/playlist/:id', async (req, res) => {
  try {
    const data = await getPlaylistDetails(req.params.id);
    res.json(data);
  } catch (err) {
    console.error('Error /api/playlist:', err.message);
    res.status(500).json({ error: err.message || 'Failed to load playlist' });
  }
});

app.get('/api/artist/:id', async (req, res) => {
  try {
    const data = await getArtistDetails(req.params.id);
    res.json(data);
  } catch (err) {
    console.error('Error /api/artist:', err.message);
    res.status(500).json({ error: err.message || 'Failed to load artist' });
  }
});

app.get('/api/upnext/:videoId', async (req, res) => {
  try {
    const data = await getUpNextQueue(req.params.videoId);
    res.json(data);
  } catch (err) {
    console.error('Error /api/upnext:', err.message);
    res.status(500).json({ error: err.message || 'Failed to load up-next queue' });
  }
});

app.get('/api/lyrics/:videoId', async (req, res) => {
  try {
    const data = await getTrackLyrics(req.params.videoId);
    res.json(data);
  } catch (err) {
    console.error('Error /api/lyrics:', err.message);
    res.status(500).json({ error: err.message || 'Failed to load lyrics' });
  }
});

// Stream proxy with bounded Range chunking (YouTube IOS streams reject open-ended/no-Range requests with 403)
const CHUNK_SIZE = 512 * 1024; // 512 KB per upstream range request

async function pipeStreamRange(url, start, end, res, isAborted) {
  const upstream = await fetch(url, {
    headers: { Range: `bytes=${start}-${end}` },
  });

  if (!upstream.ok && upstream.status !== 206) {
    throw new Error(`Upstream returned ${upstream.status}`);
  }
  if (!upstream.body) return;

  const reader = upstream.body.getReader();
  while (true) {
    if (isAborted() || res.writableEnded) {
      await reader.cancel().catch(() => {});
      break;
    }
    const { done, value } = await reader.read();
    if (done) break;
    if (!res.writableEnded) {
      const canContinue = res.write(Buffer.from(value));
      if (!canContinue) {
        await new Promise((resolve) => res.once('drain', resolve));
      }
    }
  }
}

app.get('/api/stream/:videoId', async (req, res) => {
  let aborted = false;
  req.on('close', () => {
    aborted = true;
  });

  try {
    const { url, mimeType, contentLength } = await resolveAudioStream(req.params.videoId);
    const cleanMime = mimeType.split(';')[0];

    let totalLength = contentLength;
    if (!totalLength) {
      // Probe first byte to discover total length
      const probe = await fetch(url, { headers: { Range: 'bytes=0-0' } });
      const cr = probe.headers.get('content-range');
      const match = cr && cr.match(/\/(\d+)$/);
      if (match) totalLength = Number(match[1]);
    }

    const rangeHeader = req.headers.range;
    res.setHeader('Content-Type', cleanMime);
    res.setHeader('Accept-Ranges', 'bytes');

    if (rangeHeader && totalLength) {
      const match = rangeHeader.match(/bytes=(\d+)-(\d*)/);
      const start = match ? Number(match[1]) : 0;
      const requestedEnd = match && match[2] ? Math.min(Number(match[2]), totalLength - 1) : totalLength - 1;

      if (start >= totalLength || start > requestedEnd) {
        res.status(416).setHeader('Content-Range', `bytes */${totalLength}`);
        return res.end();
      }

      res.status(206);
      res.setHeader('Content-Range', `bytes ${start}-${requestedEnd}/${totalLength}`);
      res.setHeader('Content-Length', requestedEnd - start + 1);

      let offset = start;
      while (offset <= requestedEnd && !aborted && !res.writableEnded) {
        const chunkEnd = Math.min(offset + CHUNK_SIZE - 1, requestedEnd);
        await pipeStreamRange(url, offset, chunkEnd, res, () => aborted);
        offset = chunkEnd + 1;
      }
      if (!res.writableEnded) res.end();
      return;
    }

    // No Range header: stream full audio sequentially in bounded chunks
    res.status(200);
    if (totalLength) {
      res.setHeader('Content-Length', totalLength);
    }

    let offset = 0;
    const limit = totalLength || Infinity;
    while (offset < limit && !aborted && !res.writableEnded) {
      const end = totalLength
        ? Math.min(offset + CHUNK_SIZE - 1, totalLength - 1)
        : offset + CHUNK_SIZE - 1;
      await pipeStreamRange(url, offset, end, res, () => aborted);
      offset = end + 1;
      if (!totalLength) break;
    }
    if (!res.writableEnded) res.end();
  } catch (err) {
    console.error('Error /api/stream:', err.message);
    if (!res.headersSent) {
      res.status(500).json({ error: err.message || 'Stream failed' });
    } else if (!res.writableEnded) {
      res.end();
    }
  }
});

// Download track as 320kbps MP3 to user's device
app.get('/api/download/:videoId', async (req, res) => {
  if (!ffmpegPath) {
    return res.status(500).type('text/plain').send('ffmpeg binary not available');
  }

  try {
    const resolved = await resolveAudioStream(req.params.videoId, true);
    const urlsToTry = [resolved.url, ...(resolved.fallbacks || []).map((f) => f.url)].filter(Boolean);
    const trackTitle = String(req.query.title || resolved.title || 'JoMusic Track').trim();
    const trackArtist = String(req.query.artist || resolved.artist || '').trim();
    const rawName = trackArtist ? `${trackArtist} - ${trackTitle}` : trackTitle;
    const safeFilename = rawName.replace(/[<>:"/\\|?*\x00-\x1F]/g, '').slice(0, 120) || 'track';

    let upstream = null;
    for (const candidateUrl of urlsToTry) {
      const attempt = await fetch(candidateUrl, {
        headers: {
          Origin: 'https://music.youtube.com',
          Referer: 'https://music.youtube.com/',
        },
      });
      if (attempt.ok && attempt.body) {
        upstream = attempt;
        break;
      }
    }

    if (!upstream) {
      return res
        .status(502)
        .type('text/plain')
        .send('Download blocked by YouTube on this server IP. Try again or run locally.');
    }

    res.setHeader('Content-Type', 'audio/mpeg');
    res.setHeader('Content-Disposition', `attachment; filename="${safeFilename}.mp3"`);

    const ffmpeg = spawn(ffmpegPath, [
      '-hide_banner',
      '-loglevel',
      'error',
      '-i',
      'pipe:0',
      '-vn',
      '-acodec',
      'libmp3lame',
      '-b:a',
      '320k',
      '-metadata',
      `title=${trackTitle}`,
      ...(trackArtist ? ['-metadata', `artist=${trackArtist}`] : []),
      '-f',
      'mp3',
      'pipe:1',
    ]);

    const nodeReadable = Readable.fromWeb(upstream.body);
    nodeReadable.pipe(ffmpeg.stdin);
    ffmpeg.stdout.pipe(res);

    ffmpeg.stderr.on('data', (chunk) => {
      console.error('ffmpeg:', chunk.toString());
    });

    ffmpeg.on('error', (err) => {
      console.error('ffmpeg spawn error:', err.message);
      if (!res.writableEnded) res.end();
    });

    req.on('close', () => {
      nodeReadable.destroy();
      ffmpeg.kill('SIGKILL');
    });
  } catch (err) {
    console.error('Error /api/download:', err.message);
    if (!res.headersSent) {
      res.status(500).type('text/plain').send(err.message || 'Download failed');
    } else if (!res.writableEnded) {
      res.end();
    }
  }
});

// Serve built frontend in production
if (process.env.NODE_ENV === 'production') {
  const distPath = path.resolve(__dirname, '../dist');
  app.use(express.static(distPath));
  app.get('*', (_req, res) => {
    res.sendFile(path.join(distPath, 'index.html'));
  });
}

app.listen(PORT, () => {
  console.log(`JoMusic API server listening on http://localhost:${PORT}`);
});
