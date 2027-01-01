package com.yizhaq.chargedeck;

import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.nfc.*;
import android.nfc.tech.*;
import android.os.*;
import android.view.WindowManager;
import android.webkit.*;
import java.io.*;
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
    static final String MIME = "application/vnd.chargedeck";
    NfcAdapter nfc;
    volatile String tagged = "", tagOut;
    String fileOut;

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
        nfc = NfcAdapter.getDefaultAdapter(this);
        if (b == null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) fromIntent(getIntent());
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onDestroy() { service(false, "", ""); stopScan(); close(); web.destroy(); super.onDestroy(); }
    /** An open window takes one step back or closes; only with nothing open does the app go to the background. */
    @Override public void onBackPressed() {
        web.evaluateJavascript("!!(window.onBack&&onBack())", new ValueCallback<String>() { public void onReceiveValue(String v) { if (!"true".equals(v) && !isDestroyed()) moveTaskToBack(true); } });
    }

    @Override protected void onResume() {
        super.onResume(); emit("resume");
        // while the app is open it reads and writes tags itself, so no other app pops up
        if (nfc != null) try { nfc.enableReaderMode(this, new NfcAdapter.ReaderCallback() { public void onTagDiscovered(Tag t) { onTag(t); } },
            NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V, null); } catch (Exception e) { emit("log", "m", "nfc " + e); }
    }
    @Override protected void onPause() {
        if (nfc != null) try { nfc.disableReaderMode(this); } catch (Exception e) { }
        super.onPause();
    }

    /* ---- battery tags: a tag holds one small record that names the battery; the history stays in the phone ---- */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); fromIntent(i); }
    void fromIntent(Intent i) {
        if (i == null || !NfcAdapter.ACTION_NDEF_DISCOVERED.equals(i.getAction())) return;
        Parcelable[] m = i.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES);
        if (m != null && m.length > 0) read((NdefMessage) m[0]);
    }
    boolean read(NdefMessage m) {
        if (m == null) return false;
        for (NdefRecord r : m.getRecords()) if (MIME.equals(r.toMimeType())) {
            try { tagged = new String(r.getPayload(), "UTF-8"); } catch (UnsupportedEncodingException e) { return false; }
            emit("nfc"); return true;
        }
        return false;
    }
    /** Never a Mifare Classic: that is what door and hotel cards are, and formatting one could ruin it. */
    static NdefFormatable blank(Tag t) { return MifareClassic.get(t) != null ? null : NdefFormatable.get(t); }
    /** Binder thread. */
    void onTag(Tag t) {
        String out = tagOut;
        Ndef n = Ndef.get(t);
        if (out == null) {
            NdefMessage m = n == null ? null : n.getCachedNdefMessage();
            if (read(m)) return;
            // not one of ours: offer to make it one, but only if it can be written
            boolean other = false;
            if (m != null) for (NdefRecord r : m.getRecords()) other |= r.getTnf() != NdefRecord.TNF_EMPTY;
            if (n != null ? n.isWritable() : blank(t) != null) emit("nfcnew", "x", other ? "1" : "0");
            return;
        }
        String res = "fail";
        try {
            NdefMessage m = new NdefMessage(NdefRecord.createMime(MIME, out.getBytes("UTF-8")));
            if (n != null) {
                n.connect();
                try {
                    if (!n.isWritable()) res = "ro";
                    else if (n.getMaxSize() < m.toByteArray().length) res = "small";
                    else {
                        n.writeNdefMessage(m);
                        NdefMessage back = n.getNdefMessage();
                        res = back != null && Arrays.equals(back.toByteArray(), m.toByteArray()) ? "ok" : "fail";
                    }
                } finally { n.close(); }
            } else {
                NdefFormatable f = blank(t);
                if (f == null) res = "ro"; else { f.connect(); try { f.format(m); res = "ok"; } finally { f.close(); } }
            }
        } catch (Exception e) { emit("log", "m", "tag " + e); }
        if (res.equals("ok") && out.equals(tagOut)) tagOut = null;
        emit("nfcw", "r", res);
    }

    void openFile(int code, String type, String name) {
        Intent i = new Intent(code == 4 ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type);
        if (name != null) i.putExtra(Intent.EXTRA_TITLE, name);
        try { startActivityForResult(i, code); } catch (Exception e) { emit("file", "r", "fail"); }
    }
    void onFile(int code, Uri u) {
        try {
            if (code == 4) {
                OutputStream o = getContentResolver().openOutputStream(u, "wt");
                try { o.write(fileOut.getBytes("UTF-8")); } finally { o.close(); }
                emit("file", "r", "saved");
            } else {
                InputStream in = getContentResolver().openInputStream(u);
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                try { byte[] x = new byte[65536]; int n; while ((n = in.read(x)) > 0) { b.write(x, 0, n); if (b.size() > 20000000) throw new IOException("too big"); } } finally { in.close(); }
                emit("file", "r", "loaded", "d", b.toString("UTF-8"));
            }
        } catch (Exception e) { emit("log", "m", "file " + e); emit("file", "r", "fail"); }
        fileOut = null;
    }

    void service(boolean on, String text, String title) {
        Updater.charging = on;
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
    @Override protected void onActivityResult(int c, int r, Intent i) {
        if (c == 2) resume(r == RESULT_OK, "bt_off");
        else if ((c == 4 || c == 5) && r == RESULT_OK && i != null && i.getData() != null) onFile(c, i.getData());
    }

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

    /** Android takes one write at a time and refuses the next until the charger has confirmed it. The answer can arrive before that
     *  confirmation, so a command sent right after an answer used to get lost. Commands wait here for their turn, for a second at most. */
    final LinkedList<byte[]> out = new LinkedList<byte[]>();
    boolean writing; int writeNo, refused;
    void pump(final int my) {
        if (my != gen || writing || gatt == null || wr == null || out.isEmpty()) return;
        wr.setValue(out.peek());
        boolean ok = false; try { ok = gatt.writeCharacteristic(wr); } catch (Exception e) { }
        if (ok) {
            out.poll(); refused = 0; writing = true; final int no = ++writeNo;
            ui.postDelayed(new Runnable() { public void run() { if (no == writeNo) wrote(my); } }, 600);
        } else {
            if (++refused > 20) { refused = 0; out.poll(); emit("log", "m", "write dropped"); }
            else if (refused == 1) emit("log", "m", "write busy, waiting");
            ui.postDelayed(new Runnable() { public void run() { pump(my); } }, 40);
        }
    }
    void wrote(int my) { if (my != gen) return; writing = false; writeNo++; pump(my); }
    void close() {
        gen++; up = false; wr = null; out.clear(); writing = false; writeNo++; refused = 0;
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
        @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int st) {
            post(new Runnable() { public void run() { wrote(my); } });
        }
        void start() { if (!started) { started = true; up = true; tries = 0; emit("up"); if (!auto) askNotify(); rssi(); } }
        /** Signal strength, for the connection diary. Asks the phone's own radio, nothing is sent to the charger. */
        void rssi() { if (my != gen || !up || gatt == null) return; try { gatt.readRemoteRssi(); } catch (Exception e) { } ui.postDelayed(new Runnable() { public void run() { rssi(); } }, 5000); }
        @Override public void onReadRemoteRssi(BluetoothGatt g, int v, int st) { if (my == gen && st == 0) emit("rssi", "v", String.valueOf(v)); }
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
                out.add(b); pump(gen);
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
        /** Batteries and history live in small files: browser storage reaches the disk late and can be lost when the app is killed. */
        @JavascriptInterface public synchronized boolean put(String key, String text) {
            if (!key.matches("[a-z]{1,12}")) return false;
            File f = new File(getFilesDir(), key + ".json"), tmp = new File(getFilesDir(), key + ".tmp");
            try {
                FileOutputStream o = new FileOutputStream(tmp);
                try { o.write(text.getBytes("UTF-8")); o.getFD().sync(); } finally { o.close(); }
                return tmp.renameTo(f);
            } catch (IOException e) { emit("log", "m", "put " + e); return false; }
        }
        @JavascriptInterface public synchronized String get(String key) {
            if (!key.matches("[a-z]{1,12}")) return "";
            File f = new File(getFilesDir(), key + ".json");
            if (!f.exists()) return "";
            try {
                byte[] b = new byte[(int) f.length()];
                DataInputStream in = new DataInputStream(new FileInputStream(f));
                try { in.readFully(b); } finally { in.close(); }
                return new String(b, "UTF-8");
            } catch (IOException e) { emit("log", "m", "get " + e); return ""; }
        }
        /** The battery record of the last tag, once. */
        @JavascriptInterface public String tagged() { String x = tagged; tagged = ""; return x; }
        @JavascriptInterface public String nfc() { return nfc == null ? "no" : nfc.isEnabled() ? "on" : "off"; }
        /** The next tag held to the phone gets this record; empty cancels. */
        @JavascriptInterface public void tagWrite(String x) { tagOut = x.isEmpty() ? null : x; }
        @JavascriptInterface public void save(final String name, final String type, final String text) { on(new Runnable() { public void run() { fileOut = text; openFile(4, type, name); } }); }
        @JavascriptInterface public void load() { on(new Runnable() { public void run() { openFile(5, "*/*", null); } }); }
        @JavascriptInterface public void updateCheck() { Updater.check(MainActivity.this); }
        /** done = the text of the notification that brings the user back after the app was replaced. */
        @JavascriptInterface public void update(String done) { Updater.install(MainActivity.this, done); }
        @JavascriptInterface public boolean updateAllowed() { return Updater.allowed(MainActivity.this); }
        @JavascriptInterface public void updateAllow() { on(new Runnable() { public void run() { Updater.allow(MainActivity.this); } }); }
        @JavascriptInterface public void share(final String t) {
            on(new Runnable() { public void run() {
                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "service: " + KeepAlive.state + ", android " + Build.VERSION.SDK_INT + "\n" + t), "Log"));
            } });
        }
    }
}
