import React from 'react';
import { Heart, Play, Pause, Download } from 'lucide-react';
import { usePlayer } from '../context/PlayerContext.jsx';
import { api } from '../api/client.js';

export function TrackRow({ track, index, queueContext }) {
  const { currentTrack, isPlaying, playTrack, togglePlay, isLiked, toggleLike } = usePlayer();
  const trackId = track.videoId || track.id;
  const isCurrent = currentTrack && (currentTrack.videoId || currentTrack.id) === trackId;
  const liked = isLiked(track);

  const handlePlay = () => {
    if (isCurrent) {
      togglePlay();
    } else {
      playTrack(track, queueContext);
    }
  };

  return (
    <div className={`track-row ${isCurrent ? 'active' : ''}`} onClick={handlePlay}>
      <div className="track-index">
        {isCurrent ? (
          isPlaying ? (
            <div className="mini-eq" aria-label="Playing">
              <span />
              <span />
              <span />
            </div>
          ) : (
            <Play size={14} />
          )
        ) : (
          index + 1
        )}
      </div>
      <img className="track-thumb" src={track.thumbnail} alt={track.title} loading="lazy" />
      <div className="track-meta">
        <div className="track-name">{track.title}</div>
        <div className="track-artist">{track.subtitle}</div>
      </div>
      <div className="track-duration">{track.duration || ''}</div>
      {trackId && (
        <button
          className="icon-btn"
          title="Download 320kbps MP3"
          aria-label="Download 320kbps MP3"
          onClick={(e) => {
            e.stopPropagation();
            api.downloadTrack(trackId, track).catch((err) => {
              alert(err.message);
            });
          }}
        >
          <Download size={15} />
        </button>
      )}
      <button
        className={`icon-btn ${liked ? 'liked' : ''}`}
        aria-label={liked ? 'Remove from Liked Songs' : 'Add to Liked Songs'}
        onClick={(e) => {
          e.stopPropagation();
          toggleLike(track);
        }}
      >
        <Heart size={16} fill={liked ? 'currentColor' : 'none'} />
      </button>
    </div>
  );
}
