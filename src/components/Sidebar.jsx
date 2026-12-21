import React from 'react';
import { Home, Compass, Search, Heart, Clock } from 'lucide-react';

export function Sidebar({ activeView, onNavigate }) {
  const mainNav = [
    { id: 'home', label: 'Home', icon: Home },
    { id: 'explore', label: 'Explore', icon: Compass },
    { id: 'search', label: 'Search', icon: Search },
  ];

  const libraryNav = [
    { id: 'liked', label: 'Liked Songs', icon: Heart },
    { id: 'recent', label: 'Recently Played', icon: Clock },
  ];

  return (
    <aside className="sidebar">
      <div className="brand">
        <img className="brand-logo" src="/logo.jpg" alt="JoMusic logo" />
        <div className="brand-text">
          <div className="brand-name">JoMusic</div>
          {/* <div className="brandbadge">YT Music Client</div> */}
        </div>
      </div>

      <div className="nav-section-label">Discover</div>
      <nav className="nav-list">
        {mainNav.map((item) => {
          const Icon = item.icon;
          return (
            <button
              key={item.id}
              className={`nav-item ${activeView === item.id ? 'active' : ''}`}
              onClick={() => onNavigate(item.id)}
            >
              <Icon size={18} />
              <span>{item.label}</span>
            </button>
          );
        })}
      </nav>

      <div className="nav-section-label">Your Library</div>
      <nav className="nav-list">
        {libraryNav.map((item) => {
          const Icon = item.icon;
          return (
            <button
              key={item.id}
              className={`nav-item ${activeView === item.id ? 'active' : ''}`}
              onClick={() => onNavigate(item.id)}
            >
              <Icon size={18} />
              <span>{item.label}</span>
            </button>
          );
        })}
      </nav>

      {/* <div className="sidebar-footer">
        <strong>Unofficial YT Music</strong>
        Powered by Innertube streaming with instant radio queue & lyrics.
      </div> */}
    </aside>
  );
}
