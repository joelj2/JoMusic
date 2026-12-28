import React, { useEffect, useRef, useState } from 'react';
import { Search as SearchIcon, X, ArrowLeft, Play, Pencil } from 'lucide-react';
import { PlayerProvider, usePlayer } from './context/PlayerContext.jsx';
import { Sidebar } from './components/Sidebar.jsx';
import { MusicCard } from './components/MusicCard.jsx';
import { TrackRow } from './components/TrackRow.jsx';
import { PlayerBar } from './components/PlayerBar.jsx';
import { QueueLyricsDrawer } from './components/QueueLyricsDrawer.jsx';
import { NowPlayingModal } from './components/NowPlayingModal.jsx';
import { WelcomeScreen } from './components/WelcomeScreen.jsx';
import { api, getApiBase, setApiBase } from './api/client.js';

const USER_NAME_KEY = 'jomusic_user_name';

function getGreeting() {
  const h = new Date().getHours();
  if (h >= 5 && h < 12) return 'Good morning';
  if (h >= 12 && h < 17) return 'Good afternoon';
  if (h >= 17 && h < 21) return 'Good evening';
  return 'Good night';
}

const SEARCH_FILTERS = [
  { id: 'all', label: 'All' },
  { id: 'song', label: 'Songs' },
  { id: 'video', label: 'Videos' },
  { id: 'album', label: 'Albums' },
  { id: 'artist', label: 'Artists' },
  { id: 'playlist', label: 'Playlists' },
];

const LANGUAGES = [
  { id: 'all', label: 'All Languages' },
  { id: 'english', label: 'English' },
  { id: 'hindi', label: 'Hindi' },
  { id: 'malayalam', label: 'Malayalam' },
  { id: 'tamil', label: 'Tamil' },
  { id: 'telugu', label: 'Telugu' },
  { id: 'punjabi', label: 'Punjabi' },
  { id: 'kannada', label: 'Kannada' },
  { id: 'korean', label: 'Korean' },
  { id: 'spanish', label: 'Spanish' },
];

