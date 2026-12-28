package com.clipforge.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.*;
import org.json.JSONObject;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Owner-only foreground download. No installer is launched from a background service. */
public final class UpdateDownloadService extends Service {
    static final String PENDING = "update_pending_v2", READY = "update_ready_v2";
    static final String START = "com.clipforge.mobile.UPDATE_START", CANCEL = "com.clipforge.mobile.UPDATE_CANCEL";
    private static final String CHANNEL = "cf_apk_update_v2";
    private static final int NOTIFY = 6411;
    static volatile boolean active;
    private static volatile boolean cancelRequested;
    private static volatile UpdateDownloadService instance;
    static volatile Snapshot snapshot = new Snapshot("Ожидание", 0, 0, 0, 0, "");
    static final class Snapshot {
        final String phase, detail;
        final long bytes, total, speed;
        final int streams;
        Snapshot(String phase, long bytes, long total, long speed, int streams, String detail) {
            this.phase = phase; this.bytes = bytes; this.total = total; this.speed = speed; this.streams = streams; this.detail = detail;
        }
        int percent() { return total > 0 ? (int)Math.min(100, bytes * 100 / total) : 0; }
        String description() {
            String result = CfLanguage.tr(phase);
            if (total > 0) result += " · " + mb(bytes) + " / " + mb(total) + " MB";
            if (speed > 0 && "Скачивание".equals(phase)) {
                double seconds = (double)Math.max(0, total - bytes) / speed;
                long remaining = (long)Math.ceil(seconds);
                String rate = speed >= 1048576L ? String.format(Locale.ROOT,"%.1f MiB/s",speed/1048576.0) : (speed/1024)+" KiB/s";
                result += " · " + rate + String.format(Locale.ROOT, " · %02d:%02d:%02d",
                    remaining / 3600, remaining / 60 % 60, remaining % 60);
            }
            if (streams > 1 && "Скачивание".equals(phase)) result += " · " + streams + " " + CfLanguage.tr("потока");
            if (!detail.isEmpty()) result += "\n" + CfLanguage.tr(detail);
            return result;
        }
        private static String mb(long n) { return String.format(Locale.ROOT, "%.1f", n / 1048576.0); }
    }
    static final class Asset {
        final String version, url, digest;
        final long size;
        Asset(JSONObject json) throws Exception {
            version = json.getString("version");
            url = json.getString("url");
            digest = json.getString("digest");
            size = json.getLong("size");
            if (!"ClipForge.apk".equals(json.getString("name")) || !version.matches("v?[0-9]+(?:\\.[0-9]+){1,3}")
                || !ApkTransfer.isAssetUrl(url) || !digest.matches("(?i)sha256:[0-9a-f]{64}") || size <= 0 || size > ApkTransfer.LIMIT)
                throw new ApkTransfer.InvalidData("Некорректные данные релиза APK");
        }
    }
    static boolean allowed(Context c) { return "com.clipforge.mobile.client".equals(c.getPackageName()); }
    static JSONObject pending(Context c) {
        try { return new JSONObject(c.getSharedPreferences("settings", MODE_PRIVATE).getString(PENDING, "")); }
        catch (Exception e) { return null; }
    }
    static void cleanupStale(Context c) {
        if (active) return;
        SharedPreferences p = c.getSharedPreferences("settings", MODE_PRIVATE);
        try {
            String installed = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            JSONObject pending = pending(c);
            if (pending != null && Updater.compare(pending.getString("version"), installed) <= 0)
                p.edit().remove(PENDING).apply();
            String saved = p.getString(READY, "");
            if (!saved.isEmpty()) {
                File apk = new File(c.getCacheDir(), "update.apk");
                if (!apk.isFile() || Updater.compare(new JSONObject(saved).getString("version"), installed) <= 0) {
                    apk.delete(); p.edit().remove(READY).apply();
                }
            }
        } catch (Exception ignored) {}
    }
    static boolean ready(Context c) {
        return new File(c.getCacheDir(), "update.apk").isFile() &&
            !c.getSharedPreferences("settings", MODE_PRIVATE).getString(READY, "").isEmpty();
    }
    static synchronized void begin(Context context, JSONObject json) throws Exception {
        if (!allowed(context)) throw new ApkTransfer.InvalidData("Обновление доступно только в CLIENT");
        if (active) throw new ApkTransfer.InvalidData("Загрузка уже выполняется");
        if (json == null) throw new ApkTransfer.InvalidData("Сначала проверьте наличие обновления");
        Asset asset = new Asset(json);
        String installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        if (Updater.compare(asset.version, installed) <= 0) throw new ApkTransfer.InvalidData("Установлена актуальная версия");
        if (!context.getSharedPreferences("settings", MODE_PRIVATE).edit().putString(PENDING, json.toString()).commit())
            throw new ApkTransfer.InvalidData("Не удалось сохранить задачу обновления");
        cancelRequested = false;
        active = true;
        snapshot = new Snapshot("Подготовка", 0, asset.size, 0, 0, "");
        try { context.startForegroundService(new Intent(context, UpdateDownloadService.class).setAction(START)); }
        catch (RuntimeException e) {
            active = false;
            snapshot = new Snapshot("Ошибка", 0, asset.size, 0, 0, "Не удалось запустить фоновую загрузку");
            throw new ApkTransfer.InvalidData("Не удалось запустить фоновую загрузку");
        }
    }
    static void requestCancel() {
        if (!active) return;
        cancelRequested = true;
        UpdateDownloadService service = instance;
        if (service != null) service.cancel();
    }
    private final Handler handler = new Handler(Looper.getMainLooper());
    private NotificationManager notifications;
    private volatile Thread worker;
    private volatile ApkTransfer.Control control;
    private volatile Snapshot raw = snapshot;
    private Snapshot last;
    private long lastAt, recentSpeed;
    private boolean stopping;
    private int startId;
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (worker == null || stopping) return;
            sample();
            try { notifications.notify(NOTIFY, notice(snapshot, true)); } catch (RuntimeException ignored) {}
            handler.postDelayed(this, 1000);
        }
    };
    @Override public void onCreate() {
        super.onCreate();
        CfLanguage.init(this);
        notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(CHANNEL, "ClipForge · обновления", NotificationManager.IMPORTANCE_LOW));
        instance = this;
    }
    private PendingIntent open() {
        Intent intent = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("cf_open_update", true);
        return PendingIntent.getActivity(this, 6412, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private Notification notice(Snapshot state, boolean ongoing) {
        Notification.Builder builder = new Notification.Builder(this, CHANNEL)
            .setSmallIcon(ongoing ? android.R.drawable.stat_sys_download : android.R.drawable.stat_sys_download_done)
            .setContentTitle(CfLanguage.tr("ClipForge · обновление")).setContentText(state.description())
            .setStyle(new Notification.BigTextStyle().bigText(state.description()))
            .setOnlyAlertOnce(true).setContentIntent(open()).setOngoing(ongoing).setAutoCancel(!ongoing);
        if (ongoing) {
            builder.setProgress(100, state.percent(), state.total <= 0 || "Подготовка".equals(state.phase));
            Intent intent = new Intent(this, UpdateDownloadService.class).setAction(CANCEL);
            PendingIntent cancel = PendingIntent.getService(this, 6413, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            builder.addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, CfLanguage.tr("Отменить"), cancel).build());
        }
        return builder.build();
    }
    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent != null && CANCEL.equals(intent.getAction())) {
            startId = id;
            cancel();
            if (worker == null) stopSelf(id);
            return START_NOT_STICKY;
        }
        startId = id;
        if (worker != null) return START_NOT_STICKY;
        active = true;
        stopping = false;
        raw = snapshot;
        last = raw; lastAt = SystemClock.elapsedRealtime(); recentSpeed = 0;
        try { startForeground(NOTIFY, notice(raw, true)); }
        catch (RuntimeException e) {
            finish("Ошибка", "Не удалось запустить фоновую загрузку");
            return START_NOT_STICKY;
        }
        if (cancelRequested) {
            finish("Приостановлено","Нажмите «Продолжить загрузку»");
            return START_NOT_STICKY;
        }
        final ApkTransfer.Control job = new ApkTransfer.Control();
        control = job;
        worker = new Thread(() -> perform(job), "cf-apk-update");
        worker.start();
        handler.postDelayed(ticker, 300);
        return START_NOT_STICKY;
    }
    private void sample() {
        Snapshot s = raw;
        long now = SystemClock.elapsedRealtime(), elapsed = Math.max(1, now - lastAt);
        if ("Скачивание".equals(s.phase) && last != null && "Скачивание".equals(last.phase) && s.bytes >= last.bytes) {
            long instant = (s.bytes - last.bytes) * 1000 / elapsed;
            recentSpeed = instant == 0 ? 0 : (recentSpeed == 0 ? instant : (recentSpeed * 2 + instant * 3) / 5);
        } else recentSpeed = 0;
        last = s; lastAt = now;
        snapshot = new Snapshot(s.phase, s.bytes, s.total, recentSpeed, s.streams, s.detail);
    }
    private void report(String phase, long bytes, long total, int streams) {
        // Read the aggregate in the worker. Only the main-thread timer redraws UI/notification.
        synchronized (this) {
            if (control != null && control.cancelled.get()) return;
            Snapshot previous = raw;
            if ("Скачивание".equals(phase) && "Скачивание".equals(previous.phase) && streams > 1)
                bytes = Math.max(bytes, previous.bytes);
            raw = new Snapshot(phase, bytes, total, 0, streams, "");
        }
    }
    private void cancel() {
        cancelRequested = true;
        ApkTransfer.Control job = control;
        if (job != null) {
            job.cancel();
            raw = new Snapshot("Отмена", raw.bytes, raw.total, 0, raw.streams, "");
            snapshot = raw;
        }
    }
    private void perform(ApkTransfer.Control job) {
        PowerManager.WakeLock wake = null;
        ApkTransfer transfer = null;
        File candidate = new File(getCacheDir(), "update-v2-verified.apk");
        String phase = "Ошибка", detail = "";
        try {
            if (!allowed(this)) throw new ApkTransfer.InvalidData("Обновление доступно только в CLIENT");
            JSONObject json = pending(this);
            if (json == null) throw new ApkTransfer.InvalidData("Задача обновления не найдена");
            Asset asset = new Asset(json);
            if (Updater.compare(asset.version, getPackageManager().getPackageInfo(getPackageName(), 0).versionName) <= 0)
                throw new ApkTransfer.InvalidData("Установлена актуальная версия");
            String token = getSharedPreferences("settings", MODE_PRIVATE).getString("update_token", "");
            PowerManager pm = getSystemService(PowerManager.class);
            if (pm != null) {
                wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ClipForge:APKUpdate");
                wake.acquire(6L * 60 * 60 * 1000);
            }
            transfer = new ApkTransfer((range, ctl) -> ApkTransfer.github(asset.url, "application/octet-stream", range, token, ctl),
                job, this::report, asset.size, asset.digest, new File(getFilesDir(), "apk-update-v2"), candidate);
            File verified = transfer.run();
            report("Проверка подписи", asset.size, asset.size, 0);
            try { verifyPackage(this, verified); }
            catch (Exception e) { transfer.clearParts(); throw e; }
            job.check();
            File out = new File(getCacheDir(), "update.apk");
            try { Files.move(verified.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(verified.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING); }
            if (!getSharedPreferences("settings", MODE_PRIVATE).edit().putString(READY, json.toString()).remove(PENDING).commit()) {
                out.delete();
                throw new ApkTransfer.InvalidData("Не удалось сохранить проверенное обновление");
            }
            transfer.clearParts();
            phase = "Готово к установке"; detail = "Откройте ClipForge и установите обновление";
        } catch (Exception e) {
            if (job.cancelled.get()) { phase = "Приостановлено"; detail = "Нажмите «Продолжить загрузку»"; }
            else { detail = ApkTransfer.safeError(e); }
        } finally {
            candidate.delete();
            job.disconnectAll();
            if (wake != null && wake.isHeld()) wake.release();
            String finalPhase = phase, finalDetail = detail;
            handler.post(() -> finish(finalPhase, finalDetail));
        }
    }
    static void verifyPackage(Context c, File file) throws Exception {
        PackageManager pm = c.getPackageManager();
        PackageInfo next = pm.getPackageArchiveInfo(file.getAbsolutePath(), PackageManager.GET_SIGNATURES);
        PackageInfo cur = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
        if (!file.isFile() || next == null || !cur.packageName.equals(next.packageName)
            || versionCode(next) <= versionCode(cur) || next.signatures == null || next.signatures.length == 0
            || cur.signatures == null || !Arrays.equals(cur.signatures, next.signatures))
            throw new ApkTransfer.InvalidData("APK несовместим: версия, пакет или подпись не совпадают");
    }
    private static long versionCode(PackageInfo p) { return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode; }
    private void finish(String phase, String detail) {
        handler.removeCallbacks(ticker);
        stopping = true;
        Snapshot s = raw;
        snapshot = new Snapshot(phase, s.bytes, s.total, 0, s.streams, detail);
        worker = null; control = null;
        active = false;
        cancelRequested = false;
        stopForeground(STOP_FOREGROUND_REMOVE);
        try { notifications.notify(NOTIFY, notice(snapshot, false)); } catch (RuntimeException ignored) {}
        stopSelf(startId);
    }
    @Override public void onTimeout(int id, int type) {
        cancel();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf(id);
    }
    @Override public void onDestroy() {
        handler.removeCallbacks(ticker);
        if (worker != null) cancel();
        if (instance == this) instance = null;
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
