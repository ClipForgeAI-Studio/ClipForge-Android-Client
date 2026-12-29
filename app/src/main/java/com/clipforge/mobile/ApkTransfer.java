package com.clipforge.mobile;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.regex.*;

/** Transport only; the caller must verify the Android package before installation. */
final class ApkTransfer {
    static final long LIMIT = 1024L * 1024 * 1024, RESERVE = 32L * 1024 * 1024;
    static final int BUFFER = 256 * 1024, RETRIES = 3;
    static final String API = "https://api.github.com/repos/aleksejmitelev1488-ops/ClipForge-Android-Client/releases/latest";
    private static final String ASSET_PATH = "/repos/aleksejmitelev1488-ops/ClipForge-Android-Client/releases/assets/";
    static final String BRAND_API = "https://api.github.com/repos/ClipForgeAI-Studio/ClipForge-Android-Client/releases/latest";
    private static final String BRAND_ASSET_PATH = "/repos/ClipForgeAI-Studio/ClipForge-Android-Client/releases/assets/";
    interface Source { HttpURLConnection open(String range, Control control) throws IOException; }
    interface Progress { void update(String phase, long bytes, long total, int streams); }

    static final class Control {
        final AtomicBoolean cancelled = new AtomicBoolean();
        private final Set<HttpURLConnection> connections = Collections.newSetFromMap(new ConcurrentHashMap<HttpURLConnection,Boolean>());
        void check() throws InterruptedIOException {
            if (cancelled.get() || Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Отменено");
        }
        void attach(HttpURLConnection connection) throws IOException {
            connections.add(connection);
            try { check(); } catch (IOException e) { close(connection); throw e; }
        }
        void close(HttpURLConnection connection) {
            if (connection != null) { connections.remove(connection); connection.disconnect(); }
        }
        void disconnectAll() { for (HttpURLConnection c : connections) close(c); }
        void cancel() {
            cancelled.set(true);
            // Do not block the Android UI while a network read is unwinding.
            new Thread(this::disconnectAll, "cf-update-disconnect").start();
        }
    }
    static final class InvalidData extends IOException {
        InvalidData(String text) { super(text); }
    }
    private static final class RangeUnsupported extends IOException {}
    private static final class HttpError extends IOException {
        final int code;
        HttpError(int code) { super("GitHub HTTP " + code); this.code = code; }
        boolean retryable() { return code == 408 || code == 429 || code >= 500; }
    }

