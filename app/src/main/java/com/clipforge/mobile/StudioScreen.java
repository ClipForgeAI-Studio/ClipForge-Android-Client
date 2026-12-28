package com.clipforge.mobile;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.*;
import android.widget.*;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/** The actual editor served by the paired PC; keeps its projects separate from the main-page WebView. */
final class StudioScreen {
    static final int FILE_REQUEST = 31;
    private final MainActivity host;
    private WebView view;
    private TextView status;
    private LinearLayout root;
    private ValueCallback<Uri[]> chooser;
    private String origin = "";
    private String mobileJs = "";
    private boolean open, loaded;
    private boolean loadFailed;
    private int generation;

    StudioScreen(MainActivity host) { this.host = host; }
    boolean isOpen() { return open; }

    private String readAsset() {
        if (!mobileJs.isEmpty()) return mobileJs;
        try (InputStream in = host.getAssets().open("cf-studio-mobile.js");
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] bytes = new byte[8192]; int n;
            while ((n = in.read(bytes)) != -1) out.write(bytes, 0, n);
            mobileJs = new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) { host.toast("Не удалось загрузить мобильную разметку: " + e.getMessage()); }
        return mobileJs;
    }
    private JSONObject theme() {
        JSONObject cfg = new JSONObject();
        try {
            cfg.put("lang",CfLanguage.code());cfg.put("bg", host.tone(0)); cfg.put("panel", host.tone(1));
            cfg.put("edge", host.tone(2)); cfg.put("accent", host.tone(3));
        } catch (Exception ignored) {}
        return cfg;
    }
    void adaptMain(WebView web) {
        if (web == null || !host.same(web.getUrl())) return;
        String code = readAsset();
        if (!code.isEmpty()) web.evaluateJavascript(code + "\nwindow.cfAndroidMainInit(" + theme() + ");", null);
    }

    void show() {
        String next;
        try { next = host.validated(host.prefs.getString("url", "")); }
        catch (Exception e) { host.toast(e.getMessage()); host.settings(); return; }
        if (view != null && !next.equals(origin)) destroy();
        origin = next;
        host.selectionGeneration++;
        host.suspendMainPreview();
        host.toolOpen = false;
        open = true;
        root = host.column();
        root.setBackgroundColor(host.color(host.tone(0)));

        LinearLayout bar = new LinearLayout(host);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(host.dp(8), host.dp(4), host.dp(8), host.dp(4));
        bar.setBackgroundColor(host.color(host.tone(1)));
        TextView back = action("‹", "Главная");
        back.setOnClickListener(v -> back());
        bar.addView(back, new LinearLayout.LayoutParams(host.dp(44), host.dp(44)));
        LinearLayout titleBox = host.column();
        TextView title = host.label("ClipForge Studio", 17, "#f0effa");
        title.setTypeface(null, 1);
        titleBox.addView(title);
        TextView desc = host.label("Видеоредактор на ПК", 11, "#9699ad");
        titleBox.addView(desc);
        bar.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1));
        TextView reload = action("↻", "Обновить видеоредактор");
        reload.setOnClickListener(v -> {if(!loaded){load();return;}new AlertDialog.Builder(host)
                .setTitle(CfLanguage.tr("Обновить редактор?"))
                .setMessage(CfLanguage.tr("Текущий проект будет восстановлен из автосохранения, если оно успело завершиться."))
                .setPositiveButton(CfLanguage.tr("Обновить"), (d, w) -> load())
                .setNegativeButton(CfLanguage.tr("Отмена"), null).show();});
        bar.addView(reload, new LinearLayout.LayoutParams(host.dp(44), host.dp(44)));
        root.addView(bar);
        status = host.label("Подключение к видеоредактору…", 13, host.tone(3));
        status.setGravity(Gravity.CENTER);
        status.setPadding(host.dp(10), host.dp(12), host.dp(10), host.dp(12));
        root.addView(status);
        if (view == null) makeWebView();
        if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
        root.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));
        host.setContentView(root);
        host.getWindow().setStatusBarColor(host.color(host.tone(0)));
        host.getWindow().setNavigationBarColor(host.color(host.tone(0)));
        view.onResume();
        if (loaded) { view.evaluateJavascript("window.cfResumeCompatibility&&window.cfResumeCompatibility()",null); status.setVisibility(View.GONE); view.setVisibility(View.VISIBLE); inject(view, generation, 0); }
        else load();
    }

    private TextView action(String text, String label) {
        TextView t = host.label(text, 27, host.tone(3));
        t.setGravity(Gravity.CENTER);
        t.setContentDescription(label);
        t.setFocusable(true);
        return t;
    }
    private boolean sameOrigin(String url) {
        try { return origin.equalsIgnoreCase(host.validated(url.split("[?#]",2)[0])); }
        catch (Exception e) { return false; }
    }
    private boolean isEditor(String url) {
        return sameOrigin(url) && "/clip_editor.html".equals(Uri.parse(url).getPath());
    }

    private void makeWebView() {
        view = new WebView(host);
        view.setBackgroundColor(host.color(host.tone(0)));
        WebSettings s = view.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        view.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
                if (!r.isForMainFrame()) return !sameOrigin(r.getUrl().toString());
                String url = r.getUrl().toString();
                if (isEditor(url)) return false;
                if (sameOrigin(url) && ("/".equals(r.getUrl().getPath()) || "/index.html".equals(r.getUrl().getPath()))) { leave(); return true; }
                return true;
            }
            @Override public void onPageStarted(WebView w, String url, android.graphics.Bitmap icon) {
                if (w == view) { loaded = false; loadFailed = false; }
            }
            @Override public void onPageFinished(WebView w, String url) {
                if (w != view || !open || loadFailed || !isEditor(url)) return;
                inject(w, generation, 0);
            }
            @Override public void onReceivedError(WebView w, WebResourceRequest r, WebResourceError error) {
                if (w == view && r.isForMainFrame()) fail("Сервер недоступен. Проверь Wi-Fi и START.bat.");
            }
            @Override public void onReceivedHttpError(WebView w, WebResourceRequest r, WebResourceResponse response) {
                if (w == view && r.isForMainFrame()) fail("Видеоредактор не найден. Обнови сайт до 4.7.4 или новее.");
            }
        });
        view.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (chooser != null) chooser.onReceiveValue(null);
                chooser = cb;
                try { host.startActivityForResult(p.createIntent(), FILE_REQUEST); }
                catch (Exception e) { chooser.onReceiveValue(null); chooser = null; host.toast("Не удалось открыть выбор файлов"); }
                return true;
            }
            @Override public void onShowCustomView(View full, CustomViewCallback callback) {
                if (host.fullscreen != null) host.closeFullscreen();
                host.fullscreen = full; host.fullscreenCallback = callback;
                host.addContentView(full, new ViewGroup.LayoutParams(-1, -1));
            }
            @Override public void onHideCustomView() { host.closeFullscreen(); }
        });
    }
    private void load() {
        if (view == null) return;
        generation++; loaded = false; loadFailed = false;
        status.setText(CfLanguage.tr("Загрузка ClipForge Studio…"));
        status.setVisibility(View.VISIBLE);
        view.setVisibility(View.INVISIBLE);
        view.loadUrl(origin + "/clip_editor.html");
        final int g=generation;view.postDelayed(()->{if(open&&g==generation&&!loaded&&!loadFailed)fail("Редактор не ответил. Проверь подключение к ПК и нажми ↻.");},30000);
    }
    private void inject(WebView w, int g, int attempt) {
        if (w != view || !open || g != generation || loadFailed || !isEditor(w.getUrl())) return;
        String script = readAsset();
        if (script.isEmpty()) { fail("Не удалось загрузить мобильный интерфейс"); return; }
        // Capability check is based on the actual server page, rather than a hard-coded version badge.
        w.evaluateJavascript(script + "\n(Boolean(document.getElementById('cfPanel')&&document.getElementById('cfMediaStatus')&&typeof cfFilmstrip==='function')&&window.cfAndroidStudioInit(" + theme() + "))", result -> {
            if (w != view || !open || g != generation || loadFailed) return;
            if ("true".equals(result)) {
                loaded = true; status.setVisibility(View.GONE); w.setVisibility(View.VISIBLE);
            } else if (attempt < 20) w.postDelayed(() -> inject(w, g, attempt + 1), 250);
            else fail("Установи ClipForge 4.7.4 или новее на ПК и нажми ↻.");
        });
    }
    private void fail(String message) {
        loaded = false; loadFailed = true;
        if (status != null) { status.setText(CfLanguage.tr(message)); status.setVisibility(View.VISIBLE); }
        if (view != null) view.setVisibility(View.INVISIBLE);
    }

    boolean activityResult(int request, int result, Intent data) {
        if (request != FILE_REQUEST) return false;
        if (chooser == null) return true;
        Uri[] selected = null;
        if (result == android.app.Activity.RESULT_OK && data != null) {
            ClipData clips = data.getClipData();
            if (clips != null) {
                ArrayList<Uri> uris = new ArrayList<>();
                for (int i=0;i<clips.getItemCount();i++) {
                    Uri u = clips.getItemAt(i).getUri(); if (u != null) uris.add(u);
                }
                selected = uris.toArray(new Uri[0]);
            } else selected = WebChromeClient.FileChooserParams.parseResult(result, data);
        }
        ValueCallback<Uri[]> cb = chooser; chooser = null; cb.onReceiveValue(selected);
        return true;
    }
    void back() {
        if (!open) return;
        if (!loaded || view == null) { leave(); return; }
        view.evaluateJavascript("Boolean(window.cfAndroidStudioBack&&window.cfAndroidStudioBack())", r -> {
            if (open && !"true".equals(r)) leave();
        });
    }
    void pause() {
        if (view != null) {
            if (loaded) view.evaluateJavascript("window.cfAndroidStudioPause&&window.cfAndroidStudioPause()", null);
            view.onPause();
        }
    }
    void resume() { if (open && view != null) view.onResume(); }
    void detach() {
        open = false;
        ++generation;
        if(loaded&&view!=null)view.evaluateJavascript("window.cfCancelCompatibility&&window.cfCancelCompatibility()",null);
        pause();
        if (!loaded && view != null) view.stopLoading();
    }
    private void leave() { detach(); host.home(); }
    void destroy() {
        if(loaded&&view!=null)view.evaluateJavascript("window.cfCancelCompatibility&&window.cfCancelCompatibility()",null);
        open = false; loaded = false; generation++;
        if (chooser != null) { chooser.onReceiveValue(null); chooser = null; }
        if (view != null) {
            view.stopLoading();
            if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
            view.destroy(); view = null;
        }
    }
}
