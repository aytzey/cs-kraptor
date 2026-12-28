package com.kraptor;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import com.lagradost.cloudstream3.CommonActivity;
import com.lagradost.cloudstream3.MainActivityKt;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** FilmMakinesi fills the player after navigation. A saved copy of the detail HTML stays empty. */
public final class FilmPlayer extends WebViewClient {
    private static final String SITE = "https://filmmakinesi.to/";
    static final String EPISODE = "https://filmmakinesi\\.to/dizi/[^/?#]+/sezon-[0-9]+/bolum-[0-9]+/?(?:[?#].*)?";
    private static final String CLOSE = "https://closeload.filmmakinesi.to/";
    private static final String RAPID = "https://rapid.filmmakinesi.to/";
    private static final String READ =
        "(()=>{if(location.origin!=='https://filmmakinesi.to')return null;"
        + "const links=[...document.querySelectorAll('.after-player iframe,.video-parts a')]"
        + ".flatMap(e=>['src','data-src','data-video_url'].map(k=>e.getAttribute(k)))"
        + ".filter(s=>s&&/^https:\\/\\/(rapid|closeload)\\.filmmakinesi\\.to\\//.test(s));"
        + "return links.length?[...new Set(links)]:null})()";
    private static final OkHttpClient HTTP = MainActivityKt.getApp().getBaseClient().newBuilder()
        .followRedirects(false).addInterceptor(CfSolver.INTERCEPTOR).build();

    // WebView can receive HTML for template scripts. Use the provider client only for its static JS.
    @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest resource) {
        String url = resource.getUrl().toString();
        if (resource.isForMainFrame() || !"GET".equals(resource.getMethod()) ||
                !(url.startsWith(SITE + "Tema/") || url.startsWith(CLOSE + "Tema/")) ||
                !resource.getUrl().getPath().endsWith(".js")) return null;
        Request.Builder request = new Request.Builder().url(url);
        for (String name : new String[]{"User-Agent", "Referer", "Accept", "Accept-Language"}) {
            String value = resource.getRequestHeaders().get(name);
            if (value != null) request.header(name, value);
        }
        try (Response response = HTTP.newCall(request.build()).execute()) {
            String mime = response.header("Content-Type", "").split(";", 2)[0].trim();
            if (response.code() != 200 || response.body() == null ||
                    !("application/javascript".equals(mime) || "text/javascript".equals(mime))) return null;
            int limit = 2 * 1024 * 1024;
            byte[] bytes = response.peekBody(limit + 1L).bytes();
            if (bytes.length > limit) return null;
            Map<String, String> headers = new HashMap<>();
            for (String key : new String[]{"Content-Security-Policy", "X-Content-Type-Options",
                    "Referrer-Policy", "Cross-Origin-Resource-Policy", "Cache-Control"}) {
                if (response.header(key) != null) headers.put(key, response.header(key));
            }
            return new WebResourceResponse(mime, "UTF-8", 200, "OK", headers, new ByteArrayInputStream(bytes));
        } catch (IOException unavailable) {
            return null;
        }
    }

    // The live page is a separate request, so an overloaded site can refuse it even after the first one worked.
    @Override public void onReceivedHttpError(final WebView view, WebResourceRequest resource, WebResourceResponse error) {
        final String url = resource.getUrl().toString();
        if (!resource.isForMainFrame() || error.getStatusCode() != 503 || !url.startsWith(SITE)) return;
        Log.d("KraptorCf", "busy player page, loading it again");
        view.postDelayed(new Runnable() {
            @Override public void run() { view.loadUrl(url, Collections.singletonMap("X-Requested-With", "")); }
        }, 1000L);
    }

    private static final class Page implements Runnable, ValueCallback<String> {
        final Handler main = new Handler(Looper.getMainLooper());
        final CountDownLatch done = new CountDownLatch(1);
        WebView view;
        String links;

        @Override public void run() {
            if (view != null) view.evaluateJavascript(READ, this);
        }

        @Override public void onReceiveValue(String value) {
            if (view == null) return;
            if (value == null || "null".equals(value)) main.postDelayed(this, 300);
            else {
                links = value;
                done.countDown();
            }
        }
    }

    public static Document render(final String url, Document doc) {
        if (url == null) return doc;
        boolean episode = url.matches(EPISODE);
        if (!episode && !url.startsWith(SITE + "film/")) return doc;
        final Activity activity = CommonActivity.INSTANCE.getActivity();
        // A removed episode can still contain a trailer iframe.
        if (episode && doc.selectFirst(".player-section .telif-info") != null) {
            if (activity != null && !activity.isFinishing()) {
                activity.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(activity, "FilmMakinesi bu bölümü telif nedeniyle kaldırmış.",
                            Toast.LENGTH_LONG).show();
                    }
                });
            }
            return Jsoup.parse("", url);
        }
        if (activity == null || activity.isFinishing() || Looper.myLooper() == Looper.getMainLooper()
                || doc.selectFirst(".after-player iframe[data-src='']") == null) return doc;
        final Page page = new Page();
        try {
            CfSolver.pace("filmmakinesi.to", true);
            page.main.post(new Runnable() {
                @Override public void run() {
                    try {
                        if (activity.isFinishing() || activity.isDestroyed()) {
                            page.done.countDown();
                            return;
                        }
                        WebView view = page.view = new WebView(activity);
                        view.getSettings().setJavaScriptEnabled(true);
                        view.getSettings().setDomStorageEnabled(true);
                        view.getSettings().setLoadsImagesAutomatically(false);
                        view.setWebViewClient(new FilmPlayer());
                        view.loadUrl(url, Collections.singletonMap("X-Requested-With", ""));
                        page.run();
                    } catch (RuntimeException unavailable) {
                        page.done.countDown();
                    }
                }
            });
            if (!page.done.await(40, TimeUnit.SECONDS) || page.links == null) {
                Log.d("KraptorCf", "no player links on " + url);
                return doc;
            }
            JSONArray links = new JSONArray(page.links);
            Document players = Jsoup.parse("", url);
            Element parts = players.body().appendElement("div").addClass("video-parts");
            for (int i = 0; i < links.length() && i < 6; i++) {
                String link = links.getString(i);
                if (link.startsWith(CLOSE + "video/embed/") || link.startsWith(RAPID))
                    parts.appendElement("a").attr("data-video_url", link);
            }
            return parts.children().isEmpty() ? doc : players;
        } catch (InterruptedException cancelled) {
            Thread.currentThread().interrupt();
        } catch (IOException | JSONException error) {
            Log.w("FilmMakinesi", error.getClass().getSimpleName());
        } finally {
            page.main.post(new Runnable() {
                @Override public void run() {
                    WebView view = page.view;
                    page.view = null;
                    if (view != null) {
                        page.main.removeCallbacks(page);
                        view.stopLoading();
                        view.destroy();
                    }
                }
            });
        }
        return doc;
    }
}