    static boolean isAssetUrl(String value) {
        try {
            URL u = new URL(value);
            return "https".equalsIgnoreCase(u.getProtocol()) && "api.github.com".equalsIgnoreCase(u.getHost())
                && u.getUserInfo() == null && (u.getPort() == -1 || u.getPort() == 443)
                && u.getQuery() == null && u.getRef() == null
                && (u.getPath().toLowerCase(Locale.ROOT).matches(Pattern.quote(ASSET_PATH.toLowerCase(Locale.ROOT)) + "[0-9]+")
                    || u.getPath().toLowerCase(Locale.ROOT).matches(Pattern.quote(BRAND_ASSET_PATH.toLowerCase(Locale.ROOT)) + "[0-9]+"));
        } catch (Exception e) { return false; }
    }
    static boolean allowed(URL u) {
        if (!"https".equalsIgnoreCase(u.getProtocol()) || u.getUserInfo() != null
            || (u.getPort() != -1 && u.getPort() != 443)) return false;
        String host = u.getHost().toLowerCase(Locale.ROOT);
        return host.equals("api.github.com") || host.equals("github.com")
            || host.equals("release-assets.githubusercontent.com")
            || host.equals("objects.githubusercontent.com")
            || host.equals("github-releases.githubusercontent.com");
    }
    static HttpURLConnection github(String address, String accept, String range, String token, Control control) throws IOException {
        URL u = new URL(address);
        for (int loop = 0; loop < 8; loop++) {
            control.check();
            if (!allowed(u)) throw new InvalidData("Недопустимый адрес GitHub");
            HttpURLConnection c = (HttpURLConnection)u.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(25000);
            c.setRequestProperty("User-Agent", "ClipForge-Android-Client/6.4.2");
            c.setRequestProperty("Accept", accept);
            c.setRequestProperty("Accept-Encoding", "identity");
            if (range != null) c.setRequestProperty("Range", range);
            // Never forward the private GitHub token to the storage/CDN host.
            if ("api.github.com".equalsIgnoreCase(u.getHost())
                    && (API.equals(u.toString()) || BRAND_API.equals(u.toString()) || isAssetUrl(u.toString()))
                    && token != null && !token.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + token);
            boolean handoff = false;
            try {
                control.attach(c);
                int code = c.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String location = c.getHeaderField("Location");
                    if (location == null || location.isEmpty()) throw new InvalidData("Нет адреса перенаправления");
                    u = new URL(u, location);
                } else {
                    handoff = true;
                    return c;
                }
            } finally { if (!handoff) control.close(c); }
        }
        throw new IOException("Слишком много перенаправлений GitHub");
    }
    // Use the new branded release location directly when it exists. Before transfer,
    // only an unavailable repository/release falls back to the previous exact URL.
    static HttpURLConnection latest(String token, Control control) throws IOException {
        HttpURLConnection c = github(BRAND_API, "application/vnd.github+json", null, token, control);
        boolean keep = false;
        try {
            int code = c.getResponseCode();
            if (code != 401 && code != 404) { keep = true; return c; }
        } finally { if (!keep) control.close(c); }
        return github(API, "application/vnd.github+json", null, token, control);
    }
    static String safeError(Throwable e) {
        if (e instanceof InvalidData || e instanceof HttpError) return e.getMessage();
        if (e instanceof InterruptedIOException) return "Соединение прервано или истекло время ожидания";
        // Exceptions can contain signed CDN query strings. Do not display or log them.
        return "Ошибка загрузки: " + e.getClass().getSimpleName();
    }
    private static void requireIdentity(HttpURLConnection c) throws IOException {
        String encoding = c.getHeaderField("Content-Encoding");
        if (encoding != null && !encoding.equalsIgnoreCase("identity")) throw new InvalidData("Недопустимое кодирование APK");
    }
    static boolean validRange(String header, long start, long end, long total) {
        return header != null && header.trim().equalsIgnoreCase("bytes " + start + "-" + end + "/" + total);
    }
    private static void response(HttpURLConnection c, long start, long end, long total, boolean range) throws IOException {
        int status = c.getResponseCode();
        if (range && (status == 200 || status == 416)) throw new RangeUnsupported();
        if (status != (range ? 206 : 200)) throw new HttpError(status);
        requireIdentity(c);
        if (range && !validRange(c.getHeaderField("Content-Range"), start, end, total))
            throw new InvalidData("Сервер вернул неверный диапазон APK");
        long count = end - start + 1;
        long advertised = c.getContentLengthLong();
        if (advertised >= 0 && advertised != count) throw new InvalidData("Размер ответа не совпадает");
    }

    private final Source source;
    private final Control control;
    private final Progress progress;
    private final long size;
    private final String sha;
    private final File folder, temp;
    private final AtomicLong received = new AtomicLong();
    private volatile int streams = 1;

