package com.kraptor;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.lagradost.cloudstream3.CommonActivity;
import com.lagradost.cloudstream3.SubtitleFile;
import com.lagradost.cloudstream3.utils.ExtractorApiKt;
import com.lagradost.cloudstream3.utils.ExtractorLink;
import com.lagradost.cloudstream3.utils.ExtractorLinkType;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import kotlin.coroutines.Continuation;
import kotlin.jvm.functions.Function1;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * HDFilmCehennemi's "Close" player (hdfilmcehennemi.mobi/video/embed/...) no longer embeds its stream URL: the
 * page posts a fingerprint to .../kn/ and decodes the answer in obfuscated JavaScript, then calls
 * window.knKur(url, tracks). The page runs in an off-screen WebView and the result is read from window.knAdres.
 * FilmMakinesi keeps its own Close host and skips the old sample-only extractor.
 */
public final class HdfPlayer {
    private static final String TAG = "KraptorHdf";
    private static final String HDF = "hdfilmcehennemi.mobi";
    private static final String DEFAULT_SITE = "https://www.hdfilmcehennemi.is";
    private static volatile String site = DEFAULT_SITE;
    private static final String CLOSELOAD = "closeload.filmmakinesi.to";
    private static final String EMBED = "/video/embed/";
    private static final long TIMEOUT_MS = 25_000L;
    // Some pages define window.knAdres empty up front and fill it once the /kn/ answer is decoded.
    private static final String READ = "(function(){return window.knAdres?"
        + "JSON.stringify({u:String(window.knAdres),t:window.knT||[]}):null;})()";

    private HdfPlayer() { }

    /** The provider, the redirect and both players must use the same catalog origin. */
    public static String configure(String value) {
        String origin = value == null ? "" : value.replaceFirst("/$", "");
        if (!origin.matches("https://(?:www\\.)?hdfilmcehennemi\\.[a-z]{2,}")
                || origin.endsWith(".nl") || origin.endsWith(".ws")) origin = DEFAULT_SITE;
        site = origin;
        return origin;
    }

    public static String origin() { return site; }
    public static String referer() { return site + "/"; }

    /** Continue Watching can still contain a link saved before a domain move. */
    public static String currentUrl(String url) {
        if (url == null || url.startsWith(referer())) return url;
        return url.replaceFirst("^https://(?:www\\.)?hdfilmcehennemi\\.(?:ws|nl|is)/", referer());
    }

    /** Same signature as ExtractorApiKt.loadExtractor, which the plugins' loadLinks called here. */
    public static Object load(String url, String referer, Function1 subtitles, Function1 callback, Continuation completion) {
        String embed = url == null ? null : url.replace("{rapidrame_id}", "");
        if (isCloseRedirect(embed, referer)) {
            try {
                embed = resolveClose(embed, referer);
                if (embed == null) return Boolean.FALSE;
            } catch (Exception error) {
                Log.w(TAG, "Close redirect failed: " + error.getClass().getSimpleName());
                return Boolean.FALSE;
            }
        }
        if (isClose(embed, CLOSELOAD)) {
            try {
                if (Boolean.TRUE.equals(extract(embed, "FilmMakinesi", subtitles, callback))) return Boolean.TRUE;
            } catch (Throwable error) {
                Log.w(TAG, "player failed: " + error);
            }
            return Boolean.FALSE;
        }
        try {
            Boolean handled = isClose(embed, HDF) ? extract(embed, "HDFilmCehennemi", subtitles, callback) : null;
            if (handled != null) return handled;
        } catch (Throwable error) {
            Log.w(TAG, "player failed: " + error);
        }
        // KraptorPlus registers an older extractor for this host, and plugin load order decides which one
        // loadExtractor picks. That copy cannot pass the challenge and waits 35 s.
        Activity activity = CommonActivity.INSTANCE.getActivity();
        if (isSite(embed) && activity != null)
            return new HdFilmCehennemiRapid(activity).getUrl(embed, referer, subtitles, callback, completion);
        return ExtractorApiKt.loadExtractor(embed, referer, subtitles, callback, completion);
    }

    static boolean isSite(String url) { return url != null && url.startsWith(referer()); }

    static boolean isCloseRedirect(String url, String referer) {
        return url != null && referer != null && url.startsWith(referer + "__hdc/c/")
            && referer.matches("https://(?:www\\.)?hdfilmcehennemi\\.[a-z]{2,}/");
    }

    // Inspect just the site's redirect. The player needs its own origin and request headers.
    private static String resolveClose(String url, String referer) throws Exception {
        OkHttpClient client = new OkHttpClient.Builder().followRedirects(false)
            .addInterceptor(CfSolver.INTERCEPTOR).build();
        Request request = new Request.Builder().url(url).header("Referer", referer).build();
        try (Response response = client.newCall(request).execute()) {
            String target = response.header("Location");
            return response.isRedirect() && isClose(target, HDF) ? target : null;
        }
    }

