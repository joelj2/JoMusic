import React, { useEffect, useState } from 'react';
import {
  ChevronDown,
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Shuffle,
  Repeat,
  Repeat1,
  Heart,
  Download,
  ListMusic,
  Mic2,
} from 'lucide-react';
import { usePlayer } from '../context/PlayerContext.jsx';
import { api } from '../api/client.js';
import { TrackRow } from './TrackRow.jsx';

function formatTime(secs) {
  if (!Number.isFinite(secs) || secs < 0) return '0:00';
  const m = Math.floor(secs / 60);
  const s = Math.floor(secs % 60);
  return `${m}:${s.toString().padStart(2, '0')}`;
}

export function NowPlayingModal({ open, onClose }) {
  const {
    currentTrack,
    queue,
    isPlaying,
    isBuffering,
    currentTime,
    duration,
    shuffle,
    repeat,
    togglePlay,
    playNext,
    playPrev,
    seek,
    setShuffle,
    cycleRepeat,
    isLiked,
    toggleLike,
  } = usePlayer();

  const [tab, setTab] = useState('player'); // 'player' | 'queue' | 'lyrics'
  const [lyricsData, setLyricsData] = useState({ lyrics: null, footer: null });
  const [loadingLyrics, setLoadingLyrics] = useState(false);
  const [isDragging, setIsDragging] = useState(false);
  const [dragTime, setDragTime] = useState(0);

  useEffect(() => {
    if (!open || tab !== 'lyrics' || !currentTrack?.videoId) return;
    let cancelled = false;
    setLoadingLyrics(true);
    api
      .getLyrics(currentTrack.videoId)
      .then((res) => {
        if (!cancelled) setLyricsData(res);
      })
      .catch(() => {
        if (!cancelled) setLyricsData({ lyrics: null, footer: null });
      })
      .finally(() => {
        if (!cancelled) setLoadingLyrics(false);
      });
    return () => {
      cancelled = true;
    };
  }, [open, tab, currentTrack?.videoId]);

  if (!open || !currentTrack) return null;

  const liked = isLiked(currentTrack);
  const displayedTime = isDragging ? dragTime : currentTime;

  return (
    <div className="now-playing-overlay">
      <div className="now-playing-header">
        <button className="icon-btn" onClick={onClose} aria-label="Minimize player">
          <ChevronDown size={22} />
        </button>

        <div className="now-playing-tabs">
          <button
            className={`pill-btn ${tab === 'player' ? 'active' : ''}`}
            onClick={() => setTab('player')}
          >
            Playing
          </button>
          <button
            className={`pill-btn ${tab === 'queue' ? 'active' : ''}`}
            onClick={() => setTab('queue')}
          >
            <ListMusic size={14} style={{ marginRight: 5, verticalAlign: -2 }} />
            Up Next ({queue.length})
          </button>
          <button
            className={`pill-btn ${tab === 'lyrics' ? 'active' : ''}`}
            onClick={() => setTab('lyrics')}
          >
            <Mic2 size={14} style={{ marginRight: 5, verticalAlign: -2 }} />
            Lyrics
          </button>
        </div>

        <div style={{ width: 34 }} />
      </div>

      {tab === 'player' && (
        <div className="now-playing-body">
          <div className={`now-playing-art-wrap ${isPlaying ? 'is-playing' : ''}`}>
            <div className="now-playing-halo" aria-hidden="true" />
            {currentTrack.thumbnail && (
              <img
                className="now-playing-art"
                src={currentTrack.thumbnail}
                alt={currentTrack.title}
              />
            )}
          </div>

          <div className="now-playing-meta-row">
            <div className="now-playing-text">
              <h2 className="now-playing-title">{currentTrack.title}</h2>
              <p className="now-playing-artist">{currentTrack.subtitle}</p>
            </div>

            <div className="now-playing-actions">
              {currentTrack.videoId && (
                <button
                  className="icon-btn"
                  title="Download 320kbps MP3"
                  aria-label="Download 320kbps MP3"
                  onClick={() => {
                    api.downloadTrack(currentTrack.videoId, currentTrack).catch((err) => {
                      alert(err.message);
                    });
                  }}
                >
                  <Download size={19} />
                </button>
              )}
              <button
                className={`icon-btn ${liked ? 'liked' : ''}`}
                onClick={() => toggleLike(currentTrack)}
                aria-label="Like track"
              >
                <Heart size={20} fill={liked ? 'currentColor' : 'none'} />
              </button>
            </div>
          </div>

          <div className="now-playing-progress">
            <input
              type="range"
              className="range-slider"
              min={0}
              max={duration || 100}
              step={0.5}
              value={Math.min(displayedTime, duration || 100)}
              disabled={!duration}
              onPointerDown={() => {
                setIsDragging(true);
                setDragTime(currentTime);
              }}
              onChange={(e) => {
                const val = Number(e.target.value);
                if (isDragging) setDragTime(val);
                else seek(val);
              }}
              onPointerUp={(e) => {
                setIsDragging(false);
                seek(Number(e.currentTarget.value));
              }}
              onBlur={() => {
                if (isDragging) {
                  setIsDragging(false);
                  seek(dragTime);
                }
              }}
            />
            <div className="now-playing-times">
              <span>{formatTime(displayedTime)}</span>
              <span>{formatTime(duration)}</span>
            </div>
          </div>

          <div className="now-playing-controls">
            <button
              className="icon-btn"
              style={{ color: shuffle ? 'var(--accent)' : undefined }}
              onClick={() => setShuffle((s) => !s)}
              aria-label="Shuffle"
            >
              <Shuffle size={20} />
            </button>

            <button className="icon-btn" onClick={playPrev} aria-label="Previous">
              <SkipBack size={24} fill="currentColor" />
            </button>

            <button className="now-playing-play-btn" onClick={togglePlay} aria-label={isPlaying ? 'Pause' : 'Play'}>
              {isBuffering ? (
                <div className="spinner" style={{ width: 22, height: 22, borderWidth: 2.5, borderTopColor: '#09090d' }} />
              ) : isPlaying ? (
                <Pause size={26} fill="currentColor" />
              ) : (
                <Play size={26} fill="currentColor" style={{ marginLeft: 3 }} />
              )}
            </button>

            <button className="icon-btn" onClick={playNext} aria-label="Next">
              <SkipForward size={24} fill="currentColor" />
            </button>

            <button
              className="icon-btn"
              style={{ color: repeat !== 'off' ? 'var(--accent)' : undefined }}
              onClick={cycleRepeat}
              aria-label="Repeat"
            >
              {repeat === 'one' ? <Repeat1 size={20} /> : <Repeat size={20} />}
            </button>
          </div>
        </div>
      )}

      {tab === 'queue' && (
        <div className="now-playing-list-body">
          {queue.length === 0 ? (
            <div className="empty-box">
              <p>Your queue is empty.</p>
            </div>
          ) : (
            <div className="track-list">
              {queue.map((track, idx) => (
                <TrackRow
                  key={`${track.videoId || track.id}-${idx}`}
                  track={track}
                  index={idx}
                  queueContext={queue}
                />
              ))}
            </div>
          )}
        </div>
      )}

      {tab === 'lyrics' && (
        <div className="now-playing-list-body">
          {loadingLyrics ? (
            <div className="loading-box">
              <div className="spinner" />
              <span>Loading lyrics...</span>
            </div>
          ) : lyricsData.lyrics ? (
            <div>
              <div className="lyrics-text">{lyricsData.lyrics}</div>
              {lyricsData.footer && <div className="lyrics-footer">{lyricsData.footer}</div>}
            </div>
          ) : (
            <div className="empty-box">
              <p>Lyrics are not available for this track.</p>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
