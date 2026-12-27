package com.ration.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {

    private static final int SAVE_FILE = 1;
    private static final int OPEN_FILE = 2;

    private WebView webView;
    private String backupData;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            backupData = savedInstanceState.getString("backup");
        }

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        webView.addJavascriptInterface(new Backup(), "Backup");
        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("backup", backupData);
    }

    private class Backup {
        @JavascriptInterface
        public void save(final String data, final String name) {
            runOnUiThread(new Runnable() {
                public void run() {
                    backupData = data;
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/json");
                    i.putExtra(Intent.EXTRA_TITLE, name);
                    startActivityForResult(i, SAVE_FILE);
                }
            });
        }

        @JavascriptInterface
        public void open() {
            runOnUiThread(new Runnable() {
                public void run() {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(i, OPEN_FILE);
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent intent) {
        super.onActivityResult(request, result, intent);
        if (result != RESULT_OK || intent == null || intent.getData() == null) {
            return;
        }
        Uri uri = intent.getData();

        try {
            if (request == SAVE_FILE) {
                byte[] bytes = backupData.getBytes("UTF-8");
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    out.write(bytes);
                }
                js("onBackupSaved()");
            } else if (request == OPEN_FILE) {
                ByteArrayOutputStream all = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    byte[] buffer = new byte[4096];
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        all.write(buffer, 0, n);
                    }
                }
                js("onBackupLoaded(" + JSONObject.quote(all.toString("UTF-8")) + ")");
            }
        } catch (Exception e) {
            js("onBackupError()");
        }
    }

    private void js(String code) {
        webView.evaluateJavascript(code, null);
    }
}
