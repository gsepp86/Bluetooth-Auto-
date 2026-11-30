package it.radiosmart.bluetoothauto;

import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/** Uscite audio del sistema, instradamento delle chiamate e diagnostica. */
public final class AudioIo {

    public static final int ICON_SPEAKER = 0;
    public static final int ICON_HEADPHONES = 1;
    public static final int ICON_CAR = 2;
    public static final int ICON_USB = 3;
    public static final int ICON_PHONE = 4;

    public static final class Out {
        public final AudioDeviceInfo info;
        public final String name;
        public final boolean bluetooth;
        public final int icon;

        Out(AudioDeviceInfo info, String name, boolean bluetooth, int icon) {
            this.info = info;
            this.name = name;
            this.bluetooth = bluetooth;
            this.icon = icon;
        }
    }

    private AudioIo() {
    }

    public static AudioManager am(Context c) {
        return (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
    }

    public static List<Out> outputs(Context c) {
        List<Out> out = new ArrayList<Out>();
        AudioManager am = am(c);
        if (am == null) {
            return out;
        }
        AudioDeviceInfo[] devices;
        try {
            devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        } catch (Exception e) {
            return out;
        }
        if (devices == null) {
            return out;
        }
        for (AudioDeviceInfo d : devices) {
            if (d == null || !d.isSink()) {
                continue;
            }
            int icon;
            boolean bt = isBluetooth(d.getType());
            if (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    || d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                icon = ICON_CAR;
            } else if (d.getType() == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                    || d.getType() == AudioDeviceInfo.TYPE_WIRED_HEADSET) {
                icon = ICON_HEADPHONES;
            } else if (d.getType() == AudioDeviceInfo.TYPE_USB_DEVICE
                    || d.getType() == AudioDeviceInfo.TYPE_USB_HEADSET) {
                icon = ICON_USB;
            } else if (d.getType() == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) {
                icon = ICON_PHONE;
            } else {
                icon = ICON_SPEAKER;
            }
            String name = d.getProductName() != null ? d.getProductName().toString() : "";
            if (name.length() == 0) {
                name = label(d.getType());
            }
            out.add(new Out(d, name, bt, icon));
        }
        return out;
    }

    public static boolean isBluetooth(int type) {
        return type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO;
    }

    public static String label(int type) {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) {
            return "Bluetooth A2DP";
        }
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
            return "Bluetooth vivavoce";
        }
        if (type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
            return "Altoparlante";
        }
        if (type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) {
            return "Auricolare";
        }
        if (type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES) {
            return "Cuffie";
        }
        if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET) {
            return "Cuffie con microfono";
        }
        if (type == AudioDeviceInfo.TYPE_USB_DEVICE) {
            return "USB";
        }
        if (type == AudioDeviceInfo.TYPE_USB_HEADSET) {
            return "USB con microfono";
        }
        if (type == AudioDeviceInfo.TYPE_HDMI) {
            return "HDMI";
        }
        return "Uscita audio";
    }

    public static AudioDeviceInfo bluetoothSco(Context c) {
        for (Out o : outputs(c)) {
            if (o.info.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                return o.info;
            }
        }
        return null;
    }

    public static AudioDeviceInfo bluetoothA2dp(Context c) {
        for (Out o : outputs(c)) {
            if (o.info.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) {
                return o.info;
            }
        }
        return null;
    }

    public static AudioDeviceInfo speaker(Context c) {
        for (Out o : outputs(c)) {
            if (o.info.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                return o.info;
            }
        }
        return null;
    }

    /** Porta l'audio delle telefonate sul vivavoce Bluetooth (Android 12+). */
    public static boolean routeCallToBluetooth(Context c) {
        if (Build.VERSION.SDK_INT < 31) {
            return legacySco(c, true);
        }
        AudioManager am = am(c);
        AudioDeviceInfo sco = bluetoothSco(c);
        if (am == null || sco == null) {
            return false;
        }
        try {
            return am.setCommunicationDevice(sco);
        } catch (Exception e) {
            return false;
        }
    }

    public static void clearCallDevice(Context c) {
        if (Build.VERSION.SDK_INT < 31) {
            legacySco(c, false);
            return;
        }
        AudioManager am = am(c);
        if (am == null) {
            return;
        }
        try {
            am.clearCommunicationDevice();
        } catch (Exception ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean legacySco(Context c, boolean on) {
        AudioManager am = am(c);
        if (am == null) {
            return false;
        }
        try {
            if (on) {
                am.startBluetoothSco();
                am.setBluetoothScoOn(true);
            } else {
                am.stopBluetoothSco();
                am.setBluetoothScoOn(false);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String routeName(Context c) {
        for (Out o : outputs(c)) {
            if (o.bluetooth) {
                return o.name;
            }
        }
        return "Altoparlante";
    }

    public static String diagnostics(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("Uscite audio:\n");
        for (Out o : outputs(c)) {
            sb.append("- ").append(o.name).append(" (").append(label(o.info.getType()))
                    .append(o.bluetooth ? ", bluetooth" : "").append(")\n");
        }
        AudioManager am = am(c);
        if (am != null) {
            try {
                sb.append("Volume musica: ").append(am.getStreamVolume(AudioManager.STREAM_MUSIC))
                        .append('/').append(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
                        .append("\n");
            } catch (Exception ignored) {
            }
            try {
                sb.append("Modo audio: ").append(am.getMode()).append("\n");
            } catch (Exception ignored) {
            }
        }
        return sb.toString();
    }
}
