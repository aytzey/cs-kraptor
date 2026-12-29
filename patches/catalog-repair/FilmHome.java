package com.kraptor;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.lagradost.cloudstream3.CommonActivity;
import com.lagradost.cloudstream3.MainAPI;
import com.lagradost.cloudstream3.MainPageRequest;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/** Home, previews and global searches can all run without a user selecting this site. */
public final class FilmHome implements Interceptor {
    public static final Interceptor HOME = new FilmHome(false);
    public static final Interceptor PREVIEW = new FilmHome(true);
    public static final Interceptor SESSION = new Interceptor() {
        @Override public Response intercept(Chain chain) throws IOException {
            Request request = chain.request();
            return chain.proceed(request.url().isHttps() ? CfSolver.withClearance(request, request.url().host()) : request);
        }
    };
    private static final String SITE = "https://filmmakinesi.to/";
    private final boolean priority;

    private FilmHome(boolean priority) { this.priority = priority; }

    @Override public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        String host = request.url().host();
        long start = CfSolver.reservePage(host, priority);
        Response response = SESSION.intercept(chain);
        // An overloaded site answers a page with a plain 503 and usually serves it on the next request.
        if (response.code() == 503 && !CfSolver.isChallenge(response)) {
            response.close();
            Log.d("KraptorCf", "busy " + request.url().encodedPath() + ", asking once more");
            start = CfSolver.reservePage(host, priority);
            response = SESSION.intercept(chain);
            Log.d("KraptorCf", "second answer " + response.code());
        }
        if (!priority && CfSolver.isChallenge(response)) CfSolver.challenged(host, start);
        return response;
    }

    /** CloudStream drops the whole home when one section throws. Only the first section may do that. */
    public static boolean optional(MainAPI api, MainPageRequest request) {
        return !api.getMainPage().get(0).getName().equals(request.getName());
    }

    public static String error(Response response, String fallback) {
        String message = verify(response, false);
        return message == null ? fallback : message;
    }

    public static String origin(String domain) {
        return domain == null || domain.isEmpty() ? "https://filmmakinesi.to" : domain;
    }

    public static String detailError(Response response) {
        return verify(response, true);
    }

    private static String verify(Response response, final boolean detail) {
        if (response.code() == 429) return "Site istek sınırına ulaştı. Birkaç dakika sonra tekrar deneyin.";
        if (!CfSolver.isChallenge(response)) return null;
        final String site = "https://" + response.request().url().host() + "/";
        if (!response.request().url().toString().startsWith(site)) return null;
        final boolean film = SITE.equals(site);
        if (!film && !site.matches("https://(?:www\\.)?hdfilmcehennemi\\.[a-z]{2,}/")) return null;
        final String name = film ? "FilmMakinesi" : "HDFilmCehennemi";
        final String message = name + " açılıyor…";
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                Activity activity = CommonActivity.INSTANCE.getActivity();
                if (activity != null && !activity.isFinishing() && !activity.isDestroyed())
                    attach(activity, detail, site, message);
            }
        });
        return message;
    }

    private static View find(Activity activity, String name) {
        return activity.findViewById(activity.getResources().getIdentifier(name, "id", activity.getPackageName()));
    }

    private static void attach(final Activity activity, boolean detail, String site, final String message) {
        final View reload = find(activity, detail ? "result_reload_connectionerror" : "home_preview_reload_provider");
        if (reload == null) return;
        View panel = detail ? (View) reload.getParent() : find(activity, "home_loading_error");
        if (!(panel instanceof LinearLayout) || panel.findViewWithTag(message) != null) return;
        View label = panel.findViewById(activity.getResources().getIdentifier("result_error_text", "id", activity.getPackageName()));
        if (!(label instanceof TextView)) return;
        final TextView text = (TextView) label;
        final View control = new SitePanel(activity, reload, site);
        control.setTag(message);
        // CloudStream reuses this error panel when the user switches providers.
        TextWatcher watcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                control.setVisibility(s.toString().contains(message) ? View.VISIBLE : View.GONE);
            }
            public void afterTextChanged(Editable s) { }
        };
        watcher.onTextChanged(text.getText(), 0, 0, 0);
        text.addTextChangedListener(watcher);
        ((LinearLayout) panel).addView(control, 0);
    }

    // CloudStream also loads details for previews. Only a visible provider panel may navigate.
    private static final class SitePanel extends FrameLayout implements Runnable {
        private final View reload;
        private final String site;
        private WebView page;
        private long lastReload = -1;

        SitePanel(Activity activity, View reload, String site) {
            super(activity);
            this.reload = reload;
            this.site = site;
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            post(this);
        }

        private void sync() {
            if (isAttachedToWindow()) {
                removeCallbacks(this);
                post(this);
            }
        }

        @Override protected void onVisibilityChanged(View changed, int visibility) {
            super.onVisibilityChanged(changed, visibility);
            sync();
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            sync();
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(this);
            closePage();
            super.onDetachedFromWindow();
        }

        private void closePage() {
            if (page == null) return;
            WebView old = page;
            page = null;
            old.stopLoading();
            removeView(old);
            old.destroy();
        }

        @Override public void run() {
            if (!isShown() || getWindowVisibility() != VISIBLE) {
                closePage();
                return;
            }
            if (page != null || (lastReload >= 0 && SystemClock.elapsedRealtime() - lastReload < 60_000L)) return;
            try {
                page = new WebView(getContext());
            } catch (RuntimeException unavailable) {
                Toast.makeText(getContext(), "Android WebView açılamadı.", Toast.LENGTH_LONG).show();
                return;
            }
            int height = getResources().getDisplayMetrics().heightPixels / 2;
            addView(page, LayoutParams.MATCH_PARENT, height);
            final WebView current = page;
            navigate(current, site, new Runnable() {
                @Override public void run() {
                    if (current != page || !isShown() || getWindowVisibility() != VISIBLE) return;
                    lastReload = SystemClock.elapsedRealtime();
                    closePage();
                    reload.performClick();
                }
            });
        }
    }

    private static void navigate(WebView page, final String site, final Runnable onCatalog) {
        page.getSettings().setJavaScriptEnabled(true);
        page.getSettings().setDomStorageEnabled(true);
        page.setWebViewClient(new WebViewClient() {
            private int generation;
            private boolean busy;

            // An overloaded site answers with a plain 503 page or not at all. Posters never appear on either.
            @Override public void onReceivedHttpError(WebView view, WebResourceRequest asked, WebResourceResponse error) {
                Map<String, String> headers = error.getResponseHeaders();
                if (asked.isForMainFrame() && error.getStatusCode() == 503
                        && (headers == null || !headers.containsKey("cf-mitigated"))) busy = true;
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest asked, WebResourceError error) {
                if (asked.isForMainFrame()) busy = true;
            }

            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return !url.startsWith(site);
            }

            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                generation++;
            }

            @Override public void onPageCommitVisible(WebView view, String url) {
                if (url.startsWith(site)) check(view, ++generation, 0);
            }

            @Override public void onPageFinished(WebView view, String url) {
                if (url.startsWith(site)) check(view, ++generation, 5);
            }

            // Posters can render before slow images finish or after a script populates the page.
            private void check(final WebView view, final int ticket, final int remaining) {
                if (ticket != generation || !view.isShown() || view.getWindowVisibility() != View.VISIBLE) return;
                String url = view.getUrl();
                if (url == null || !url.startsWith(site)) return;
                view.evaluateJavascript("!!document.querySelector('div.item-relative, a.poster')",
                    new android.webkit.ValueCallback<String>() {
                        @Override public void onReceiveValue(String result) {
                            if (ticket != generation || !view.isShown()) return;
                            if (!"true".equals(result)) {
                                if (remaining > 0) view.postDelayed(new Runnable() {
                                    @Override public void run() { check(view, ticket, remaining - 1); }
                                }, 1000L);
                                else if (busy) view.postDelayed(new Runnable() {
                                    @Override public void run() {
                                        if (ticket != generation || !view.isShown()) return;
                                        busy = false;
                                        Log.d("KraptorCf", "busy verification page, loading it again");
                                        open(view, site);
                                    }
                                }, 5000L);
                                return;
                            }
                            generation++;
                            CookieManager.getInstance().flush();
                            onCatalog.run();
                        }
                    });
            }
        });
        open(page, site);
    }

    // Use the same navigation as FilmPlayer for the site's own pages.
    private static void open(WebView page, String site) {
        page.loadUrl(site, Collections.singletonMap("X-Requested-With", ""));
    }
}
