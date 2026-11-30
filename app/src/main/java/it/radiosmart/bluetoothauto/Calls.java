package it.radiosmart.bluetoothauto;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CallLog;
import android.provider.ContactsContract;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Chiamate: composizione, ultime chiamate e rubrica. */
public final class Calls {

    public static final class Entry {
        public final String name;
        public final String number;
        public final String detail;
        public final int type;

        Entry(String name, String number, String detail, int type) {
            this.name = name;
            this.number = number;
            this.detail = detail;
            this.type = type;
        }
    }

    private Calls() {
    }

    public static List<Entry> recent(Context c, int limit) {
        List<Entry> out = new ArrayList<Entry>();
        String[] proj = {
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE
        };
        Cursor cur = null;
        SimpleDateFormat fmt = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
        try {
            cur = c.getContentResolver().query(CallLog.Calls.CONTENT_URI, proj, null, null,
                    CallLog.Calls.DATE + " DESC");
            if (cur == null) {
                return out;
            }
            int numCol = cur.getColumnIndex(CallLog.Calls.NUMBER);
            int nameCol = cur.getColumnIndex(CallLog.Calls.CACHED_NAME);
            int typeCol = cur.getColumnIndex(CallLog.Calls.TYPE);
            int dateCol = cur.getColumnIndex(CallLog.Calls.DATE);
            while (cur.moveToNext() && out.size() < limit) {
                String num = numCol >= 0 ? safe(cur.getString(numCol)) : "";
                String name = nameCol >= 0 ? safe(cur.getString(nameCol)) : "";
                int type = typeCol >= 0 ? cur.getInt(typeCol) : 0;
                long when = dateCol >= 0 ? cur.getLong(dateCol) : 0L;
                if (num.length() == 0) {
                    continue;
                }
                out.add(new Entry(name, num, fmt.format(new Date(when)), type));
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) {
                try {
                    cur.close();
                } catch (Exception ignored) {
                }
            }
        }
        return out;
    }

    public static List<Entry> contacts(Context c, int limit) {
        List<Entry> out = new ArrayList<Entry>();
        String[] proj = {
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
        };
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI, proj, null, null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC");
            if (cur == null) {
                return out;
            }
            int nameCol = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME);
            int numCol = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);
            while (cur.moveToNext() && out.size() < limit) {
                String name = nameCol >= 0 ? safe(cur.getString(nameCol)) : "";
                String num = numCol >= 0 ? safe(cur.getString(numCol)) : "";
                if (num.length() == 0) {
                    continue;
                }
                out.add(new Entry(name, num, "", 0));
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) {
                try {
                    cur.close();
                } catch (Exception ignored) {
                }
            }
        }
        return out;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    public static boolean dial(Activity a, String number) {
        String n = safe(number);
        if (n.length() == 0) {
            return false;
        }
        Uri uri = Uri.fromParts("tel", n, null);
        try {
            Intent i = new Intent(Intent.ACTION_CALL, uri);
            a.startActivity(i);
            return true;
        } catch (SecurityException e) {
            return dialOnly(a, uri);
        } catch (ActivityNotFoundException e) {
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean dialOnly(Activity a, Uri uri) {
        try {
            a.startActivity(new Intent(Intent.ACTION_DIAL, uri));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String typeName(int type) {
        if (type == CallLog.Calls.INCOMING_TYPE) {
            return "ricevuta";
        }
        if (type == CallLog.Calls.OUTGOING_TYPE) {
            return "effettuata";
        }
        if (type == CallLog.Calls.MISSED_TYPE) {
            return "persa";
        }
        if (type == CallLog.Calls.REJECTED_TYPE) {
            return "rifiutata";
        }
        return "";
    }
}