    /** An https Close embed on the requested host. */
    static boolean isClose(String url, String host) {
        try {
            URI uri = URI.create(url);
            String name = uri.getHost();
            String path = uri.getPath();
            if (!"https".equals(uri.getScheme()) || uri.getRawUserInfo() != null || uri.getPort() != -1
                    || name == null || path == null || !path.startsWith(EMBED)) return false;
            return name.equals(host);
        } catch (IllegalArgumentException | NullPointerException notUrl) {
            return false;
        }
    }

    /** TRUE/FALSE: a Close page, with or without a stream. null: another player format, for loadExtractor. */
    private static Boolean extract(final String url, String source, Function1 subtitles, Function1 callback) throws Exception {
        final Activity activity = CommonActivity.INSTANCE.getActivity();
        if (activity == null) return null;
        final String agent = WebSettings.getDefaultUserAgent(activity);
        final String html = fetch(url, agent);
        if (!html.contains("knKur")) return null;  // older player format: let the bundled extractor handle it

        final Handler main = new Handler(Looper.getMainLooper());
        final WebView[] holder = new WebView[1];
        final AtomicReference<String> result = new AtomicReference<>();
        main.post(new Runnable() {
            @Override public void run() {
                try {
                    WebView view = new WebView(activity);
                    view.getSettings().setJavaScriptEnabled(true);
                    view.getSettings().setDomStorageEnabled(true);
                    view.getSettings().setMediaPlaybackRequiresUserGesture(true);
                    view.setWebViewClient(new WebViewClient());
                    holder[0] = view;
                    // Same origin as the embed, so the page's own XHR to .../kn/ is a same-origin request.
                    view.loadDataWithBaseURL(url, html, "text/html", "UTF-8", null);
                } catch (Throwable error) {
                    Log.w(TAG, "webview: " + error);
                }
            }
        });
        long started = SystemClock.elapsedRealtime();
        while (result.get() == null && SystemClock.elapsedRealtime() - started < TIMEOUT_MS) {
            SystemClock.sleep(500);
            main.post(new Runnable() {
                @Override public void run() {
                    WebView view = holder[0];
                    if (view == null) return;
                    view.evaluateJavascript(READ, new ValueCallback<String>() {
                        @Override public void onReceiveValue(String value) {
                            if (value != null && !"null".equals(value)) result.compareAndSet(null, value);
                        }
                    });
                }
            });
        }
        main.post(new Runnable() {
            @Override public void run() {
                WebView view = holder[0];
                if (view == null) return;
                try { view.stopLoading(); view.destroy(); } catch (Throwable ignored) { }
            }
        });
        String raw = result.get();
        if (raw == null) { Log.d(TAG, "no answer from player in " + TIMEOUT_MS + " ms"); return Boolean.FALSE; }
        // evaluateJavascript returns a JSON-encoded string.
        JSONObject answer = new JSONObject(new JSONArray("[" + raw + "]").getString(0));
        String stream = answer.optString("u", "");
        if (stream.isEmpty()) { Log.d(TAG, "player answered without a stream"); return Boolean.FALSE; }
        URI uri = URI.create(url).resolve(stream);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) return Boolean.FALSE;

        String origin = "https://" + URI.create(url).getHost();
        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", agent);
        headers.put("Origin", origin);
        callback.invoke(new ExtractorLink(source, source + " - Close", uri.toString(),
            origin + "/", 0, ExtractorLinkType.M3U8, headers, null));
        JSONArray tracks = answer.optJSONArray("t");
        for (int i = 0; tracks != null && i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track == null) continue;
            String file = track.optString("file", "");
            String kind = track.optString("kind", "captions");
            if (file.isEmpty() || !(kind.equals("captions") || kind.equals("subtitles"))) continue;
            subtitles.invoke(new SubtitleFile(track.optString("label", "Türkçe"), URI.create(url).resolve(file).toString()));
        }
        Log.d(TAG, "stream from " + uri.getHost() + " in " + (SystemClock.elapsedRealtime() - started) + " ms");
        return Boolean.TRUE;
    }

    private static String fetch(String url, String agent) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("User-Agent", agent);
        connection.setRequestProperty("Referer", isClose(url, CLOSELOAD) ? "https://filmmakinesi.to/" : referer());
        // Without a browser-like Accept header the player answers 404.
        connection.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        connection.setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7");
        try (InputStream in = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            for (int count; (count = in.read(buffer)) >= 0; ) {
                if (out.size() + count > 2097152) throw new IllegalStateException("player page too large");
                out.write(buffer, 0, count);
            }
            return out.toString("UTF-8");
        } finally {
            connection.disconnect();
        }
    }
}
