package it.radiosmart.bluetoothauto;

import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Stato del Bluetooth: adattatore, dispositivi associati e profili A2DP / viva voce.
 * Non tutti i telefoni e le head unit permettono di collegare un dispositivo via
 * codice: quando il collegamento diretto non e' consentito si apre la schermata
 * Bluetooth di sistema, che lo fa.
 */
public final class BtLink {

    public static final class Dev {
        public final BluetoothDevice raw;
        public final String name;
        public final String address;
        public final int major;
        public int a2dp = -1;
        public int hfp = -1;
        public int bond = BluetoothDevice.BOND_NONE;

        Dev(BluetoothDevice d, String name, String address, int major) {
            this.raw = d;
            this.name = name;
            this.address = address;
            this.major = major;
        }

        public boolean connected() {
            return a2dp == BluetoothProfile.STATE_CONNECTED || hfp == BluetoothProfile.STATE_CONNECTED;
        }

        public boolean audioConnected() {
            return a2dp == BluetoothProfile.STATE_CONNECTED;
        }

        public boolean phoneConnected() {
            return hfp == BluetoothProfile.STATE_CONNECTED;
        }

        public boolean bonded() {
            return bond == BluetoothDevice.BOND_BONDED;
        }
    }

    public interface Listener {
        void onBtChanged();
    }

    private final Context ctx;
    private final BluetoothAdapter adapter;
    private final List<Dev> devs = new ArrayList<Dev>();
    private final List<Listener> listeners = new ArrayList<Listener>();
    private BluetoothA2dp a2dp;
    private BluetoothHeadset hfp;
    private final BroadcastReceiver receiver;
    private boolean registered;
    private long lastRefresh;
    private String note = "";
    private BluetoothProfile.ServiceListener profileListener;
    private boolean a2dpRequested;
    private boolean hfpRequested;
    private long lastProfileTry;

