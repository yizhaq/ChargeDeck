package com.yizhaq.chargedeck;

import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.view.WindowManager;
import android.webkit.*;
import java.util.*;
import org.json.JSONObject;

/** Thin BLE bridge. All protocol and safety logic is in assets/index.html. */
public class MainActivity extends Activity {
    static final UUID SVC = u("fff0"), NOTIFY = u("fff1"), WRITE = u("fff2"), CCCD = u("2902");
    static UUID u(String s) { return UUID.fromString("0000" + s + "-0000-1000-8000-00805f9b34fb"); }

    WebView web;
    final Handler ui = new Handler(Looper.getMainLooper());
    BluetoothAdapter bt;
    BluetoothGatt gatt;
    BluetoothGattCharacteristic wr;
    boolean scanning, up, auto;
    PowerManager.WakeLock lock;
    int alerts = 100;
    int gen, tries;
    String addr;
    Runnable pending;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        BluetoothManager m = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        bt = m == null ? null : m.getAdapter();
        lock = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "chargedeck:charge");
        lock.setReferenceCounted(false);
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(20, 24, 27));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setTextZoom(100);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.addJavascriptInterface(new Bridge(), "Native");
        web.setWebViewClient(new WebViewClient());
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onDestroy() { service(false, "", ""); stopScan(); close(); web.destroy(); super.onDestroy(); }
    @Override public void onBackPressed() { moveTaskToBack(true); }

    @Override protected void onResume() { super.onResume(); emit("resume"); }

    void service(boolean on, String text, String title) {
        Intent i = new Intent(this, KeepAlive.class).putExtra("text", text).putExtra("title", title);
        try {
            if (on) { lock.acquire(12 * 3600 * 1000L); startService(i); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
            else { if (lock.isHeld()) lock.release(); stopService(i); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
        } catch (Exception e) { emit("log", "m", "service " + e); }
    }
    void askNotify() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 3);
    }
    boolean allowed() {
        if (bt == null || !bt.isEnabled() || !BluetoothAdapter.checkBluetoothAddress(addr)) return false;
        for (String p : perms()) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        return true;
    }

    void emit(final String t, final String... kv) {
        final JSONObject o = new JSONObject();
        try { o.put("t", t); for (int i = 0; i + 1 < kv.length; i += 2) o.put(kv[i], kv[i + 1]); } catch (Exception e) { return; }
        ui.post(new Runnable() { public void run() { if (!isDestroyed()) web.evaluateJavascript("onNative(" + o + ")", null); } });
    }

    String[] perms() {
        return Build.VERSION.SDK_INT >= 31
            ? new String[] {"android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_CONNECT"}
            : new String[] {"android.permission.ACCESS_FINE_LOCATION"};
    }

    /** Runs r once permission is granted and Bluetooth is on. */
    void ready(Runnable r) {
        if (bt == null) { emit("err", "m", "no_bt"); return; }
        for (String p : perms()) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
            pending = r; requestPermissions(perms(), 1); return;
        }
        if (!bt.isEnabled()) {
            pending = r; startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), 2); return;
        }
        r.run();
    }
    void resume(boolean ok, String why) {
        Runnable r = pending; pending = null;
        if (r == null) return;
        if (ok) ready(r); else emit("err", "m", why);
    }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] g) {
        if (c != 1) return;
        boolean ok = g.length > 0; for (int x : g) ok &= x == PackageManager.PERMISSION_GRANTED;
        resume(ok, "perm");
    }
    @Override protected void onActivityResult(int c, int r, Intent i) { if (c == 2) resume(r == RESULT_OK, "bt_off"); }

    final ScanCallback scan = new ScanCallback() {
        @Override public void onScanResult(int t, ScanResult r) {
            String n = r.getScanRecord() == null ? null : r.getScanRecord().getDeviceName();
            if (n == null) n = r.getDevice().getName();
            if (n != null) emit("dev", "name", n, "addr", r.getDevice().getAddress());
        }
        @Override public void onScanFailed(int e) { emit("err", "m", "scan_fail"); }
    };
    void stopScan() {
        if (!scanning) return;
        scanning = false;
        try { bt.getBluetoothLeScanner().stopScan(scan); } catch (Exception e) { }
    }
    void startScan() {
        stopScan();
        BluetoothLeScanner s = bt.getBluetoothLeScanner();
        if (s == null) { emit("err", "m", "bt_off"); return; }
        scanning = true;
        s.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scan);
        ui.postDelayed(new Runnable() { public void run() { stopScan(); } }, 30000);
    }

    void close() {
        gen++; up = false; wr = null;
        if (gatt != null) { try { gatt.disconnect(); gatt.close(); } catch (Exception e) { } gatt = null; }
    }
    void open() {
        close();
        final int my = gen;
        BluetoothDevice d = bt.getRemoteDevice(addr);
        gatt = d.connectGatt(this, false, new Cb(my), BluetoothDevice.TRANSPORT_LE);
        ui.postDelayed(new Runnable() { public void run() { if (my == gen && !up) lost("timeout"); } }, 15000);
    }
    /** Called on the UI thread when a link fails or drops. */
    void lost(String why) {
        boolean was = up;
        close();
        if (was) emit("down", "why", why);
        else if (++tries < 3) {
            emit("log", "m", "retry " + why);
            final int my = gen;
            ui.postDelayed(new Runnable() { public void run() { if (my == gen) open(); } }, 700);
        } else if (auto) emit("fail", "why", why);
        else emit("err", "m", "conn_fail");
    }

    class Cb extends BluetoothGattCallback {
        final int my; boolean started, disc;
        Cb(int g) { my = g; }
        void post(final Runnable r) { ui.post(new Runnable() { public void run() { if (my == gen) r.run(); } }); }

        @Override public void onConnectionStateChange(final BluetoothGatt g, final int st, final int ns) {
            post(new Runnable() { public void run() {
                if (ns == BluetoothProfile.STATE_CONNECTED && st == 0) {
                    if (!g.requestMtu(247)) discover(g);
                    ui.postDelayed(new Runnable() { public void run() { if (my == gen) discover(g); } }, 2000);
                } else if (ns == BluetoothProfile.STATE_DISCONNECTED || st != 0) lost("status " + st);
            } });
        }
        void discover(BluetoothGatt g) { if (!disc) { disc = true; g.discoverServices(); } }
        @Override public void onMtuChanged(final BluetoothGatt g, final int mtu, int st) {
            emit("log", "m", "mtu " + mtu);
            post(new Runnable() { public void run() { discover(g); } });
        }
        @Override public void onServicesDiscovered(final BluetoothGatt g, int st) {
            post(new Runnable() { public void run() {
                BluetoothGattService s = g.getService(SVC);
                BluetoothGattCharacteristic n = s == null ? null : s.getCharacteristic(NOTIFY);
                wr = s == null ? null : s.getCharacteristic(WRITE);
                if (n == null || wr == null) { tries = 9; lost("no service"); return; }
                boolean ack = (wr.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0;
                wr.setWriteType(ack ? BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT : BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
                g.setCharacteristicNotification(n, true);
                BluetoothGattDescriptor d = n.getDescriptor(CCCD);
                boolean sent = false;
                if (d != null) { d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE); sent = g.writeDescriptor(d); }
                emit("log", "m", "props " + n.getProperties() + "/" + wr.getProperties() + " cccd " + (d != null) + " " + sent);
                if (!sent) start();
                else ui.postDelayed(new Runnable() { public void run() { if (my == gen) start(); } }, 2000);
            } });
        }
        @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int st) {
            post(new Runnable() { public void run() { start(); } });
        }
        void start() { if (!started) { started = true; up = true; tries = 0; emit("up"); if (!auto) askNotify(); } }
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            byte[] v = c.getValue();
            if (my != gen || v == null) return;
            StringBuilder s = new StringBuilder(v.length * 2);
            for (byte b : v) s.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
            emit("rx", "d", s.toString());
        }
    }

    class Bridge {
        void on(Runnable r) { ui.post(r); }
        @JavascriptInterface public void scan() { on(new Runnable() { public void run() { ready(new Runnable() { public void run() { startScan(); } }); } }); }
        @JavascriptInterface public void stopScan() { on(new Runnable() { public void run() { MainActivity.this.stopScan(); } }); }
        @JavascriptInterface public void connect(final String a) {
            on(new Runnable() { public void run() {
                MainActivity.this.stopScan();
                if (!BluetoothAdapter.checkBluetoothAddress(a)) return;
                addr = a; tries = 0; auto = false;
                ready(new Runnable() { public void run() { open(); } });
            } });
        }
        @JavascriptInterface public void disconnect() { on(new Runnable() { public void run() { close(); } }); }
        @JavascriptInterface public void write(final String hex) {
            on(new Runnable() { public void run() {
                if (gatt == null || wr == null) return;
                byte[] b = new byte[hex.length() / 2];
                for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
                wr.setValue(b);
                if (!gatt.writeCharacteristic(wr)) emit("log", "m", "write busy");
            } });
        }
        /** Quiet reconnect: never opens a dialog, reports "fail" so the page can retry. */
        @JavascriptInterface public void reconnect(final String a) {
            on(new Runnable() { public void run() {
                addr = a; tries = 1; auto = true; close();
                if (!allowed()) { emit("fail", "why", "bluetooth off"); return; }
                try { open(); } catch (Exception e) { close(); emit("fail", "why", String.valueOf(e)); }
            } });
        }
        @JavascriptInterface public void timer(final int id, int ms) {
            ui.postDelayed(new Runnable() { public void run() { if (!isDestroyed()) web.evaluateJavascript("onNative({t:'timer',i:" + id + "})", null); } }, ms);
        }
        @JavascriptInterface public void service(final boolean on, final String text, final String title) {
            on(new Runnable() { public void run() { MainActivity.this.service(on, text, title); } });
        }
        @JavascriptInterface public void notify(final String text) {
            on(new Runnable() { public void run() { KeepAlive.alert(MainActivity.this, ++alerts, text); } });
        }
        @JavascriptInterface public void share(final String t) {
            on(new Runnable() { public void run() {
                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "service: " + KeepAlive.state + ", android " + Build.VERSION.SDK_INT + "\n" + t), "Log"));
            } });
        }
    }
}
