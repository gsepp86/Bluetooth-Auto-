package it.radiosmart.bluetoothauto;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Motore di riproduzione unico dell'app. Vive quanto il processo: la musica
 * continua quando l'app va in secondo piano o quando si usa un'altra app.
 */
public final class Player {

    public interface Listener {
        void onPlayerChanged();
    }

    private static Player inst;

    public static synchronized Player get(Context c) {
        if (inst == null) {
            inst = new Player(c.getApplicationContext());
        }
        return inst;
    }

    private final Context ctx;
    private final AudioManager am;
    private final MediaPlayer mp;
    private final AudioAttributes attrs;
    private final AudioFocusRequest focusReq;
    private final MediaSession session;
    private final Random rnd = new Random();
    private final List<Listener> listeners = new ArrayList<Listener>();
    private final List<Music.Track> queue = new ArrayList<Music.Track>();

    private int index = -1;
    private boolean prepared;
    private boolean playWhenReady;
    private boolean playing;
    private boolean hasFocus;
    private boolean resumePending;
    private float duck = 1f;
    private AudioDeviceInfo sink;
    private String error = "";

    private boolean shuffle;
    private boolean repeatAll = true;
    private boolean duckInsteadOfPause;
    private boolean pauseForOthers = true;
    private boolean resumeAfterFocus = true;

