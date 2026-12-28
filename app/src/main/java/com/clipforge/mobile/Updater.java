package com.clipforge.mobile;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import android.view.View;
import android.content.res.ColorStateList;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/** Replaces the original single-connection updater, preserving the private repo and token. */
final class Updater {
    final MainActivity a;
    final SharedPreferences p;
    private static final AtomicBoolean checking = new AtomicBoolean(), installing = new AtomicBoolean();
    Updater(MainActivity activity) { a = activity; p = a.prefs; }
    private void ui(Runnable r) { a.runOnUiThread(() -> { if (!a.isFinishing() && !a.isDestroyed()) r.run(); }); }
    String version() {
        try { return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName; }
        catch (Exception e) { return "6.5.2"; }
    }
    static int compare(String x, String y) {
        String[] one = x.replaceFirst("^[vV]", "").split("\\."), two = y.replaceFirst("^[vV]", "").split("\\.");
        if (!x.matches("[vV]?[0-9]+(?:\\.[0-9]+){1,3}") || !y.matches("[vV]?[0-9]+(?:\\.[0-9]+){1,3}"))
            throw new IllegalArgumentException("Некорректная версия релиза");
        for (int i = 0; i < Math.max(one.length, two.length); i++) {
            int n = i < one.length ? Integer.parseInt(one[i]) : 0, m = i < two.length ? Integer.parseInt(two[i]) : 0;
            if (n != m) return Integer.compare(n, m);
        }
        return 0;
    }
    private Button action(LinearLayout l, String name, Runnable task) {
        return LocalUi.button(a,l,name,LocalUi.SECONDARY,task);
    }
    private Button primary(LinearLayout l,String name,Runnable task){
        return LocalUi.button(a,l,name,LocalUi.PRIMARY,task);
    }
    void settings() {
        if (!UpdateDownloadService.allowed(a)) return;
        UpdateDownloadService.cleanupStale(a);
        LinearLayout page = a.settingsPage("Обновление приложения");
        LinearLayout card = a.column(); a.pad(card, 14); card.setBackground(a.bg(a.tone(1),16)); a.add(page, card, 14);
        a.add(card, a.label("Установлена версия " + version(), 16, a.tone(3)), 10);
        TextView state = a.label("", 15, "#f0effa"); a.add(card, state, 8);
        ProgressBar bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100); bar.setProgressTintList(ColorStateList.valueOf(a.color(a.tone(3)))); a.add(card, bar, 12);
        Button cancel = action(card, "Отменить", UpdateDownloadService::requestCancel);
        Button resume = action(card, "Продолжить загрузку", () -> start(UpdateDownloadService.pending(a)));
        Button checkButton = primary(card, "Проверить обновление", () -> check(true));
        Button install = primary(card, "Установить обновление", this::installVerified);
        install.setEnabled(false);install.setAlpha(.65f);
        cancel.setVisibility(View.GONE);resume.setVisibility(View.GONE);
        CheckBox auto = new CheckBox(a); auto.setText(CfLanguage.tr("Проверять при запуске")); auto.setTextColor(a.color("#f0effa"));
        auto.setChecked(p.getBoolean("update_auto", true)); page.addView(auto);
        auto.setOnCheckedChangeListener((v,c) -> p.edit().putBoolean("update_auto",c).apply());
        p.edit().remove("update_token").apply();
        a.add(page, a.label("Загрузку можно свернуть. При обрыве сети продолжение использует сохранённые части, если сервер поддерживает диапазоны.", 13, "#9699ad"), 12);
        final Handler h = new Handler(Looper.getMainLooper());
        Runnable poll = new Runnable() {
            @Override public void run() {
                if (a.isFinishing() || a.isDestroyed() || !page.isAttachedToWindow()) return;
                boolean running = UpdateDownloadService.active;
                boolean validReady = UpdateDownloadService.ready(a);
                JSONObject pending = UpdateDownloadService.pending(a);
                boolean canResume = pending != null && !validReady;
                if (pending != null) {
                    try { canResume = canResume && compare(pending.getString("version"), version()) > 0; }
                    catch (Exception ignored) { canResume = false; }
                }
                if (validReady) {
                    try {
                        JSONObject ready = new JSONObject(p.getString(UpdateDownloadService.READY,""));
                        validReady = compare(ready.getString("version"), version()) > 0;
                    } catch (Exception ignored) { validReady = false; }
                }
                UpdateDownloadService.Snapshot s = UpdateDownloadService.snapshot;
                if(installing.get())state.setText(CfLanguage.tr("Проверка APK перед установкой…"));
                else if(checking.get())state.setText(CfLanguage.tr("Проверка обновления…"));
                else if (!running && s.phase.equals("Ожидание")) {
                    state.setText(CfLanguage.tr(validReady ? "Готово к установке" : (canResume ? "Есть незавершённая загрузка" : "Ожидание")));
                } else state.setText(s.description());
                bar.setIndeterminate(running && s.total <= 0);
                bar.setProgress(validReady && !running ? 100 : s.percent());
                cancel.setVisibility(running ? View.VISIBLE : View.GONE);
                resume.setVisibility(!running && canResume ? View.VISIBLE : View.GONE);
                install.setVisibility(View.VISIBLE);
                boolean installReady=!running&&validReady&&!installing.get()&&!checking.get();
                install.setEnabled(installReady);install.setAlpha(installReady?1f:.65f);
                install.setText(CfLanguage.tr(validReady?"Установить обновление":"Установить после загрузки"));
                boolean checkReady=!running&&!checking.get()&&!installing.get();
                checkButton.setEnabled(checkReady);checkButton.setAlpha(checkReady?1f:.65f);
                h.postDelayed(this, 700);
            }
        };
        page.post(poll);
    }
    void check(boolean manual) {
        if (!UpdateDownloadService.allowed(a)) return;
        UpdateDownloadService.cleanupStale(a);
        if (!manual && (UpdateDownloadService.active || UpdateDownloadService.pending(a) != null || UpdateDownloadService.ready(a))) return;
        if (UpdateDownloadService.active) { if (manual) a.toast("Загрузка уже выполняется"); return; }
        if (!checking.compareAndSet(false,true)) { if (manual) a.toast("Проверка уже выполняется"); return; }
        if (manual) a.toast("Проверка обновления…");
        new Thread(() -> {
            ApkTransfer.Control control = new ApkTransfer.Control();
            try {
                HttpURLConnection c = ApkTransfer.github(ApkTransfer.API, "application/vnd.github+json", null, p.getString("update_token",""), control);
                JSONObject j;
                try {
                    int code = c.getResponseCode();
                    if (code != 200) throw new ApkTransfer.InvalidData("GitHub HTTP " + code + ". Проверьте доступ и наличие релиза");
                    try (InputStream in = c.getInputStream(); ByteArrayOutputStream b = new ByteArrayOutputStream()) {
                        byte[] buf = new byte[8192]; int n;
                        while ((n = in.read(buf)) != -1) {
                            if (b.size() + n > 2000000) throw new ApkTransfer.InvalidData("Ответ GitHub слишком большой");
                            b.write(buf,0,n);
                        }
                        j = new JSONObject(b.toString("UTF-8"));
                    }
                } finally { control.close(c); }
                String v = j.getString("tag_name");
                if (compare(v, version()) <= 0) {
                    if (manual) ui(() -> a.toast("Установлена актуальная версия"));
                    return;
                }
                JSONArray assets = j.getJSONArray("assets");
                JSONObject apk = null;
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject q = assets.getJSONObject(i);
                    if ("ClipForge.apk".equals(q.optString("name"))) { apk = q; break; }
                }
                if (apk == null) throw new ApkTransfer.InvalidData("APK отсутствует в релизе");
                JSONObject asset = new JSONObject().put("version",v).put("name","ClipForge.apk").put("url",apk.getString("url"))
                    .put("size",apk.getLong("size")).put("digest",apk.optString("digest",""));
                new UpdateDownloadService.Asset(asset);
                if (UpdateDownloadService.ready(a)) {
                    try {
                        JSONObject ready = new JSONObject(p.getString(UpdateDownloadService.READY,""));
                        if (compare(ready.getString("version"),v)==0 && ready.getString("digest").equalsIgnoreCase(asset.getString("digest"))) {
                            ui(() -> { if(manual) a.toast("Готово к установке"); settings(); });
                            return;
                        }
                    } catch (Exception ignored) {}
                }
                ui(() -> {
                    if (UpdateDownloadService.active) return;
                    String notes = j.optString("body","");
                    if (notes.length() > 2000) notes = notes.substring(0,2000) + "…";
                    new AlertDialog.Builder(a).setTitle(CfLanguage.tr("Доступно обновление:") + " " + v)
                        .setMessage(String.format(Locale.ROOT,"%s: %s\nClipForge.apk · %.1f MB\n\n%s", CfLanguage.tr("Установлена версия"),version(),asset.optLong("size")/1048576.0, notes))
                        .setNegativeButton(CfLanguage.tr("Позже"),null)
                        .setPositiveButton(CfLanguage.tr("Скачать"),(d,w) -> start(asset)).show();
                });
            } catch (Exception e) { if (manual) ui(() -> a.toast(ApkTransfer.safeError(e))); }
            finally { control.disconnectAll(); checking.set(false); }
        }, "cf-update-check").start();
    }
    private void start(JSONObject asset) {
        try {
            UpdateDownloadService.begin(a,asset);
            settings();
            // FGS works without permission, but its tray progress benefits from it.
            if (Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                && !p.getBoolean("update_notification_asked",false)) {
                p.edit().putBoolean("update_notification_asked",true).apply();
                a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 6414);
            }
        } catch (Exception e) { a.toast(ApkTransfer.safeError(e)); }
    }
    private void installVerified() {
        if (UpdateDownloadService.active || !installing.compareAndSet(false,true)) return;
        new Thread(() -> {
            try {
                File file = new File(a.getCacheDir(),"update.apk");
                JSONObject data = new JSONObject(p.getString(UpdateDownloadService.READY,""));
                UpdateDownloadService.Asset asset = new UpdateDownloadService.Asset(data);
                if (file.length() != asset.size || !asset.digest.equalsIgnoreCase("sha256:"+ApkTransfer.sha256(file,new ApkTransfer.Control())))
                    throw new ApkTransfer.InvalidData("Контрольная сумма APK не совпадает");
                UpdateDownloadService.verifyPackage(a,file);
                ui(this::install);
            } catch (Exception e) { ui(() -> a.toast(ApkTransfer.safeError(e))); }
            finally { installing.set(false); }
        },"cf-apk-install-check").start();
    }
    void install() {
        if (!a.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(a).setMessage(CfLanguage.tr("Разрешите установку из ClipForge, затем нажмите «Установить скачанное обновление»."))
                .setPositiveButton(CfLanguage.tr("Разрешить"),(d,w) -> a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName()))))
                .setNegativeButton(CfLanguage.tr("Позже"),null).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(Uri.parse("content://"+a.getPackageName()+".updates/update.apk"), "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { a.startActivity(intent); } catch (Exception e) { a.toast("Не удалось открыть установщик APK"); }
    }
}
