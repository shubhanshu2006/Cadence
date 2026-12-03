import React, { useEffect, useMemo, useState } from 'react';
import { Play, Pause, Radio, Flame, ListPlus, FolderPlus } from 'lucide-react';
import { SongItem, HomeSection } from '../types';
import { SpeedDial } from '../components/SpeedDial';
import { QuickPicks } from '../components/QuickPicks';
import { usePlayer } from '../context/PlayerContext';
import { getRelatedSongs, mixSongs } from '../utils/recommendations';

interface HomeViewProps {
  homeSections: HomeSection[];
  isLoading: boolean;
}

export const HomeView: React.FC<HomeViewProps> = ({
  homeSections,
  isLoading,
}) => {
  const {
    currentSong,
    isPlaying,
    playSong,
    togglePlayPause,
    addToQueue,
    setTargetSongForPlaylist,
    history,
    likedSongs,
    playlists,
  } = usePlayer();
  const [result, setResult] = useState<{ seeds: SongItem[]; songs: SongItem[] }>();
  const playlistSongs = useMemo(() => mixSongs(
    playlists.map((playlist) => playlist.songs.slice().reverse()), 54
  ), [playlists]);
  const savedSongs = useMemo(() => mixSongs([likedSongs, playlistSongs], 54), [likedSongs, playlistSongs]);
  const sources = useMemo(() => mixSongs([history, likedSongs, playlistSongs], 54), [history, likedSongs, playlistSongs]);
  const seeds = useMemo(() => sources.slice(0, 7), [sources]);
  const hasPersonalSignals = sources.length > 0;
  const isLoadingPersonalized = hasPersonalSignals && result?.seeds !== seeds;
  const recommendations = result?.seeds === seeds ? result.songs : [];
  const personalCatalog = hasPersonalSignals
    ? mixSongs([sources, recommendations], 54)
    : homeSections.flatMap((section) => section.items);
  const speedDialSongs = personalCatalog.slice(0, 27);
  const quickPickSongs = personalCatalog.length > 27
    ? personalCatalog.slice(27, 45)
    : personalCatalog.slice(9, 21);

  useEffect(() => {
    if (!seeds.length) return;
    let cancelled = false;
    const known = new Set([...history, ...likedSongs, ...playlists.flatMap((p) => p.songs)].map((s) => s.id));
    Promise.all(seeds.map(getRelatedSongs)).then((groups) => {
      if (!cancelled) {
        const songs = mixSongs(groups.map((group) => group.filter((song) => !known.has(song.id))), 54);
        setResult({ seeds, songs });
      }
    });
    return () => { cancelled = true; };
  }, [seeds, history, likedSongs, playlists]);

  return (
    <div className="home-feed">
      {/* Hero Welcome Banner */}
      <div className="hero-banner">
        {speedDialSongs[0] && (
          <img className="radio-cover" alt=""
            src={speedDialSongs[0].thumbnailUrl || `https://i.ytimg.com/vi/${speedDialSongs[0].id}/hqdefault.jpg`} />
        )}
        <div className="hero-text">
          <h1>Cadence Radio</h1>
          <p>{speedDialSongs[0]
            ? `Starting with ${speedDialSongs[0].title}`
            : 'Play a song and discover related tracks.'}</p>
          <div className="hero-actions">
            <button
              className="btn-primary"
              disabled={!speedDialSongs.length}
              onClick={() => {
                if (speedDialSongs.length > 0) {
                  playSong(speedDialSongs[0]);
                }
              }}
            >
              <Radio size={18} />
              <span>Start radio</span>
            </button>
          </div>
        </div>

      </div>

      {/* Speed Dial 3x3 Card Grid */}
      <SpeedDial songs={speedDialSongs} isLoading={!hasPersonalSignals && isLoading} />

      {isLoadingPersonalized && hasPersonalSignals && (
        <QuickPicks title="Made for you" songs={[]} isLoading />
      )}
      {!isLoadingPersonalized && hasPersonalSignals && recommendations.length > 0 && (
        <QuickPicks title="Made for you" songs={recommendations.slice(0, 18)} isLoading={false} />
      )}

      <QuickPicks
        title={hasPersonalSignals ? 'Quick Picks From Your Taste' : 'Quick Picks For You'}
        songs={quickPickSongs}
        isLoading={isLoading || (hasPersonalSignals && isLoadingPersonalized)}
      />

      {/* Personalized shelves, with the original themed feed only for users without activity. */}
      {(hasPersonalSignals
        ? [
            { title: 'Recommended From Your Listening', items: personalCatalog.slice(18, 30) },
            { title: 'From Your Likes & Playlists', items: savedSongs.slice(0, 12) },
          ]
        : homeSections.filter((section) => section.title.toLowerCase() !== 'bachata')
      ).map((sec, idx) => {
        if (sec.items.length === 0) return null;
        return (
          <div key={idx}>
            <div className="section-header" style={{ marginBottom: '1rem' }}>
              <h2 className="section-title">
                <Flame size={20} color="#ff2d55" />
                <span>{sec.title}</span>
              </h2>
            </div>
            <div className="grid-3x3">
              {sec.items.slice(0, 6).map((song, songIdx) => {
                const isThisPlaying = currentSong?.id === song.id && isPlaying;
                const isThisSelected = currentSong?.id === song.id;

                return (
                  <div
                    key={`${sec.title}-${song.id}-${songIdx}`}
                    className={`speed-dial-card ${isThisSelected ? 'active-playing' : ''}`}
                    onClick={() => {
                      if (isThisSelected) {
                        togglePlayPause();
                      } else {
                        playSong(song);
                      }
                    }}
                  >
                    <img
                      src={song.thumbnailUrl || `https://i.ytimg.com/vi/${song.id}/hqdefault.jpg`}
                      alt={song.title}
                      className="speed-dial-thumb"
                      loading="lazy"
                    />
                    <div className="speed-dial-info">
                      <div className="speed-dial-title" title={song.title}>
                        {song.title}
                      </div>
                      <div className="speed-dial-artist">
                        {song.artists && song.artists.length > 0
                          ? song.artists.map((a) => a.name).join(', ')
                          : 'Various Artists'}
                      </div>
                    </div>

                    {/* Action Buttons on Card */}
                    <div className="card-action-btns" onClick={(e) => e.stopPropagation()}>
                      <button
                        className="card-quick-btn"
                        onClick={() => addToQueue(song)}
                        title="Add to queue"
                      >
                        <ListPlus size={15} />
                      </button>

                      <button
                        className="card-quick-btn"
                        onClick={() => setTargetSongForPlaylist(song)}
                        title="Add to playlist"
                      >
                        <FolderPlus size={15} />
                      </button>

                      <button
                        className="play-hover-btn"
                        onClick={() => {
                          if (isThisSelected) {
                            togglePlayPause();
                          } else {
                            playSong(song);
                          }
                        }}
                        title={isThisPlaying ? 'Pause' : 'Play'}
                      >
                        {isThisPlaying ? <Pause size={15} fill="white" /> : <Play size={15} fill="white" />}
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        );
      })}
    </div>
  );
};
