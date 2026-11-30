package it.radiosmart.bluetoothauto;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;

/** Elenco dei brani presenti sul dispositivo (MediaStore). */
public final class Music {

    public static final class Track {
        public final long id;
        public final String title;
        public final String artist;
        public final String album;
        public final long duration;
        public final Uri uri;

        Track(long id, String title, String artist, String album, long duration, Uri uri) {
            this.id = id;
            this.title = title;
            this.artist = artist;
            this.album = album;
            this.duration = duration;
            this.uri = uri;
        }
    }

    private Music() {
    }

    public static List<Track> load(Context ctx) {
        List<Track> out = new ArrayList<Track>();
        if (ctx == null) {
            return out;
        }
        ContentResolver cr = ctx.getContentResolver();
        String[] proj = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION
        };
        String where = MediaStore.Audio.Media.IS_MUSIC + "!=0";
        String order = MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC";
        Cursor c = null;
        try {
            c = cr.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, where, null, order);
            if (c == null) {
                return out;
            }
            int idCol = c.getColumnIndex(MediaStore.Audio.Media._ID);
            int titleCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE);
            int artistCol = c.getColumnIndex(MediaStore.Audio.Media.ARTIST);
            int albumCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM);
            int durCol = c.getColumnIndex(MediaStore.Audio.Media.DURATION);
            if (idCol < 0) {
                return out;
            }
            while (c.moveToNext() && out.size() < 2000) {
                long id = c.getLong(idCol);
                String title = titleCol >= 0 ? clean(c.getString(titleCol)) : "";
                String artist = artistCol >= 0 ? clean(c.getString(artistCol)) : "";
                String album = albumCol >= 0 ? clean(c.getString(albumCol)) : "";
                long dur = durCol >= 0 ? c.getLong(durCol) : 0L;
                if (title.length() == 0) {
                    title = "Brano " + id;
                }
                Uri uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
                out.add(new Track(id, title, artist, album, dur, uri));
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                try {
                    c.close();
                } catch (Exception ignored) {
                }
            }
        }
        return out;
    }

    static String clean(String s) {
        if (s == null) {
            return "";
        }
        if ("<unknown>".equals(s)) {
            return "";
        }
        return s;
    }

    public static String formatTime(int ms) {
        if (ms < 0) {
            ms = 0;
        }
        int total = ms / 1000;
        int m = total / 60;
        int s = total % 60;
        if (m >= 60) {
            int h = m / 60;
            m = m % 60;
            return h + ":" + two(m) + ":" + two(s);
        }
        return m + ":" + two(s);
    }

    private static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }
}
