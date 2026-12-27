import React, { createContext, useContext, useEffect, useRef, useState, useCallback } from 'react';
import { api } from '../api/client.js';

const PlayerContext = createContext(null);

const STORAGE_LIKED = 'jomusic_liked_tracks';
const STORAGE_RECENT = 'jomusic_recent_tracks';

function loadJson(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    return raw ? JSON.parse(raw) : fallback;
  } catch {
    return fallback;
  }
}

let ytApiPromise = null;
function loadYouTubeIframeApi() {
  if (window.YT && window.YT.Player) {
    return Promise.resolve(window.YT);
  }
  if (!ytApiPromise) {
    ytApiPromise = new Promise((resolve) => {
      const prev = window.onYouTubeIframeAPIReady;
      window.onYouTubeIframeAPIReady = () => {
        if (typeof prev === 'function') prev();
        resolve(window.YT);
      };
      if (!document.querySelector('script[src*="youtube.com/iframe_api"]')) {
        const tag = document.createElement('script');
        tag.src = 'https://www.youtube.com/iframe_api';
        document.head.appendChild(tag);
      }
    });
  }
  return ytApiPromise;
}

export function PlayerProvider({ children }) {
  const ytContainerRef = useRef(null);
  const ytPlayerRef = useRef(null);
  const ytReadyRef = useRef(false);
  const audioRef = useRef(null);
  const usingFallbackRef = useRef(true);
  const pendingVideoIdRef = useRef(null);
  const playNextRef = useRef(null);
  const playPrevRef = useRef(null);
  const togglePlayRef = useRef(null);
  const seekRef = useRef(null);
  const currentTrackRef = useRef(null);
  const activeVideoIdRef = useRef(null);
  const seekOffsetRef = useRef(0);

  const [currentTrack, setCurrentTrack] = useState(null);
  const [queue, setQueue] = useState([]);
  const [queueIndex, setQueueIndex] = useState(-1);
  const [isPlaying, setIsPlaying] = useState(false);
  const [isBuffering, setIsBuffering] = useState(false);
  const [playbackError, setPlaybackError] = useState(null);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [volume, setVolume] = useState(0.85);
  const [isMuted, setIsMuted] = useState(false);
  const [shuffle, setShuffle] = useState(false);
  const [repeat, setRepeat] = useState('off'); // 'off' | 'all' | 'one'

  const [likedTracks, setLikedTracks] = useState(() => loadJson(STORAGE_LIKED, []));
  const [recentTracks, setRecentTracks] = useState(() => loadJson(STORAGE_RECENT, []));

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_LIKED, JSON.stringify(likedTracks));
    } catch {}
  }, [likedTracks]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_RECENT, JSON.stringify(recentTracks));
    } catch {}
  }, [recentTracks]);

  const recordRecent = useCallback((track) => {
    if (!track?.videoId) return;
    setRecentTracks((prev) => {
      const filtered = prev.filter((t) => t.videoId !== track.videoId);
      return [track, ...filtered].slice(0, 30);
    });
  }, []);

  const startIframeFallback = useCallback(
    (videoId) => {
      usingFallbackRef.current = false;
      audioRef.current.pause();
      audioRef.current.removeAttribute('src');

      if (ytReadyRef.current && ytPlayerRef.current) {
        pendingVideoIdRef.current = null;
        ytPlayerRef.current.setVolume(isMuted ? 0 : Math.round(volume * 100));
        ytPlayerRef.current.loadVideoById(videoId);
      } else {
        pendingVideoIdRef.current = videoId;
      }
    },
    [isMuted, volume]
  );

  const startPlayback = useCallback(
    (videoId, trackObj = null) => {
      activeVideoIdRef.current = videoId;
      seekOffsetRef.current = 0;
      setIsBuffering(true);
      setPlaybackError(null);
      setCurrentTime(0);
      setDuration(trackObj?.durationSeconds || 0);

      // Stop any active IFrame playback
      try {
        ytPlayerRef.current?.stopVideo?.();
      } catch {}

      // Primary: native <audio> stream (supports mobile background play & lock screen)
      usingFallbackRef.current = true;
      const audio = audioRef.current;
      audio.src = api.getStreamUrl(videoId);
      audio.volume = isMuted ? 0 : volume;
      audio.load();
      audio
        .play()
        .then(() => {
          setIsPlaying(true);
          setIsBuffering(false);
        })
        .catch((err) => {
          if (err.name === 'AbortError') return;
          // Autoplay or stream error -> fall back to YouTube IFrame Player
          if (activeVideoIdRef.current === videoId) {
            startIframeFallback(videoId);
          }
        });
    },
    [isMuted, volume, startIframeFallback]
  );

  // Initialize YouTube IFrame Player once
  useEffect(() => {
    let mounted = true;
    loadYouTubeIframeApi().then((YT) => {
      if (!mounted || !ytContainerRef.current) return;
      ytPlayerRef.current = new YT.Player(ytContainerRef.current, {
        height: '1',
        width: '1',
        playerVars: {
          autoplay: 1,
          controls: 0,
          disablekb: 1,
          fs: 0,
          rel: 0,
          playsinline: 1,
          origin: window.location.origin,
        },
        events: {
          onReady: (event) => {
            ytReadyRef.current = true;
            event.target.setVolume(isMuted ? 0 : Math.round(volume * 100));
            event.target.setPlaybackQuality?.('hd1080');
            if (pendingVideoIdRef.current) {
              const vid = pendingVideoIdRef.current;
              pendingVideoIdRef.current = null;
              event.target.loadVideoById(vid);
            }
          },
          onStateChange: (event) => {
            if (usingFallbackRef.current) return;
            const state = event.data;
            if (state === YT.PlayerState.PLAYING) {
              event.target.setPlaybackQuality?.('hd1080');
              setIsPlaying(true);
              setIsBuffering(false);
              setPlaybackError(null);
              const d = event.target.getDuration();
              if (Number.isFinite(d) && d > 0) setDuration(d);
            } else if (state === YT.PlayerState.PAUSED) {
              setIsPlaying(false);
              setIsBuffering(false);
            } else if (state === YT.PlayerState.BUFFERING) {
              setIsBuffering(true);
            } else if (state === YT.PlayerState.ENDED) {
              setIsPlaying(false);
              playNextRef.current?.();
            }
          },
          onError: () => {
            setIsBuffering(false);
            setIsPlaying(false);
            setPlaybackError('Could not play this track');
          },
        },
      });
    });

    return () => {
      mounted = false;
    };
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  // Poll YouTube IFrame Player currentTime & duration while active
  useEffect(() => {
    const timer = setInterval(() => {
      if (usingFallbackRef.current || !ytReadyRef.current || !ytPlayerRef.current) return;
      try {
        const t = ytPlayerRef.current.getCurrentTime?.();
        const d = ytPlayerRef.current.getDuration?.();
        if (Number.isFinite(t) && t >= 0) setCurrentTime(t);
        if (Number.isFinite(d) && d > 0) setDuration(d);
      } catch {}
    }, 250);
    return () => clearInterval(timer);
  }, []);

  const playTrack = useCallback(
    async (track, customQueue = null) => {
      const videoId = track?.videoId || track?.id;
      if (!videoId) return;

      const normalized = { ...track, videoId };
      setCurrentTrack(normalized);
      recordRecent(normalized);
      startPlayback(videoId, normalized);

      if (Array.isArray(customQueue) && customQueue.length > 0) {
        const playable = customQueue.filter((t) => t.videoId || t.type === 'song' || t.type === 'video');
        setQueue(playable);
        const idx = playable.findIndex((t) => (t.videoId || t.id) === videoId);
        setQueueIndex(idx >= 0 ? idx : 0);
      } else {
        setQueue([normalized]);
        setQueueIndex(0);
        api
          .getUpNext(videoId)
          .then((res) => {
            if (res.tracks?.length > 0) {
              const rest = res.tracks.filter((t) => (t.videoId || t.id) !== videoId);
              setQueue([normalized, ...rest]);
              setQueueIndex(0);
            }
          })
          .catch(() => {});
      }
    },
    [recordRecent, startPlayback]
  );

  const togglePlay = useCallback(() => {
    if (!currentTrack) return;
    if (usingFallbackRef.current) {
      const audio = audioRef.current;
      if (audio.paused) audio.play().catch(() => {});
      else audio.pause();
      return;
    }
    if (ytReadyRef.current && ytPlayerRef.current) {
      if (isPlaying) ytPlayerRef.current.pauseVideo();
      else ytPlayerRef.current.playVideo();
    }
  }, [currentTrack, isPlaying]);

  const playNext = useCallback(() => {
    if (queue.length === 0) return;
    if (repeat === 'one' && currentTrack) {
      if (usingFallbackRef.current) {
        audioRef.current.currentTime = 0;
        audioRef.current.play().catch(() => {});
      } else if (ytReadyRef.current && ytPlayerRef.current) {
        ytPlayerRef.current.seekTo(0, true);
        ytPlayerRef.current.playVideo();
      }
      return;
    }

    let nextIdx;
    if (shuffle && queue.length > 1) {
      do {
        nextIdx = Math.floor(Math.random() * queue.length);
      } while (nextIdx === queueIndex);
    } else {
      nextIdx = queueIndex + 1;
    }

    if (nextIdx >= queue.length) {
      if (repeat === 'all') {
        nextIdx = 0;
      } else if (currentTrack?.videoId) {
        // Auto-extend queue with similar-taste radio tracks when reaching the end
        api
          .getUpNext(currentTrack.videoId)
          .then((res) => {
            const existingIds = new Set(queue.map((t) => t.videoId || t.id));
            const fresh = (res.tracks || []).filter((t) => !existingIds.has(t.videoId || t.id));
            if (fresh.length > 0) {
              const nextTrack = fresh[0];
              const videoId = nextTrack.videoId || nextTrack.id;
              const normalized = { ...nextTrack, videoId };
              setQueue((prev) => [...prev, ...fresh]);
              setQueueIndex(queue.length);
              setCurrentTrack(normalized);
              recordRecent(normalized);
              startPlayback(videoId, normalized);
            } else {
              setIsPlaying(false);
            }
          })
          .catch(() => setIsPlaying(false));
        return;
      } else {
        setIsPlaying(false);
        return;
      }
    }

    const nextTrack = queue[nextIdx];
    if (nextTrack) {
      setQueueIndex(nextIdx);
      const videoId = nextTrack.videoId || nextTrack.id;
      const normalized = { ...nextTrack, videoId };
      setCurrentTrack(normalized);
      recordRecent(normalized);
      startPlayback(videoId, normalized);
    }
  }, [queue, queueIndex, repeat, shuffle, currentTrack, recordRecent, startPlayback]);

  useEffect(() => {
    playNextRef.current = playNext;
  }, [playNext]);

  const playPrev = useCallback(() => {
    if (!currentTrack) return;
    if (currentTime > 3) {
      if (usingFallbackRef.current) {
        audioRef.current.currentTime = 0;
      } else if (ytReadyRef.current && ytPlayerRef.current) {
        ytPlayerRef.current.seekTo(0, true);
      }
      setCurrentTime(0);
      return;
    }
    if (queue.length === 0) return;
    const prevIdx = queueIndex - 1 < 0 ? queue.length - 1 : queueIndex - 1;
    const prevTrack = queue[prevIdx];
    if (prevTrack) {
      setQueueIndex(prevIdx);
      const videoId = prevTrack.videoId || prevTrack.id;
      const normalized = { ...prevTrack, videoId };
      setCurrentTrack(normalized);
      recordRecent(normalized);
      startPlayback(videoId, normalized);
    }
  }, [currentTrack, currentTime, queue, queueIndex, recordRecent, startPlayback]);

  const seek = useCallback((seconds) => {
    const target = Math.max(0, Number(seconds) || 0);
    setCurrentTime(target);
    if (usingFallbackRef.current) {
      const vid = activeVideoIdRef.current;
      if (!vid || !audioRef.current) return;
      seekOffsetRef.current = target;
      setIsBuffering(true);
      audioRef.current.src = api.getStreamUrl(vid, target);
      audioRef.current.load();
      audioRef.current
        .play()
        .then(() => {
          setIsPlaying(true);
          setIsBuffering(false);
        })
        .catch(() => setIsBuffering(false));
    } else if (ytReadyRef.current && ytPlayerRef.current) {
      ytPlayerRef.current.seekTo(target, true);
    }
  }, []);

  const syncMediaMetadata = useCallback((track) => {
    if (!('mediaSession' in navigator) || !track) return;
    try {
      navigator.mediaSession.metadata = new MediaMetadata({
        title: track.title || 'JoMusic',
        artist: track.subtitle || 'YouTube Music',
        album: track.album?.name || 'JoMusic',
        artwork: track.thumbnail
          ? [
              { src: track.thumbnail, sizes: '256x256', type: 'image/jpeg' },
              { src: track.thumbnail, sizes: '512x512', type: 'image/jpeg' },
            ]
          : [],
      });
    } catch {}
  }, []);

  // Media Session API for mobile background playback & lock-screen controls
  useEffect(() => {
    currentTrackRef.current = currentTrack;
    syncMediaMetadata(currentTrack);
  }, [currentTrack, syncMediaMetadata]);

  useEffect(() => {
    if (!('mediaSession' in navigator)) return;
    navigator.mediaSession.playbackState = isPlaying ? 'playing' : 'paused';
  }, [isPlaying]);

  useEffect(() => {
    if (!('mediaSession' in navigator) || !duration || !Number.isFinite(duration)) return;
    try {
      navigator.mediaSession.setPositionState({
        duration,
        playbackRate: 1,
        position: Math.min(Math.max(0, currentTime), duration),
      });
    } catch {}
  }, [currentTime, duration]);

  useEffect(() => {
    if (!('mediaSession' in navigator)) return;
    const setHandler = (action, fn) => {
      try {
        navigator.mediaSession.setActionHandler(action, fn);
      } catch {}
    };
    setHandler('play', () => togglePlayRef.current?.());
    setHandler('pause', () => togglePlayRef.current?.());
    setHandler('previoustrack', () => playPrevRef.current?.());
    setHandler('nexttrack', () => playNextRef.current?.());
    setHandler('seekto', (details) => {
      if (typeof details.seekTime === 'number') seekRef.current?.(details.seekTime);
    });
    return () => {
      for (const a of ['play', 'pause', 'previoustrack', 'nexttrack', 'seekto']) {
        setHandler(a, null);
      }
    };
  }, []);

  useEffect(() => {
    playPrevRef.current = playPrev;
    togglePlayRef.current = togglePlay;
    seekRef.current = seek;
  }, [playPrev, togglePlay, seek]);

  const changeVolume = useCallback((val) => {
    const clamped = Math.max(0, Math.min(1, val));
    setVolume(clamped);
    setIsMuted(clamped === 0);
    audioRef.current.volume = clamped;
    if (ytReadyRef.current && ytPlayerRef.current) {
      ytPlayerRef.current.setVolume(Math.round(clamped * 100));
    }
  }, []);

  const toggleMute = useCallback(() => {
    setIsMuted((prev) => {
      const next = !prev;
      const vol = next ? 0 : volume;
      audioRef.current.volume = vol;
      if (ytReadyRef.current && ytPlayerRef.current) {
        ytPlayerRef.current.setVolume(Math.round(vol * 100));
      }
      return next;
    });
  }, [volume]);

  const cycleRepeat = useCallback(() => {
    setRepeat((prev) => (prev === 'off' ? 'all' : prev === 'all' ? 'one' : 'off'));
  }, []);

  const isLiked = useCallback(
    (track) => {
      const id = track?.videoId || track?.id;
      return Boolean(id && likedTracks.some((t) => (t.videoId || t.id) === id));
    },
    [likedTracks]
  );

  const toggleLike = useCallback((track) => {
    const id = track?.videoId || track?.id;
    if (!id) return;
    setLikedTracks((prev) => {
      const exists = prev.some((t) => (t.videoId || t.id) === id);
      if (exists) return prev.filter((t) => (t.videoId || t.id) !== id);
      return [{ ...track, videoId: id }, ...prev];
    });
  }, []);

  // Fallback <audio> listeners
  useEffect(() => {
    const audio = audioRef.current;
    const onTimeUpdate = () => {
      if (usingFallbackRef.current) {
        setCurrentTime(seekOffsetRef.current + (audio.currentTime || 0));
      }
    };
    const onDurationChange = () => {
      if (usingFallbackRef.current && Number.isFinite(audio.duration) && audio.duration > 0) {
        setDuration(seekOffsetRef.current + audio.duration);
      }
    };
    const onPlay = () => {
      if (usingFallbackRef.current) {
        setIsPlaying(true);
        syncMediaMetadata(currentTrackRef.current);
      }
    };
    const onPause = () => {
      if (usingFallbackRef.current) setIsPlaying(false);
    };
    const onWaiting = () => {
      if (usingFallbackRef.current) setIsBuffering(true);
    };
    const onCanPlay = () => {
      if (usingFallbackRef.current) setIsBuffering(false);
    };
    const onEnded = () => {
      if (usingFallbackRef.current) playNextRef.current?.();
    };
    const onError = () => {
      if (usingFallbackRef.current && activeVideoIdRef.current) {
        // Native <audio> failed (e.g. server IP blocked without YOUTUBE_COOKIE) -> fall back to IFrame
        startIframeFallback(activeVideoIdRef.current);
      }
    };

    audio.addEventListener('timeupdate', onTimeUpdate);
    audio.addEventListener('durationchange', onDurationChange);
    audio.addEventListener('play', onPlay);
    audio.addEventListener('pause', onPause);
    audio.addEventListener('waiting', onWaiting);
    audio.addEventListener('canplay', onCanPlay);
    audio.addEventListener('ended', onEnded);
    audio.addEventListener('error', onError);

    return () => {
      audio.removeEventListener('timeupdate', onTimeUpdate);
      audio.removeEventListener('durationchange', onDurationChange);
      audio.removeEventListener('play', onPlay);
      audio.removeEventListener('pause', onPause);
      audio.removeEventListener('waiting', onWaiting);
      audio.removeEventListener('canplay', onCanPlay);
      audio.removeEventListener('ended', onEnded);
      audio.removeEventListener('error', onError);
    };
  }, []);

  return (
    <PlayerContext.Provider
      value={{
        currentTrack,
        queue,
        queueIndex,
        isPlaying,
        isBuffering,
        playbackError,
        currentTime,
        duration,
        volume,
        isMuted,
        shuffle,
        repeat,
        likedTracks,
        recentTracks,
        playTrack,
        togglePlay,
        playNext,
        playPrev,
        seek,
        changeVolume,
        toggleMute,
        setShuffle,
        cycleRepeat,
        isLiked,
        toggleLike,
      }}
    >
      {children}
      <audio ref={audioRef} playsInline preload="auto" style={{ display: 'none' }} />
      <div
        aria-hidden="true"
        style={{
          position: 'fixed',
          bottom: 0,
          right: 0,
          width: 1,
          height: 1,
          opacity: 0.001,
          pointerEvents: 'none',
          overflow: 'hidden',
        }}
      >
        <div ref={ytContainerRef} />
      </div>
    </PlayerContext.Provider>
  );
}

export function usePlayer() {
  const ctx = useContext(PlayerContext);
  if (!ctx) throw new Error('usePlayer must be used within PlayerProvider');
  return ctx;
}