    private Player(Context c) {
        ctx = c;
        am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(new AudioManager.OnAudioFocusChangeListener() {
                    @Override
                    public void onAudioFocusChange(int change) {
                        focusChanged(change);
                    }
                })
                .build();

        MediaSession s = null;
        try {
            s = new MediaSession(c, "BluetoothAuto");
            s.setCallback(new MediaSession.Callback() {
                @Override
                public void onPlay() {
                    play();
                }

                @Override
                public void onPause() {
                    pause();
                }

                @Override
                public void onSkipToNext() {
                    next(true);
                }

                @Override
                public void onSkipToPrevious() {
                    prev();
                }

                @Override
                public void onSeekTo(long pos) {
                    seekTo((int) pos);
                }

                @Override
                public void onStop() {
                    pause();
                }
            });
            s.setActive(true);
        } catch (Exception ignored) {
        }
        session = s;

        MediaPlayer p = null;
        try {
            p = new MediaPlayer();
            p.setAudioAttributes(attrs);
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer player) {
                    prepared = true;
                    if (playWhenReady) {
                        startInternal();
                    }
                    pushState();
                }
            });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer player) {
                    playing = false;
                    next(false);
                }
            });
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer player, int what, int extra) {
                    prepared = false;
                    playing = false;
                    error = "Brano non riproducibile (" + what + "/" + extra + ")";
                    pushState();
                    return true;
                }
            });
        } catch (Exception e) {
            error = "Lettore audio non disponibile";
        }
        mp = p;
        pushState();
    }

    // ------------------------------------------------------------------
    // Ascoltatori (la vista)
    // ------------------------------------------------------------------

    public void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) {
            listeners.add(l);
        }
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    private void notifyListeners() {
        List<Listener> copy = new ArrayList<Listener>(listeners);
        for (Listener l : copy) {
            try {
                l.onPlayerChanged();
            } catch (Exception ignored) {
            }
        }
    }

    // ------------------------------------------------------------------
    // Coda
    // ------------------------------------------------------------------

    public List<Music.Track> queue() {
        return Collections.unmodifiableList(queue);
    }

    public void setQueue(List<Music.Track> list) {
        Music.Track cur = current();
        queue.clear();
        if (list != null) {
            queue.addAll(list);
        }
        index = -1;
        if (cur != null) {
            for (int i = 0; i < queue.size(); i++) {
                if (queue.get(i).id == cur.id) {
                    index = i;
                    break;
                }
            }
        }
        pushState();
    }

    public Music.Track current() {
        return index >= 0 && index < queue.size() ? queue.get(index) : null;
    }

    public int index() {
        return index;
    }

    public boolean isPrepared() {
        return prepared;
    }

    public boolean isPlaying() {
        try {
            return prepared && playing && mp.isPlaying();
        } catch (Exception e) {
            return false;
        }
    }

    public boolean wantsPlay() {
        return playWhenReady;
    }

    public String error() {
        return error;
    }

    public void clearError() {
        error = "";
    }

    public boolean shuffle() {
        return shuffle;
    }

    public void setShuffle(boolean b) {
        shuffle = b;
        pushState();
    }

    public boolean repeatAll() {
        return repeatAll;
    }

    public void setRepeatAll(boolean b) {
        repeatAll = b;
        pushState();
    }

    public boolean pauseForOthers() {
        return pauseForOthers;
    }

    public void setPauseForOthers(boolean b) {
        pauseForOthers = b;
    }

    public boolean duckInsteadOfPause() {
        return duckInsteadOfPause;
    }

    public void setDuckInsteadOfPause(boolean b) {
        duckInsteadOfPause = b;
    }

    public boolean resumeAfterFocus() {
        return resumeAfterFocus;
    }

    public void setResumeAfterFocus(boolean b) {
        resumeAfterFocus = b;
    }

    public AudioDeviceInfo sink() {
        return sink;
    }

    public void setSink(AudioDeviceInfo d) {
        sink = d;
        try {
            if (prepared && d != null) {
                mp.setPreferredDevice(d);
            }
        } catch (Exception ignored) {
        }
        pushState();
    }

    public MediaSession.Token sessionToken() {
        return session != null ? session.getSessionToken() : null;
    }

    public int position() {
        try {
            return prepared ? mp.getCurrentPosition() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    public int duration() {
        Music.Track t = current();
        if (t != null && t.duration > 0) {
            return (int) t.duration;
        }
        try {
            return prepared ? mp.getDuration() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    // ------------------------------------------------------------------
    // Comandi
    // ------------------------------------------------------------------

    public void play() {
        if (queue.isEmpty()) {
            error = "Nessun brano: consenti l'accesso ai file audio";
            pushState();
            return;
        }
        if (!prepared || index < 0) {
            playAt(index < 0 ? 0 : index);
            return;
        }
        playWhenReady = true;
        startInternal();
        pushState();
    }

    public void pause() {
        playWhenReady = false;
        resumePending = false;
        pauseInternal();
        abandonFocus();
        pushState();
    }

    public void toggle() {
        if (isPlaying() || playWhenReady) {
            pause();
        } else {
            play();
        }
    }

    public void playAt(int i) {
        if (queue.isEmpty()) {
            error = "Nessun brano nella libreria";
            pushState();
            return;
        }
        if (i < 0) {
            i = 0;
        }
        if (i >= queue.size()) {
            i = queue.size() - 1;
        }
        index = i;
        prepared = false;
        playing = false;
        playWhenReady = true;
        error = "";
        try {
            mp.reset();
            mp.setAudioAttributes(attrs);
            if (sink != null) {
                mp.setPreferredDevice(sink);
            }
            mp.setDataSource(ctx, queue.get(i).uri);
            mp.prepareAsync();
        } catch (Exception e) {
            prepared = false;
            playWhenReady = false;
            error = "Impossibile aprire il brano";
        }
        PlaybackService.start(ctx);
        pushState();
    }

    public void next(boolean user) {
        if (queue.isEmpty()) {
            return;
        }
        if (index < 0) {
            playAt(0);
            return;
        }
        int n;
        if (shuffle && queue.size() > 1) {
            do {
                n = rnd.nextInt(queue.size());
            } while (n == index);
        } else {
            n = index + 1;
            if (n >= queue.size()) {
                if (repeatAll || user) {
                    n = 0;
                } else {
                    pause();
                    return;
                }
            }
        }
        playAt(n);
    }

    public void prev() {
        if (queue.isEmpty()) {
            return;
        }
        if (position() > 4000) {
            seekTo(0);
            return;
        }
        int n = index - 1;
        if (n < 0) {
            n = repeatAll ? queue.size() - 1 : 0;
        }
        playAt(n);
    }

    public void seekTo(int ms) {
        try {
            if (prepared) {
                mp.seekTo(Math.max(0, ms));
            }
        } catch (Exception ignored) {
        }
        pushState();
    }

    // ------------------------------------------------------------------
    // Fuoco audio: WhatsApp e altre app possono prendere l'audio
    // ------------------------------------------------------------------

    private boolean requestFocus() {
        if (hasFocus) {
            return true;
        }
        if (am == null) {
            hasFocus = true;
            return true;
        }
        try {
            int r = am.requestAudioFocus(focusReq);
            hasFocus = r == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Exception e) {
            hasFocus = false;
        }
        return hasFocus;
    }

    private void abandonFocus() {
        if (!hasFocus) {
            return;
        }
        hasFocus = false;
        if (am == null) {
            return;
        }
        try {
            am.abandonAudioFocusRequest(focusReq);
        } catch (Exception ignored) {
        }
    }

    private void focusChanged(int change) {
        if (change == AudioManager.AUDIOFOCUS_GAIN) {
            applyVolume(1f);
            if (resumePending && resumeAfterFocus) {
                resumePending = false;
                playWhenReady = true;
                if (prepared) {
                    startInternal();
                }
            }
            pushState();
        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            if (duckInsteadOfPause) {
                applyVolume(0.25f);
                pushState();
            } else if (playing && pauseForOthers) {
                resumePending = true;
                pauseInternal();
                pushState();
            }
        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            if (playing && pauseForOthers) {
                resumePending = true;
                pauseInternal();
                pushState();
            }
        } else if (change == AudioManager.AUDIOFOCUS_LOSS) {
            resumePending = false;
            pauseInternal();
            abandonFocus();
            pushState();
        }
    }

    private void pauseInternal() {
        playWhenReady = false;
        try {
            if (playing) {
                mp.pause();
            }
        } catch (Exception ignored) {
        }
        playing = false;
    }

    private void startInternal() {
        if (mp == null) {
            error = "Lettore audio non disponibile";
            playWhenReady = false;
            pushState();
            return;
        }
        if (!requestFocus()) {
            error = "Riproduzione senza fuoco audio (un'altra app lo usa)";
        }
        applyVolume(duck);
        try {
            mp.start();
            playing = true;
        } catch (Exception e) {
            playing = false;
            error = "Riproduzione non avviata";
        }
        PlaybackService.start(ctx);
    }

    private void applyVolume(float f) {
        duck = Math.max(0.02f, Math.min(1f, f));
        try {
            if (prepared) {
                mp.setVolume(duck, duck);
            }
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------
    // Sessione: comandi dal volante / head unit
    // ------------------------------------------------------------------

    private void pushState() {
        Music.Track t = current();
        int pos = position();
        int dur = duration();
        if (session != null) {
            PlaybackState.Builder b = new PlaybackState.Builder();
            b.setActions(PlaybackState.ACTION_PLAY
                    | PlaybackState.ACTION_PAUSE
                    | PlaybackState.ACTION_PLAY_PAUSE
                    | PlaybackState.ACTION_SKIP_TO_NEXT
                    | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                    | PlaybackState.ACTION_SEEK_TO
                    | PlaybackState.ACTION_STOP);
            int st;
            if (playing) {
                st = PlaybackState.STATE_PLAYING;
            } else if (t != null && playWhenReady) {
                st = PlaybackState.STATE_BUFFERING;
            } else if (t != null) {
                st = PlaybackState.STATE_PAUSED;
            } else {
                st = PlaybackState.STATE_NONE;
            }
            b.setState(st, pos, playing ? 1f : 0f);
            try {
                session.setPlaybackState(b.build());
            } catch (Exception ignored) {
            }

            MediaMetadata.Builder m = new MediaMetadata.Builder();
            m.putString(MediaMetadata.METADATA_KEY_TITLE, t != null ? t.title : "Bluetooth Auto");
            m.putString(MediaMetadata.METADATA_KEY_ARTIST, t != null ? t.artist : "");
            m.putString(MediaMetadata.METADATA_KEY_ALBUM, t != null ? t.album : "");
            m.putLong(MediaMetadata.METADATA_KEY_DURATION, dur > 0 ? dur : 0L);
            try {
                session.setMetadata(m.build());
            } catch (Exception ignored) {
            }
        }
        notifyListeners();
    }
}
