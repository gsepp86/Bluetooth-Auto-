package it.radiosmart.bluetoothauto;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private AutoView ui;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ui = new AutoView(this);
        setContentView(ui);
        hideSystemUi();
        requestNeeded();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUi();
            if (ui != null) {
                ui.onShown();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        AudioIo.clearCallDevice(this);
        if (ui != null) {
            ui.onShown();
        }
    }

    @Override
    protected void onDestroy() {
        if (ui != null) {
            ui.release();
        }
        super.onDestroy();
    }

    private void hideSystemUi() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    // ------------------------------------------------------------------
    // Permessi
    // ------------------------------------------------------------------

    public static String[] neededPermissions() {
        List<String> p = new ArrayList<String>();
        if (Build.VERSION.SDK_INT >= 31) {
            p.add(Manifest.permission.BLUETOOTH_CONNECT);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            p.add(Manifest.permission.POST_NOTIFICATIONS);
            p.add(Manifest.permission.READ_MEDIA_AUDIO);
        } else {
            p.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
        p.add(Manifest.permission.READ_CONTACTS);
        p.add(Manifest.permission.READ_CALL_LOG);
        p.add(Manifest.permission.CALL_PHONE);
        return p.toArray(new String[0]);
    }

    public void requestNeeded() {
        List<String> missing = new ArrayList<String>();
        for (String p : neededPermissions()) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
                missing.add(p);
            }
        }
        if (!missing.isEmpty()) {
            try {
                requestPermissions(missing.toArray(new String[0]), 7);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] result) {
        super.onRequestPermissionsResult(code, perms, result);
        if (ui != null) {
            ui.onShown();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (ui != null) {
            if (keyCode == KeyEvent.KEYCODE_BACK && ui.closeOverlay()) {
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                ui.nudgeVolume(5);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                ui.nudgeVolume(-5);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                ui.togglePlay();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY) {
                ui.playMusic();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) {
                ui.pauseMusic();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) {
                ui.nextTrack();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
                ui.prevTrack();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    // ------------------------------------------------------------------
    // Azioni richieste dalla vista
    // ------------------------------------------------------------------

    public void dial(String number) {
        if (!Calls.dial(this, number)) {
            message("Chiamata", "Numero non valido: " + number);
        }
    }

    public void openBluetoothSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
            return;
        } catch (Exception ignored) {
        }
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (Exception e) {
            message("Impostazioni", "Impostazioni di sistema non disponibili");
        }
    }

    public void openAudioSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS));
            return;
        } catch (Exception ignored) {
        }
        openBluetoothSettings();
    }

    public void showDiagnostics(final String report) {
        TextView tv = new TextView(this);
        tv.setText(report);
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        tv.setPadding(28, 18, 28, 18);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle("Diagnostica Bluetooth e audio")
                .setView(sv)
                .setPositiveButton("Condividi", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        share(report);
                    }
                })
                .setNegativeButton("Chiudi", null)
                .show();
    }

    private void share(String report) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Bluetooth Auto - diagnostica");
        i.putExtra(Intent.EXTRA_TEXT, report);
        try {
            startActivity(Intent.createChooser(i, "Condividi diagnostica"));
        } catch (Exception ignored) {
        }
    }

    private void message(String title, String text) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(text)
                .setPositiveButton("OK", null)
                .show();
    }
}
