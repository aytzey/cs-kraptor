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
    private static final String MESSAGE = "FilmMakinesi doğrulama istiyor.";
    private static final String SITE = "https://filmmakinesi.to/";
    private final boolean priority;

    private FilmHome(boolean priority) { this.priority = priority; }

    @Override public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        String host = request.url().host();
        CfSolver.pace(host, priority);
        return chain.proceed(request.url().isHttps() ? CfSolver.withClearance(request, host) : request);
    }

    public static String error(Response response, String fallback) {
        if (!response.request().url().toString().startsWith(SITE) || !CfSolver.isChallenge(response)) return fallback;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                Activity activity = CommonActivity.INSTANCE.getActivity();
                if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) attach(activity);
            }
        });
        return MESSAGE;
    }

    private static View find(Activity activity, String name) {
        return activity.findViewById(activity.getResources().getIdentifier(name, "id", activity.getPackageName()));
    }

    private static void attach(final Activity activity) {
        View panel = find(activity, "home_loading_error");
        View label = find(activity, "result_error_text");
        final View reload = find(activity, "home_preview_reload_provider");
        if (!(panel instanceof LinearLayout) || !(label instanceof TextView) || reload == null
                || panel.findViewWithTag(MESSAGE) != null) return;
        final TextView text = (TextView) label;
        final Button button = new Button(activity);
        button.setTag(MESSAGE);
        button.setText("FilmMakinesi’ni doğrula");
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { open(activity, button, reload); }
        });
        // CloudStream reuses this error panel when the user switches providers.
        TextWatcher watcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                button.setVisibility(s.toString().contains(MESSAGE) ? View.VISIBLE : View.GONE);
            }
            public void afterTextChanged(Editable s) { }
        };
        watcher.onTextChanged(text.getText(), 0, 0, 0);
        text.addTextChangedListener(watcher);
        ((LinearLayout) panel).addView(button, 0);
    }

    private static void open(Activity activity, final Button button, final View reload) {
        final WebView page;
        try {
            page = new WebView(activity);
        } catch (RuntimeException unavailable) {
            Toast.makeText(activity, "FilmMakinesi için Android WebView açılamadı.", Toast.LENGTH_LONG).show();
            return;
        }
        page.getSettings().setJavaScriptEnabled(true);
        page.getSettings().setDomStorageEnabled(true);
        final AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("FilmMakinesi")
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
                return !url.startsWith(SITE);
            }
            @Override public void onPageFinished(WebView view, String url) {
                if (!dialog.isShowing() || !url.startsWith(SITE)) return;
                view.evaluateJavascript("!!document.querySelector('div.item-relative')",
                    new android.webkit.ValueCallback<String>() {
                        @Override public void onReceiveValue(String result) {
                            if (!"true".equals(result) || !dialog.isShowing()) return;
                            dialog.dismiss();
                            if (button.isShown()) reload.performClick();
                        }
                    });
            }
        });
        dialog.show();
        page.requestFocus();
        // Use the same navigation as FilmPlayer for the site's own pages.
        page.loadUrl(SITE, Collections.singletonMap("X-Requested-With", ""));
    }
}
