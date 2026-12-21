import React from 'react';
import { Play, Pause } from 'lucide-react';
import { usePlayer } from '../context/PlayerContext.jsx';

export function MusicCard({ item, onOpenCollection, queueContext }) {
  const { currentTrack, isPlaying, playTrack, togglePlay } = usePlayer();
  const isPlayable = item.type === 'song' || item.type === 'video';
  const isCurrent =
    isPlayable && currentTrack && (currentTrack.videoId || currentTrack.id) === (item.videoId || item.id);

  const handleClick = () => {
    if (isPlayable) {
      if (isCurrent) {
        togglePlay();
      } else {
        playTrack(item, queueContext);
      }
    } else if (onOpenCollection) {
      onOpenCollection(item);
    }
  };

  return (
    <div className={`music-card ${isCurrent ? 'playing' : ''}`} onClick={handleClick}>
      <div className={`card-art-wrap ${item.type === 'artist' ? 'round' : ''}`}>
        {item.thumbnail && <img className="card-art" src={item.thumbnail} alt={item.title} loading="lazy" />}
        <button
          className="card-play-fab"
          aria-label={isCurrent && isPlaying ? 'Pause' : 'Play'}
          onClick={(e) => {
            e.stopPropagation();
            handleClick();
          }}
        >
          {isCurrent && isPlaying ? <Pause size={18} fill="currentColor" /> : <Play size={18} fill="currentColor" />}
        </button>
      </div>
      <div className="card-title" title={item.title}>
        {item.title}
      </div>
      <div className="card-subtitle" title={item.subtitle}>
        {item.subtitle || item.type}
      </div>
      {item.type && item.type !== 'song' && <span className="type-badge">{item.type}</span>}
    </div>
  );
}
