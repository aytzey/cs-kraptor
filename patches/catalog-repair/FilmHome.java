package com.kraptor;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.lagradost.cloudstream3.CommonActivity;
import java.io.IOException;
import java.util.Collections;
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
        if (!priority && CfSolver.isChallenge(response)) CfSolver.challenged(host, start);
        return response;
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
        final String message = name + " doğrulama istiyor.";
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                Activity activity = CommonActivity.INSTANCE.getActivity();
                if (activity != null && !activity.isFinishing() && !activity.isDestroyed())
                    attach(activity, detail, site, name, message);
            }
        });
        return message;
    }

    private static View find(Activity activity, String name) {
        return activity.findViewById(activity.getResources().getIdentifier(name, "id", activity.getPackageName()));
    }

    private static void attach(final Activity activity, boolean detail, final String site,
                               final String name, final String message) {
        final View reload = find(activity, detail ? "result_reload_connectionerror" : "home_preview_reload_provider");
        if (reload == null) return;
        View panel = detail ? (View) reload.getParent() : find(activity, "home_loading_error");
        if (!(panel instanceof LinearLayout) || panel.findViewWithTag(message) != null) return;
        View label = panel.findViewById(activity.getResources().getIdentifier("result_error_text", "id", activity.getPackageName()));
        if (!(label instanceof TextView)) return;
        final TextView text = (TextView) label;
        final Button button = new Button(activity);
        button.setTag(message);
        button.setText(name + " • Doğrula");
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { open(activity, button, reload, site, name); }
        });
        // CloudStream reuses this error panel when the user switches providers.
        TextWatcher watcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                button.setVisibility(s.toString().contains(message) ? View.VISIBLE : View.GONE);
            }
            public void afterTextChanged(Editable s) { }
        };
        watcher.onTextChanged(text.getText(), 0, 0, 0);
        text.addTextChangedListener(watcher);
        ((LinearLayout) panel).addView(button, 0);
    }

    private static void open(Activity activity, final Button button, final View reload, final String site, String name) {
        final WebView page;
        try {
            page = new WebView(activity);
        } catch (RuntimeException unavailable) {
            Toast.makeText(activity, "Android WebView açılamadı.", Toast.LENGTH_LONG).show();
            return;
        }
        page.getSettings().setJavaScriptEnabled(true);
        page.getSettings().setDomStorageEnabled(true);
        final AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(name)
            .setView(page).setNegativeButton("Kapat", null).create();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface ignored) {
                page.stopLoading();
                if (page.getParent() instanceof ViewGroup) ((ViewGroup) page.getParent()).removeView(page);
                page.destroy();
            }
        });
        page.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return !url.startsWith(site);
            }
            @Override public void onPageFinished(WebView view, String url) {
                if (!dialog.isShowing() || !url.startsWith(site)) return;
                view.evaluateJavascript("!!document.querySelector('div.item-relative, a.poster')",
                    new android.webkit.ValueCallback<String>() {
                        @Override public void onReceiveValue(String result) {
                            if (!"true".equals(result) || !dialog.isShowing()) return;
                            CookieManager.getInstance().flush();
                            dialog.dismiss();
                            if (button.isShown()) reload.performClick();
                        }
                    });
            }
        });
        dialog.show();
        page.requestFocus();
        // Use the same navigation as FilmPlayer for the site's own pages.
        page.loadUrl(site, Collections.singletonMap("X-Requested-With", ""));
    }
}