    public BtLink(Context c) {
        ctx = c.getApplicationContext();
        BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        adapter = bm != null ? bm.getAdapter() : null;
        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                refresh();
                notifyListeners();
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        f.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
        f.addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                ctx.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED);
            } else {
                ctx.registerReceiver(receiver, f);
            }
            registered = true;
        } catch (Exception ignored) {
        }
        connectProfiles();
        refresh();
    }

    private void connectProfiles() {
        if (adapter == null) {
            return;
        }
        if (profileListener == null) {
            profileListener = new BluetoothProfile.ServiceListener() {
                @Override
                public void onServiceConnected(int profile, BluetoothProfile proxy) {
                    if (profile == BluetoothProfile.A2DP && proxy instanceof BluetoothA2dp) {
                        a2dp = (BluetoothA2dp) proxy;
                    } else if (profile == BluetoothProfile.HEADSET && proxy instanceof BluetoothHeadset) {
                        hfp = (BluetoothHeadset) proxy;
                    }
                    refresh();
                    notifyListeners();
                }

                @Override
                public void onServiceDisconnected(int profile) {
                    if (profile == BluetoothProfile.A2DP) {
                        a2dp = null;
                    } else if (profile == BluetoothProfile.HEADSET) {
                        hfp = null;
                    }
                    notifyListeners();
                }
            };
        }
        lastProfileTry = System.currentTimeMillis();
        try {
            a2dpRequested = adapter.getProfileProxy(ctx, profileListener, BluetoothProfile.A2DP);
            hfpRequested = adapter.getProfileProxy(ctx, profileListener, BluetoothProfile.HEADSET);
        } catch (Exception ignored) {
        }
    }

    /** True quando almeno un profilo (A2DP o viva voce) risponde all'app. */
    public boolean profilesReady() {
        return a2dp != null || hfp != null;
    }

    /** True quando il sistema ha accettato la richiesta dei profili. */
    public boolean profilesRequested() {
        return a2dpRequested || hfpRequested;
    }

    public void close() {
        if (registered) {
            try {
                ctx.unregisterReceiver(receiver);
            } catch (Exception ignored) {
            }
            registered = false;
        }
        if (adapter != null) {
            try {
                if (a2dp != null) {
                    adapter.closeProfileProxy(BluetoothProfile.A2DP, a2dp);
                }
                if (hfp != null) {
                    adapter.closeProfileProxy(BluetoothProfile.HEADSET, hfp);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) {
            listeners.add(l);
        }
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    private void notifyListeners() {
        for (Listener l : new ArrayList<Listener>(listeners)) {
            try {
                l.onBtChanged();
            } catch (Exception ignored) {
            }
        }
    }

    public boolean available() {
        return adapter != null;
    }

    public boolean enabled() {
        try {
            return adapter != null && adapter.isEnabled();
        } catch (Exception e) {
            return false;
        }
    }

    public String adapterName() {
        try {
            return adapter != null ? adapter.getName() : "";
        } catch (Exception e) {
            return "";
        }
    }

    public void enable() {
        try {
            if (adapter != null) {
                adapter.enable();
            }
        } catch (Exception e) {
            note = "Non e' possibile attivare il Bluetooth da qui";
        }
    }

    public String note() {
        return note;
    }

    public List<Dev> devices() {
        return devs;
    }

    public Dev connected() {
        for (Dev d : devs) {
            if (d.connected()) {
                return d;
            }
        }
        return null;
    }

    public Dev audioDevice() {
        for (Dev d : devs) {
            if (d.audioConnected()) {
                return d;
            }
        }
        return null;
    }

    public Dev phoneDevice() {
        for (Dev d : devs) {
            if (d.phoneConnected()) {
                return d;
            }
        }
        return null;
    }

    public void maybeRefresh(long everyMs) {
        long now = System.currentTimeMillis();
        if (now - lastRefresh > everyMs) {
            refresh();
        }
        if (!profilesReady() && now - lastProfileTry > 5000) {
            connectProfiles();
        }
    }

    public int pairedCount() {
        return devs.size();
    }

    public void refresh() {
        devs.clear();
        if (adapter == null) {
            return;
        }
        Set<BluetoothDevice> bonded;
        try {
            bonded = adapter.getBondedDevices();
        } catch (Exception e) {
            lastRefresh = System.currentTimeMillis();
            return;
        }
        if (bonded == null) {
            lastRefresh = System.currentTimeMillis();
            return;
        }
        for (BluetoothDevice d : bonded) {
            String name;
            String addr;
            int major = -1;
            try {
                name = d.getName();
            } catch (Exception e) {
                name = null;
            }
            try {
                addr = d.getAddress();
            } catch (Exception e) {
                addr = "";
            }
            try {
                BluetoothClass bc = d.getBluetoothClass();
                if (bc != null) {
                    major = bc.getMajorDeviceClass();
                }
            } catch (Exception ignored) {
            }
            if (name == null || name.length() == 0) {
                name = "Dispositivo";
            }
            Dev dev = new Dev(d, name, addr, major);
            try {
                dev.bond = d.getBondState();
            } catch (Exception ignored) {
            }
            try {
                if (a2dp != null) {
                    dev.a2dp = a2dp.getConnectionState(d);
                }
            } catch (Exception ignored) {
            }
            try {
                if (hfp != null) {
                    dev.hfp = hfp.getConnectionState(d);
                }
            } catch (Exception ignored) {
            }
            devs.add(dev);
        }
        Collections.sort(devs, new Comparator<Dev>() {
            @Override
            public int compare(Dev a, Dev b) {
                if (a.connected() != b.connected()) {
                    return a.connected() ? -1 : 1;
                }
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        lastRefresh = System.currentTimeMillis();
    }

    public boolean connect(int i) {
        Dev d = devAt(i);
        if (d == null) {
            return false;
        }
        boolean ok = callProfile(a2dp, "connect", d.raw);
        if (!ok) {
            ok = callProfile(hfp, "connect", d.raw);
        }
        note = ok ? "Collegamento richiesto a " + d.name
                : "Android non consente il collegamento diretto: usa Impostazioni Bluetooth";
        refresh();
        notifyListeners();
        return ok;
    }

    public boolean disconnect(int i) {
        Dev d = devAt(i);
        if (d == null) {
            return false;
        }
        boolean ok = callProfile(a2dp, "disconnect", d.raw);
        if (!ok) {
            ok = callProfile(hfp, "disconnect", d.raw);
        }
        note = ok ? "Scollegamento richiesto" : "Usa Impostazioni Bluetooth per scollegare";
        refresh();
        notifyListeners();
        return ok;
    }

    public Dev devAt(int i) {
        return i >= 0 && i < devs.size() ? devs.get(i) : null;
    }

    private boolean callProfile(Object proxy, String method, BluetoothDevice dev) {
        if (proxy == null) {
            return false;
        }
        try {
            Method m = proxy.getClass().getMethod(method, BluetoothDevice.class);
            Object r = m.invoke(proxy, dev);
            return r instanceof Boolean && (Boolean) r;
        } catch (Exception e) {
            return false;
        }
    }

    public String stateLabel(int state) {
        if (state == BluetoothProfile.STATE_CONNECTED) {
            return "collegato";
        }
        if (state == BluetoothProfile.STATE_CONNECTING) {
            return "collegamento";
        }
        if (state == BluetoothProfile.STATE_DISCONNECTING) {
            return "scollegamento";
        }
        if (state == BluetoothProfile.STATE_DISCONNECTED) {
            return "non collegato";
        }
        return "n/d";
    }

    public String bondLabel(int bond) {
        if (bond == BluetoothDevice.BOND_BONDED) {
            return "associato";
        }
        if (bond == BluetoothDevice.BOND_BONDING) {
            return "associazione";
        }
        return "non associato";
    }

    private String profileLabel(boolean requested, Object proxy) {
        if (proxy != null) {
            return "disponibile";
        }
        return requested ? "richiesto, non collegato" : "non disponibile";
    }

    public String diagnostics() {
        StringBuilder sb = new StringBuilder();
        sb.append("Bluetooth Auto - diagnostica\n");
        sb.append("Android ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Dispositivo: ").append(Build.MANUFACTURER).append(' ')
                .append(Build.MODEL).append("\n\n");
        sb.append("Adattatore: ")
                .append(adapter == null ? "assente" : (enabled() ? "attivo" : "spento"))
                .append(adapterName().length() > 0 ? " (" + adapterName() + ")" : "")
                .append("\n");
        sb.append("Dispositivi associati: ").append(devs.size()).append("\n");
        for (Dev d : devs) {
            sb.append("- ").append(d.name).append("  ").append(d.address).append("\n");
            sb.append("   ").append(bondLabel(d.bond))
                    .append(" | A2DP: ").append(stateLabel(d.a2dp))
                    .append(" | viva voce: ").append(stateLabel(d.hfp)).append("\n");
        }
        sb.append("\nProfili all'app: A2DP ")
                .append(profileLabel(a2dpRequested, a2dp))
                .append(", viva voce ").append(profileLabel(hfpRequested, hfp)).append("\n");
        if (!profilesReady()) {
            sb.append("La testata non espone i profili A2DP/HFP all'app, quindi lo stato\n")
                    .append("dei dispositivi resta 'n/d': si legge solo dalle uscite audio.\n");
        }
        sb.append("\n").append(AudioIo.diagnostics(ctx));
        return sb.toString();
    }
}