    ApkTransfer(Source source, Control control, Progress progress, long size, String digest, File partialRoot, File output) throws IOException {
        if (size <= 0 || size > LIMIT || digest == null || !digest.matches("(?i)sha256:[0-9a-f]{64}"))
            throw new InvalidData("Некорректный размер или SHA-256 APK");
        this.source = source; this.control = control; this.progress = progress; this.size = size;
        sha = digest.substring(7).toLowerCase(Locale.ROOT);
        folder = new File(partialRoot, sha + "-" + size);
        temp = output;
    }
    File partialFolder() { return folder; }
    private void report(String phase) { progress.update(phase, received.get(), size, streams); }
    private static void mkdir(File f) throws IOException {
        if (!f.isDirectory() && !f.mkdirs()) throw new InvalidData("Не удалось создать папку загрузки");
    }
    private File part(int index) { return new File(folder, "part-" + index); }
    private File whole() { return new File(folder, "whole.part"); }
    private long from(int i, int parts) { return size * i / parts; }
    private long to(int i, int parts) { return size * (i + 1) / parts - 1; }
    private static long bytes(File file, long limit) throws IOException {
        if (!file.exists()) return 0;
        if (!file.isFile() || file.length() > limit) {
            if (!file.delete()) throw new InvalidData("Не удалось очистить повреждённый фрагмент");
            return 0;
        }
        return file.length();
    }
    private void drop(File f) throws IOException {
        if (f.exists() && !f.delete()) throw new InvalidData("Не удалось удалить временный файл APK");
    }
    void clearParts() {
        File[] files = folder.listFiles();
        if (files != null) for (File f : files) if (f.getName().matches("part-[0-3]|whole\\.part")) f.delete();
        folder.delete();
    }
    private void discardOtherParts() {
        File[] old = folder.getParentFile().listFiles();
        if (old == null) return;
        for (File d : old) if (!d.equals(folder) && d.getName().matches("[a-f0-9]{64}-[0-9]+") && d.isDirectory()) {
            File[] files = d.listFiles();
            if (files != null) for (File f : files) if (f.getName().matches("part-[0-3]|whole\\.part")) f.delete();
            d.delete();
        }
    }
    private boolean pauseRetry(int attempt, IOException error) throws IOException {
        control.check();
        if (error instanceof InvalidData || error instanceof RangeUnsupported ||
            (error instanceof HttpError && !((HttpError)error).retryable()) || attempt >= RETRIES) return false;
        report("Повтор соединения");
        try { Thread.sleep(500L * attempt); } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); control.check();
        }
        return true;
    }
    private boolean probe() throws IOException {
        for (int i = 1; ; i++) {
            HttpURLConnection c = null;
            try {
                c = source.open("bytes=0-0", control);
                response(c, 0, 0, size, true);
                try (InputStream in = c.getInputStream()) {
                    if (in.read() < 0) throw new EOFException();
                }
                return true;
            } catch (RangeUnsupported e) { return false; }
            catch (IOException e) { if (!pauseRetry(i, e)) throw e; }
            finally { control.close(c); }
        }
    }
    private void copyResponse(HttpURLConnection c, File file, long length, boolean append) throws IOException {
        try (InputStream in = new BufferedInputStream(c.getInputStream(), BUFFER);
                FileOutputStream out = new FileOutputStream(file, append)) {
            byte[] buf = new byte[BUFFER];
            long left = length;
            while (left > 0) {
                control.check();
                int n = in.read(buf, 0, (int)Math.min(buf.length, left));
                if (n < 0) throw new EOFException();
                if (n == 0) continue;
                control.check();
                out.write(buf, 0, n);
                left -= n;
                received.addAndGet(n);
                report("Скачивание");
            }
            if (in.read() != -1) throw new InvalidData("Сервер прислал лишние данные");
        }
    }
    private void fetchPart(int index, int parts) throws IOException {
        File file = part(index);
        long from = from(index, parts), end = to(index, parts), count = end - from + 1;
        for (int i = 1; ; i++) {
            control.check();
            long done = bytes(file, count);
            if (done == count) return;
            HttpURLConnection c = null;
            try {
                c = source.open("bytes=" + (from + done) + "-" + end, control);
                response(c, from + done, end, size, true);
                copyResponse(c, file, count - done, true);
                return;
            } catch (IOException e) {
                if (!pauseRetry(i, e)) throw e;
            } finally { control.close(c); }
        }
    }
    private void fetchParts(int parts) throws IOException {
        ExecutorService executor = Executors.newFixedThreadPool(parts);
        CompletionService<Void> queue = new ExecutorCompletionService<>(executor);
        List<Future<Void>> jobs = new ArrayList<>();
        for (int i = 0; i < parts; i++) {
            final int index = i;
            jobs.add(queue.submit(() -> { fetchPart(index, parts); return null; }));
        }
        try {
            for (int i = 0; i < parts; i++) queue.take().get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Отменено");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof IOException) throw (IOException)cause;
            throw new IOException("Ошибка потока загрузки", cause);
        } finally {
            for (Future<Void> job : jobs) if (!job.isDone()) job.cancel(true);
            executor.shutdownNow();
            control.disconnectAll();
            // Do not reuse or remove part files until all writers have stopped.
            boolean interrupted = false;
            for (;;) {
                try { if (executor.awaitTermination(1, TimeUnit.SECONDS)) break; }
                catch (InterruptedException e) { interrupted = true; }
            }
            if (interrupted) Thread.currentThread().interrupt();
        }
    }
    private void fetchWhole() throws IOException {
        streams = 1;
        for (int i = 0; i < 4; i++) drop(part(i));
        for (int attempt = 1; ; attempt++) {
            control.check();
            drop(whole());
            received.set(0);
            report("Скачивание");
            HttpURLConnection c = null;
            try {
                c = source.open(null, control);
                response(c, 0, size - 1, size, false);
                copyResponse(c, whole(), size, false);
                return;
            } catch (IOException e) {
                if (!pauseRetry(attempt, e)) throw e;
            } finally { control.close(c); }
        }
    }
    private void checkSpace(long existing) throws IOException {
        long needed = size * 2 - Math.min(existing, size) + RESERVE;
        if (folder.getUsableSpace() < needed || temp.getParentFile().getUsableSpace() < needed)
            throw new InvalidData("Недостаточно места: для обновления требуется до " + ((needed + 1048575)/1048576) + " МБ");
    }
    static String sha256(File file, Control control) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new BufferedInputStream(new FileInputStream(file), BUFFER)) {
            byte[] buf = new byte[BUFFER]; int n;
            while ((n = in.read(buf)) != -1) { control.check(); md.update(buf, 0, n); }
        }
        return hex(md.digest());
    }
    private static String hex(byte[] hash) {
        final char[] chars = "0123456789abcdef".toCharArray();
        char[] result = new char[hash.length * 2];
        for (int i = 0; i < hash.length; i++) { int b = hash[i] & 255; result[2*i] = chars[b >>> 4]; result[2*i+1] = chars[b & 15]; }
        return new String(result);
    }
    private void assemble(List<File> pieces) throws Exception {
        control.check();
        report("Проверка SHA-256");
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        long total = 0;
        byte[] buf = new byte[BUFFER];
        try (FileOutputStream out = new FileOutputStream(temp)) {
            for (File file : pieces) try (InputStream in = new BufferedInputStream(new FileInputStream(file), BUFFER)) {
                int n;
                while ((n = in.read(buf)) != -1) {
                    control.check(); total += n;
                    if (total > size) throw new InvalidData("Размер APK не совпадает");
                    md.update(buf, 0, n); out.write(buf, 0, n);
                }
            }
        }
        if (total != size || !sha.equals(hex(md.digest()))) {
            clearParts();
            throw new InvalidData("Контрольная сумма APK не совпадает. Файл не будет установлен");
        }
    }
    /** Return only a SHA-256-verified candidate. Caller still verifies package identity. */
    File run() throws Exception {
        mkdir(folder); mkdir(temp.getParentFile());
        drop(temp);
        discardOtherParts();
        int parts = size >= 8L * 1024 * 1024 ? 4 : 1;
        List<File> pieces = new ArrayList<>();
        long existing = 0;
        for (int i = 0; i < parts; i++) {
            File f = part(i); pieces.add(f); existing += bytes(f, to(i, parts)-from(i, parts)+1);
        }
        long wholeLength = bytes(whole(), size);
        try {
            if (wholeLength == size) {
                received.set(size); checkSpace(size); assemble(Collections.singletonList(whole()));
            } else {
                drop(whole());
                received.set(existing);
                checkSpace(existing);
                if (existing == size) assemble(pieces);
                else {
                    report("Проверка сервера");
                    boolean ranged = probe();
                    if (ranged) {
                        streams = parts;
                        report("Скачивание");
                        try { fetchParts(parts); }
                        catch (RangeUnsupported e) { ranged = false; }
                    }
                    if (!ranged) {
                        fetchWhole();
                        pieces = Collections.singletonList(whole());
                    }
                    received.set(size);
                    assemble(pieces);
                }
            }
            control.check(); return temp;
        } catch (Exception e) {
            temp.delete(); throw e;
        }
    }
}