function JoMusicShell() {
  const { currentTrack, likedTracks, recentTracks, playTrack } = usePlayer();

  const [userName, setUserName] = useState(() => {
    try {
      return localStorage.getItem(USER_NAME_KEY) || '';
    } catch {
      return '';
    }
  });
  const [editingName, setEditingName] = useState(false);

  const [activeView, setActiveView] = useState('home'); // home | explore | search | liked | recent | collection
  const [drawerTab, setDrawerTab] = useState(null); // null | 'queue' | 'lyrics'
  const [fullPlayerOpen, setFullPlayerOpen] = useState(false);

  const [homeSections, setHomeSections] = useState([]);
  const [selectedLang, setSelectedLang] = useState('all');
  const [exploreSections, setExploreSections] = useState([]);
  const [loadingFeed, setLoadingFeed] = useState(false);
  const [feedError, setFeedError] = useState(null);

  const [searchQuery, setSearchQuery] = useState('');
  const [submittedQuery, setSubmittedQuery] = useState('');
  const [searchFilter, setSearchFilter] = useState('all');
  const [searchGroups, setSearchGroups] = useState([]);
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState(null);
  const [suggestions, setSuggestions] = useState({ queries: [], items: [] });
  const [showSuggestions, setShowSuggestions] = useState(false);
  const searchFormRef = useRef(null);

  const [collectionStack, setCollectionStack] = useState([]);
  const [collectionData, setCollectionData] = useState(null);
  const [loadingCollection, setLoadingCollection] = useState(false);

  // Load Home feed on mount or when language changes
  useEffect(() => {
    if (activeView === 'home') {
      setLoadingFeed(true);
      setFeedError(null);
      api
        .getHome(selectedLang)
        .then((res) => setHomeSections(res.sections || []))
        .catch((err) => setFeedError(err.message))
        .finally(() => setLoadingFeed(false));
    } else if (activeView === 'explore' && exploreSections.length === 0) {
      setLoadingFeed(true);
      setFeedError(null);
      api
        .getExplore()
        .then((res) => setExploreSections(res.sections || []))
        .catch((err) => setFeedError(err.message))
        .finally(() => setLoadingFeed(false));
    }
  }, [activeView, selectedLang, exploreSections.length]);

  // Debounced autosuggestions as the user types
  useEffect(() => {
    const q = searchQuery.trim();
    if (q.length < 2) {
      setSuggestions({ queries: [], items: [] });
      return;
    }
    let cancelled = false;
    const timer = setTimeout(() => {
      api
        .getSuggestions(q)
        .then((res) => {
          if (!cancelled) setSuggestions(res);
        })
        .catch(() => {});
    }, 200);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [searchQuery]);

  // Close suggestions dropdown on outside click
  useEffect(() => {
    const onDocClick = (e) => {
      if (searchFormRef.current && !searchFormRef.current.contains(e.target)) {
        setShowSuggestions(false);
      }
    };
    document.addEventListener('mousedown', onDocClick);
    return () => document.removeEventListener('mousedown', onDocClick);
  }, []);

  const runSearch = async (query, type = searchFilter) => {
    const q = query.trim();
    if (!q) return;
    setShowSuggestions(false);
    setActiveView('search');
    setSubmittedQuery(q);
    setSearching(true);
    setSearchError(null);
    try {
      const res = await api.search(q, type);
      setSearchGroups(res.groups || []);
    } catch (err) {
      setSearchError(err.message);
    } finally {
      setSearching(false);
    }
  };

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    runSearch(searchQuery, searchFilter);
  };

  const handleFilterChange = (filterId) => {
    setSearchFilter(filterId);
    if (submittedQuery) {
      runSearch(submittedQuery, filterId);
    }
  };

  const openCollection = async (item) => {
    const browseId = item.browseId || item.id;
    if (!browseId) return;

    setCollectionStack((prev) => [...prev, activeView]);
    setActiveView('collection');
    setLoadingCollection(true);
    setCollectionData(null);

    try {
      let data;
      if (item.type === 'mood') {
        data = { kind: 'Mood & Genre', ...(await api.getMood(item.title)) };
      } else if (item.type === 'album') {
        data = { kind: 'Album', ...(await api.getAlbum(browseId)) };
      } else if (item.type === 'artist') {
        data = { kind: 'Artist', ...(await api.getArtist(browseId)) };
      } else {
        data = { kind: 'Playlist', ...(await api.getPlaylist(browseId)) };
      }
      setCollectionData(data);
    } catch (err) {
      setCollectionData({ error: err.message });
    } finally {
      setLoadingCollection(false);
    }
  };

  const handleBack = () => {
    const prev = collectionStack[collectionStack.length - 1] || 'home';
    setCollectionStack((s) => s.slice(0, -1));
    setActiveView(prev);
  };

  const toggleDrawer = (tab) => {
    setDrawerTab((curr) => (curr === tab ? null : tab));
  };

  const handleSaveName = (name) => {
    setUserName(name);
    setEditingName(false);
    try {
      localStorage.setItem(USER_NAME_KEY, name);
    } catch {}
  };

  if (!userName || editingName) {
    return <WelcomeScreen initialName={userName} onSubmit={handleSaveName} />;
  }

  return (
    <div className="app-shell">
      {/* Minimal High-Graphic Ambient Backdrop */}
      <div className="ambient-backdrop" aria-hidden="true">
        {currentTrack?.thumbnail ? (
          <div
            className="ambient-art-bg"
            style={{ backgroundImage: `url(${currentTrack.thumbnail})` }}
          />
        ) : (
          <>
            <div className="ambient-blob ambient-blob-1" />
            <div className="ambient-blob ambient-blob-2" />
          </>
        )}
        <div className="ambient-grid" />
      </div>

      <Sidebar
        activeView={activeView}
        onNavigate={(view) => {
          setCollectionStack([]);
          setActiveView(view);
        }}
      />

      <main className="main-area">
        {/* Top Search Bar */}
        <header className="topbar">
          <div className="mobile-brand" onClick={() => setActiveView('home')}>
            <img className="brand-logo" src="/logo.jpg" alt="JoMusic" />
          </div>
          <form className="search-form" ref={searchFormRef} onSubmit={handleSearchSubmit}>
            <SearchIcon size={17} className="search-icon" />
            <input
              type="text"
              className="search-input"
              placeholder="Search songs, artists, albums, playlists..."
              value={searchQuery}
              onFocus={() => setShowSuggestions(true)}
              onChange={(e) => {
                setSearchQuery(e.target.value);
                setShowSuggestions(true);
              }}
              onKeyDown={(e) => {
                if (e.key === 'Escape') setShowSuggestions(false);
              }}
            />
            {searchQuery && (
              <button
                type="button"
                className="search-clear"
                onClick={() => {
                  setSearchQuery('');
                  setSuggestions({ queries: [], items: [] });
                }}
                aria-label="Clear search"
              >
                <X size={15} />
              </button>
            )}

            {showSuggestions &&
              searchQuery.trim().length >= 2 &&
              (suggestions.queries.length > 0 || suggestions.items.length > 0) && (
                <div className="suggestions-dropdown">
                  {suggestions.queries.map((qText) => (
                    <button
                      type="button"
                      key={qText}
                      className="suggestion-query-row"
                      onClick={() => {
                        setSearchQuery(qText);
                        runSearch(qText, searchFilter);
                      }}
                    >
                      <SearchIcon size={14} className="suggestion-icon" />
                      <span>{qText}</span>
                    </button>
                  ))}

                  {suggestions.items.length > 0 && (
                    <div className="suggestion-divider" />
                  )}

                  {suggestions.items.map((item, idx) => (
                    <button
                      type="button"
                      key={`${item.id}-${idx}`}
                      className="suggestion-item-row"
                      onClick={() => {
                        setShowSuggestions(false);
                        if (item.type === 'song' || item.type === 'video') {
                          playTrack(item);
                        } else {
                          openCollection(item);
                        }
                      }}
                    >
                      {item.thumbnail && (
                        <img
                          className={`suggestion-thumb ${item.type === 'artist' ? 'round' : ''}`}
                          src={item.thumbnail}
                          alt={item.title}
                        />
                      )}
                      <div className="suggestion-meta">
                        <div className="suggestion-title">{item.title}</div>
                        <div className="suggestion-sub">
                          {item.subtitle || item.type}
                        </div>
                      </div>
                      <span className="suggestion-kind">{item.type}</span>
                    </button>
                  ))}
                </div>
              )}
          </form>

          {/* <div className="topbar-actions">
            <div className="status-pill">
              <span className="status-dot" />
              <span>YouTube Music Connected</span>
            </div>
          </div> */}
        </header>

        {/* Language Selector Strip */}
        <div className="language-bar">
          {LANGUAGES.map((lang) => (
            <button
              key={lang.id}
              className={`lang-pill ${selectedLang === lang.id && activeView === 'home' ? 'active' : ''}`}
              onClick={() => {
                setSelectedLang(lang.id);
                setCollectionStack([]);
                setActiveView('home');
              }}
            >
              {lang.label}
            </button>
          ))}
        </div>

        {/* Scrollable Content */}
        <div className="content-scroll">
          {activeView === 'home' && (
            <div className="view-enter">
              <div className="page-header greeting-header">
                <div>
                  <div className="greeting-kicker">
                    <span className="greeting-dot" />
                    <span>{selectedLang === 'all' ? 'For You' : `${LANGUAGES.find((l) => l.id === selectedLang)?.label || ''} Mix`}</span>
                  </div>
                  <h1 className="page-title greeting-title">
                    {getGreeting()}, <span className="greeting-name">{userName}</span>
                    <button
                      type="button"
                      className="edit-name-btn"
                      onClick={() => setEditingName(true)}
                      title="Change your name"
                      aria-label="Change your name"
                    >
                      <Pencil size={14} />
                    </button>
                  </h1>
                  <p className="page-subtitle">
                    {selectedLang === 'all'
                      ? 'Curated picks, trending tracks, and mixes from YouTube Music'
                      : 'Playlists, top songs, and albums in your selected language'}
                  </p>
                </div>
              </div>
              {loadingFeed ? (
                <div className="loading-box">
                  <div className="spinner" />
                  <span>Loading your YouTube Music feed...</span>
                </div>
              ) : feedError ? (
                <div className="error-box">
                  <p>Could not load Home feed: {feedError}</p>
                  <p style={{ fontSize: '0.8rem', opacity: 0.75 }}>
                    API: {getApiBase()}
                  </p>
                  <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', justifyContent: 'center' }}>
                    <button
                      className="pill-btn active"
                      onClick={() => {
                        setFeedError(null);
                        setHomeSections([]);
                        setSelectedLang((l) => l);
                        api
                          .getHome(selectedLang)
                          .then((res) => setHomeSections(res.sections || []))
                          .catch((err) => setFeedError(err.message));
                      }}
                    >
                      Retry
                    </button>
                    <button
                      className="pill-btn"
                      onClick={() => {
                        const next = window.prompt('Enter API URL (e.g. https://jomusic.onrender.com/api or http://192.168.1.9:3001/api)', getApiBase());
                        if (next !== null) {
                          setApiBase(next);
                          window.location.reload();
                        }
                      }}
                    >
                      Change Server URL
                    </button>
                  </div>
                </div>
              ) : (
                homeSections.map((section, idx) => (
                  <section className="shelf" key={`${section.title}-${idx}`}>
                    <div className="shelf-header">
                      <h2 className="shelf-title">{section.title}</h2>
                    </div>
                    {section.layout === 'tracks' ? (
                      <div className="track-list">
                        {section.items.map((track, i) => (
                          <TrackRow
                            key={`${track.id}-${i}`}
                            track={track}
                            index={i}
                            queueContext={section.items}
                          />
                        ))}
                      </div>
                    ) : (
                      <div className="card-grid">
                        {section.items.map((item, i) => (
                          <MusicCard
                            key={`${item.id}-${i}`}
                            item={item}
                            queueContext={section.items}
                            onOpenCollection={openCollection}
                          />
                        ))}
                      </div>
                    )}
                  </section>
                ))
              )}
            </div>
          )}

          {activeView === 'explore' && (
            <div className="view-enter">
              <div className="page-header">
                <div>
                  <h1 className="page-title">Explore</h1>
                  <p className="page-subtitle">New releases, top charts, and moods</p>
                </div>
              </div>
              {loadingFeed ? (
                <div className="loading-box">
                  <div className="spinner" />
                  <span>Loading Explore...</span>
                </div>
              ) : feedError ? (
                <div className="error-box">
                  <p>Could not load Explore: {feedError}</p>
                </div>
              ) : (
                exploreSections.map((section, idx) => (
                  <section className="shelf" key={`${section.title}-${idx}`}>
                    <div className="shelf-header">
                      <h2 className="shelf-title">{section.title}</h2>
                    </div>
                    {section.layout === 'moods' ? (
                      <div className="moods-grid">
                        {section.items.map((item, i) => (
                          <button
                            key={`${item.id}-${i}`}
                            className="mood-pill"
                            onClick={() => openCollection(item)}
                          >
                            {item.title}
                          </button>
                        ))}
                      </div>
                    ) : (
                      <div className="card-grid">
                        {section.items.map((item, i) => (
                          <MusicCard
                            key={`${item.id}-${i}`}
                            item={item}
                            queueContext={section.items}
                            onOpenCollection={openCollection}
                          />
                        ))}
                      </div>
                    )}
                  </section>
                ))
              )}
            </div>
          )}

          {activeView === 'search' && (
            <>
              <div className="page-header">
                <div>
                  <h1 className="page-title">
                    {submittedQuery ? `Results for "${submittedQuery}"` : 'Search YouTube Music'}
                  </h1>
                </div>
              </div>

              <div className="filter-pills">
                {SEARCH_FILTERS.map((f) => (
                  <button
                    key={f.id}
                    className={`pill-btn ${searchFilter === f.id ? 'active' : ''}`}
                    onClick={() => handleFilterChange(f.id)}
                  >
                    {f.label}
                  </button>
                ))}
              </div>

              {searching ? (
                <div className="loading-box">
                  <div className="spinner" />
                  <span>Searching YouTube Music...</span>
                </div>
              ) : searchError ? (
                <div className="error-box">
                  <p>Search error: {searchError}</p>
                </div>
              ) : !submittedQuery ? (
                <div className="empty-box">
                  <p>Type a song, artist, album, or playlist in the search bar above.</p>
                </div>
              ) : searchGroups.length === 0 ? (
                <div className="empty-box">
                  <p>No results found for "{submittedQuery}".</p>
                </div>
              ) : (
                searchGroups.map((group, idx) => {
                  const isTrackOnly = group.items.every((it) => it.type === 'song' || it.type === 'video');
                  return (
                    <section className="shelf" key={`${group.title}-${idx}`}>
                      <div className="shelf-header">
                        <h2 className="shelf-title">{group.title}</h2>
                      </div>
                      {isTrackOnly ? (
                        <div className="track-list">
                          {group.items.map((track, i) => (
                            <TrackRow
                              key={`${track.id}-${i}`}
                              track={track}
                              index={i}
                            />
                          ))}
                        </div>
                      ) : (
                        <div className="card-grid">
                          {group.items.map((item, i) => (
                            <MusicCard
                              key={`${item.id}-${i}`}
                              item={item}
                              onOpenCollection={openCollection}
                            />
                          ))}
                        </div>
                      )}
                    </section>
                  );
                })
              )}
            </>
          )}

          {activeView === 'liked' && (
            <>
              <div className="page-header">
                <div>
                  <h1 className="page-title">Liked Songs</h1>
                  <p className="page-subtitle">{likedTracks.length} saved tracks</p>
                </div>
                {likedTracks.length > 0 && (
                  <button className="primary-btn" onClick={() => playTrack(likedTracks[0], likedTracks)}>
                    <Play size={16} fill="currentColor" /> Play All
                  </button>
                )}
              </div>
              {likedTracks.length === 0 ? (
                <div className="empty-box">
                  <p>You haven&apos;t liked any songs yet. Tap the heart icon on any track to save it here.</p>
                </div>
              ) : (
                <div className="track-list">
                  {likedTracks.map((track, i) => (
                    <TrackRow key={`${track.videoId}-${i}`} track={track} index={i} queueContext={likedTracks} />
                  ))}
                </div>
              )}
            </>
          )}

          {activeView === 'recent' && (
            <>
              <div className="page-header">
                <div>
                  <h1 className="page-title">Recently Played</h1>
                  <p className="page-subtitle">Your listening history in this browser</p>
                </div>
              </div>
              {recentTracks.length === 0 ? (
                <div className="empty-box">
                  <p>No listening history yet.</p>
                </div>
              ) : (
                <div className="track-list">
                  {recentTracks.map((track, i) => (
                    <TrackRow key={`${track.videoId}-${i}`} track={track} index={i} queueContext={recentTracks} />
                  ))}
                </div>
              )}
            </>
          )}

          {activeView === 'collection' && (
            <>
              <button className="back-btn" onClick={handleBack}>
                <ArrowLeft size={15} /> Back
              </button>

              {loadingCollection ? (
                <div className="loading-box">
                  <div className="spinner" />
                  <span>Loading...</span>
                </div>
              ) : collectionData?.error ? (
                <div className="error-box">
                  <p>Failed to load: {collectionData.error}</p>
                </div>
              ) : collectionData ? (
                <>
                  <div className="collection-hero">
                    {collectionData.thumbnail && (
                      <img
                        className="collection-cover"
                        src={collectionData.thumbnail}
                        alt={collectionData.title || collectionData.name}
                      />
                    )}
                    <div className="collection-info">
                      <div className="collection-kind">{collectionData.kind}</div>
                      <h1 className="collection-title">{collectionData.title || collectionData.name}</h1>
                      {collectionData.subtitle && <p className="collection-sub">{collectionData.subtitle}</p>}
                      {collectionData.tracks?.length > 0 && (
                        <button
                          className="primary-btn"
                          onClick={() => playTrack(collectionData.tracks[0], collectionData.tracks)}
                        >
                          <Play size={16} fill="currentColor" /> Play All
                        </button>
                      )}
                    </div>
                  </div>

                  {collectionData.tracks && (
                    <div className="track-list">
                      {collectionData.tracks.map((track, i) => (
                        <TrackRow
                          key={`${track.id}-${i}`}
                          track={track}
                          index={i}
                          queueContext={collectionData.tracks}
                        />
                      ))}
                    </div>
                  )}

                  {collectionData.sections &&
                    collectionData.sections.map((section, idx) => (
                      <section className="shelf" key={`${section.title}-${idx}`}>
                        <div className="shelf-header">
                          <h2 className="shelf-title">{section.title}</h2>
                        </div>
                        <div className="card-grid">
                          {section.items.map((item, i) => (
                            <MusicCard
                              key={`${item.id}-${i}`}
                              item={item}
                              queueContext={section.items}
                              onOpenCollection={openCollection}
                            />
                          ))}
                        </div>
                      </section>
                    ))}
                </>
              ) : null}
            </>
          )}
        </div>
      </main>

      <QueueLyricsDrawer
        activeTab={drawerTab}
        onChangeTab={setDrawerTab}
        onClose={() => setDrawerTab(null)}
      />

      <PlayerBar
        drawerTab={drawerTab}
        onToggleDrawer={toggleDrawer}
        onOpenFullPlayer={() => setFullPlayerOpen(true)}
      />

      <NowPlayingModal open={fullPlayerOpen} onClose={() => setFullPlayerOpen(false)} />
    </div>
  );
}

export default function App() {
  return (
    <PlayerProvider>
      <JoMusicShell />
    </PlayerProvider>
  );
}
