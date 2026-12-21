import React, { useEffect, useState } from 'react';
import { X } from 'lucide-react';
import { usePlayer } from '../context/PlayerContext.jsx';
import { api } from '../api/client.js';
import { TrackRow } from './TrackRow.jsx';

export function QueueLyricsDrawer({ activeTab, onChangeTab, onClose }) {
  const { currentTrack, queue } = usePlayer();
  const [lyricsData, setLyricsData] = useState({ lyrics: null, footer: null });
  const [loadingLyrics, setLoadingLyrics] = useState(false);

  useEffect(() => {
    if (activeTab !== 'lyrics' || !currentTrack?.videoId) return;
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
  }, [activeTab, currentTrack?.videoId]);

  if (!activeTab) return null;

  return (
    <aside className="drawer-overlay">
      <div className="drawer-header">
        <div className="drawer-tabs">
          <button
            className={`pill-btn ${activeTab === 'queue' ? 'active' : ''}`}
            onClick={() => onChangeTab('queue')}
          >
            Up Next ({queue.length})
          </button>
          <button
            className={`pill-btn ${activeTab === 'lyrics' ? 'active' : ''}`}
            onClick={() => onChangeTab('lyrics')}
          >
            Lyrics
          </button>
        </div>
        <button className="icon-btn" onClick={onClose} aria-label="Close drawer">
          <X size={18} />
        </button>
      </div>

      <div className="drawer-body">
        {activeTab === 'queue' ? (
          queue.length === 0 ? (
            <div className="empty-box">
              <p>Your queue is empty.</p>
            </div>
          ) : (
            <div className="track-list">
              {queue.map((track, idx) => (
                <TrackRow key={`${track.videoId || track.id}-${idx}`} track={track} index={idx} queueContext={queue} />
              ))}
            </div>
          )
        ) : !currentTrack ? (
          <div className="empty-box">
            <p>Play a track to view lyrics.</p>
          </div>
        ) : loadingLyrics ? (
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
    </aside>
  );
}
