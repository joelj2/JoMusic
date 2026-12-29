import React, { useState } from 'react';
import { ArrowRight } from 'lucide-react';

export function WelcomeScreen({ initialName = '', onSubmit }) {
  const [name, setName] = useState(initialName);

  const handleSubmit = (e) => {
    e.preventDefault();
    const cleaned = name.trim();
    if (!cleaned) return;
    onSubmit(cleaned);
  };

  return (
    <div className="welcome-screen">
      {/* Minimal monochrome animated graphics */}
      <div className="welcome-graphics" aria-hidden="true">
        <div className="welcome-orb welcome-orb-1" />
        <div className="welcome-orb welcome-orb-2" />
        <div className="welcome-grid" />
        <div className="welcome-ring welcome-ring-1" />
        <div className="welcome-ring welcome-ring-2" />
        <svg className="welcome-waves" viewBox="0 0 1440 320" preserveAspectRatio="none">
          <path
            className="wave-path wave-1"
            d="M0,192L60,181.3C120,171,240,149,360,154.7C480,160,600,192,720,197.3C840,203,960,181,1080,160C1200,139,1320,117,1380,106.7L1440,96L1440,320L0,320Z"
          />
          <path
            className="wave-path wave-2"
            d="M0,224L80,213.3C160,203,320,181,480,186.7C640,192,800,224,960,224C1120,224,1280,192,1360,176L1440,160L1440,320L0,320Z"
          />
        </svg>
      </div>

      <div className="welcome-card">
        <div className="welcome-logo-wrap">
          <img className="welcome-logo" src="/logo.jpg" alt="JoMusic" />
          <div className="welcome-eq" aria-hidden="true">
            <span />
            <span />
            <span />
            <span />
          </div>
        </div>

        <h1 className="welcome-title">JoMusic</h1>

        <form className="welcome-form" onSubmit={handleSubmit}>
          <input
            type="text"
            className="welcome-input"
            placeholder="Your name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            maxLength={32}
            autoFocus
          />
          <button
            type="submit"
            className="welcome-submit-btn"
            disabled={!name.trim()}
          >
            <span>Continue</span>
            <ArrowRight size={17} />
          </button>
        </form>
        <p className="welcome-credit">Made by Joel</p>
      </div>
    </div>
  );
}
