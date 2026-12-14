package cat.patinet.registre;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.webkit.WebViewAssetLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Pantalla principal: mostra l'app web (assets/www) dins un WebView
 * i li dona accés al GPS en segon pla a través de l'objecte JavaScript "AndroidGPS".
 */
public class MainActivity extends Activity {
    private static final int REQ_FILE = 10;
    private static final int REQ_PERM = 11;
    private static final String START_URL = "https://appassets.androidplatform.net/assets/www/index.html";
    private static final String LEAFLET = "https://unpkg.com/leaflet@1.9.4/dist/";

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setGeolocationEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                String url = req.getUrl().toString();
                if (url.startsWith(LEAFLET)) { // Leaflet va dins l'APK: el mapa s'obre sense haver-lo de baixar
                    String name = url.substring(url.lastIndexOf('/') + 1);
                    try {
                        InputStream is = getAssets().open("www/lib/" + name);
                        return new WebResourceResponse(name.endsWith(".css") ? "text/css" : "application/javascript", "utf-8", is);
                    } catch (IOException e) {
                        return null;
                    }
                }
                return loader.shouldInterceptRequest(req.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if ("appassets.androidplatform.net".equals(u.getHost())) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) {
                }
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, false);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(i, "Tria la còpia de seguretat"), REQ_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        web.addJavascriptInterface(new Bridge(), "AndroidGPS");
        askPermissions();
        if (savedInstanceState == null) web.loadUrl(START_URL);
        else web.restoreState(savedInstanceState);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    private void askPermissions() {
        List<String> need = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            need.add(Manifest.permission.ACCESS_FINE_LOCATION);
            need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), REQ_PERM);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_PERM && web != null) {
            web.evaluateJavascript("window.onNativePerm && window.onNativePerm()", null);
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == REQ_FILE && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else moveTaskToBack(true); // no tanca l'app: la gravació continua
    }

    /** Funcions que l'app web pot cridar: window.AndroidGPS.xxx() */
    private class Bridge {
        @JavascriptInterface
        public boolean hasLocation() {
            return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        }

        @JavascriptInterface
        public void requestLocation() {
            runOnUiThread(MainActivity.this::askPermissions);
        }

        /** Comença (fresh = true) o reprèn (fresh = false) la gravació en segon pla. */
        @JavascriptInterface
        public boolean start(boolean fresh) {
            if (!hasLocation()) {
                requestLocation();
                return false;
            }
            if (fresh) TrackStore.clear(MainActivity.this);
            try {
                startForegroundService(new Intent(MainActivity.this, TrackService.class));
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public void stop() {
            stopService(new Intent(MainActivity.this, TrackService.class));
            TrackStore.clear(MainActivity.this);
        }

        @JavascriptInterface
        public boolean isRunning() {
            return TrackService.running;
        }

        /** Punts gravats a partir de la posició indicada, en format JSON. */
        @JavascriptInterface
        public String points(int from) {
            return TrackStore.since(MainActivity.this, from);
        }

        /** Desa un fitxer a la carpeta Baixades del mòbil. */
        @JavascriptInterface
        public String saveFile(String name, String mime, String content) {
            try {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Downloads.DISPLAY_NAME, name);
                v.put(MediaStore.Downloads.MIME_TYPE, mime);
                v.put(MediaStore.Downloads.IS_PENDING, 1);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri == null) {
                    v.put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream");
                    uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                }
                if (uri == null) return "No s’ha pogut crear el fitxer";
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) return "No s’ha pogut escriure el fitxer";
                    os.write(content.getBytes(StandardCharsets.UTF_8));
                }
                v.clear();
                v.put(MediaStore.Downloads.IS_PENDING, 0);
                getContentResolver().update(uri, v, null, null);
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Desat a Baixades: " + name, Toast.LENGTH_LONG).show());
                return "ok";
            } catch (Exception e) {
                return "Error: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public boolean batteryOptimized() {
            PowerManager pm = getSystemService(PowerManager.class);
            return !pm.isIgnoringBatteryOptimizations(getPackageName());
        }

        @JavascriptInterface
        public void batterySettings() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + getPackageName())));
                } catch (Exception e) {
                    try {
                        startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    } catch (Exception ignored) {
                    }
                }
            });
        }

        @JavascriptInterface
        public String version() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) {
                return "";
            }
        }
    }
}
