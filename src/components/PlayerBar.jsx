import React, { useState } from 'react';
import {
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Shuffle,
  Repeat,
  Repeat1,
  Volume2,
  VolumeX,
  Heart,
  ListMusic,
  Mic2,
  Download,
} from 'lucide-react';
import { usePlayer } from '../context/PlayerContext.jsx';
import { api } from '../api/client.js';

function formatTime(secs) {
  if (!Number.isFinite(secs) || secs < 0) return '0:00';
  const m = Math.floor(secs / 60);
  const s = Math.floor(secs % 60);
  return `${m}:${s.toString().padStart(2, '0')}`;
}

export function PlayerBar({ drawerTab, onToggleDrawer, onOpenFullPlayer }) {
  const {
    currentTrack,
    isPlaying,
    isBuffering,
    playbackError,
    currentTime,
    duration,
    volume,
    isMuted,
    shuffle,
    repeat,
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
  } = usePlayer();

  if (!currentTrack) return null;

  const liked = isLiked(currentTrack);
  const [isDragging, setIsDragging] = useState(false);
  const [dragTime, setDragTime] = useState(0);

  const displayedTime = isDragging ? dragTime : currentTime;

  const commitSeek = (val) => {
    setIsDragging(false);
    seek(val);
  };

  return (
    <footer className="player-bar">
      {/* Left: Now playing info (click to open full-screen player) */}
      <div
        className="player-now"
        onClick={() => {
          if (currentTrack && onOpenFullPlayer) onOpenFullPlayer();
        }}
        style={{ cursor: currentTrack ? 'pointer' : 'default' }}
      >
        {currentTrack ? (
          <>
            <img className="player-thumb" src={currentTrack.thumbnail} alt={currentTrack.title} />
            <div className="player-meta">
              <div className="player-title">{currentTrack.title}</div>
              <div className="player-artist" style={playbackError ? { color: '#ff6b6b' } : undefined}>
                {playbackError || currentTrack.subtitle}
              </div>
            </div>
            <button
              className={`icon-btn ${liked ? 'liked' : ''}`}
              onClick={(e) => {
                e.stopPropagation();
                toggleLike(currentTrack);
              }}
              aria-label="Like track"
            >
              <Heart size={17} fill={liked ? 'currentColor' : 'none'} />
            </button>
          </>
        ) : (
          <div className="player-meta">
            <div className="player-title" style={{ color: 'var(--text-muted)' }}>
              Nothing playing
            </div>
            <div className="player-artist">Pick any song to start listening</div>
          </div>
        )}
      </div>

      {/* Center: Playback controls & seek */}
      <div className="player-center">
        <div className="player-controls">
          <button
            className="icon-btn"
            style={{ color: shuffle ? 'var(--accent)' : undefined }}
            onClick={() => setShuffle((s) => !s)}
            aria-label="Shuffle"
          >
            <Shuffle size={16} />
          </button>

          <button className="icon-btn" onClick={playPrev} aria-label="Previous">
            <SkipBack size={18} fill="currentColor" />
          </button>

          <button className="play-pause-btn" onClick={togglePlay} aria-label={isPlaying ? 'Pause' : 'Play'}>
            {isBuffering ? (
              <div className="spinner" style={{ width: 18, height: 18, borderWidth: 2, borderTopColor: '#09090d' }} />
            ) : isPlaying ? (
              <Pause size={18} fill="currentColor" />
            ) : (
              <Play size={18} fill="currentColor" style={{ marginLeft: 2 }} />
            )}
          </button>

          <button className="icon-btn" onClick={playNext} aria-label="Next">
            <SkipForward size={18} fill="currentColor" />
          </button>

          <button
            className="icon-btn"
            style={{ color: repeat !== 'off' ? 'var(--accent)' : undefined }}
            onClick={cycleRepeat}
            aria-label="Repeat"
          >
            {repeat === 'one' ? <Repeat1 size={16} /> : <Repeat size={16} />}
          </button>
        </div>

        <div className="progress-row">
          <span>{formatTime(displayedTime)}</span>
          <input
            type="range"
            className="range-slider"
            min={0}
            max={duration || 100}
            step={0.5}
            value={Math.min(displayedTime, duration || 100)}
            disabled={!currentTrack || !duration}
            onPointerDown={() => {
              setIsDragging(true);
              setDragTime(currentTime);
            }}
            onChange={(e) => {
              const val = Number(e.target.value);
              if (isDragging) {
                setDragTime(val);
              } else {
                seek(val);
              }
            }}
            onPointerUp={(e) => commitSeek(Number(e.currentTarget.value))}
            onBlur={() => {
              if (isDragging) commitSeek(dragTime);
            }}
          />
          <span>{formatTime(duration)}</span>
        </div>
      </div>

      {/* Right: Quality, Download, Lyrics, Queue & Volume */}
      <div className="player-right">
        {/* <span className="quality-badge" title="Top quality playback & 320kbps MP3 download">
          320k
        </span> */}

        {currentTrack?.videoId && (
          <button
            className="icon-btn"
            onClick={() => {
              api.downloadTrack(currentTrack.videoId, currentTrack).catch((err) => {
                alert(err.message);
              });
            }}
            title="Download 320kbps MP3"
            aria-label="Download 320kbps MP3"
          >
            <Download size={17} />
          </button>
        )}

        <button
          className="icon-btn"
          style={{ color: drawerTab === 'lyrics' ? 'var(--accent)' : undefined }}
          onClick={() => onToggleDrawer('lyrics')}
          title="Lyrics"
          aria-label="Lyrics"
        >
          <Mic2 size={17} />
        </button>

        <button
          className="icon-btn"
          style={{ color: drawerTab === 'queue' ? 'var(--accent)' : undefined }}
          onClick={() => onToggleDrawer('queue')}
          title="Up Next Queue"
          aria-label="Queue"
        >
          <ListMusic size={18} />
        </button>

        <div className="volume-wrap">
          <button className="icon-btn" onClick={toggleMute} aria-label="Mute">
            {isMuted || volume === 0 ? <VolumeX size={17} /> : <Volume2 size={17} />}
          </button>
          <input
            type="range"
            className="range-slider"
            min={0}
            max={1}
            step={0.02}
            value={isMuted ? 0 : volume}
            onChange={(e) => changeVolume(Number(e.target.value))}
          />
        </div>
      </div>
    </footer>
  );
}
