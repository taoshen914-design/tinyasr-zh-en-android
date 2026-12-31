package com.taoge.tinyasr;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import java.util.Locale;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private static final int REQ_FILE = 1;
    private static final int REQ_MIC = 2;

    // Native recording state (WebView getUserMedia fails on some phones
    // with "Could not start audio source" even when permission is granted).
    private volatile boolean recording = false;
    private volatile boolean pendingStart = false;
    private Thread recThread;
    private AudioRecord audioRecord;
    private File recFile;
    private volatile int recSampleRate = 16000;
    private volatile long recBytes = 0;
    private volatile int recPeak = 0;
    private volatile String recError = "";
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;

    public class Bridge {
        @JavascriptInterface
        public String startRecord() {
            if (recording) return "already";
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                pendingStart = true;
                runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC));
                return "need_permission";
            }
            return startNative();
        }

        @JavascriptInterface
        public String stopRecord() {
            if (!recording && recThread == null) return "error:not recording";
            recording = false;
            try {
                if (audioRecord != null) {
                    try { audioRecord.stop(); } catch (Exception ignored) {}
                }
                if (recThread != null) recThread.join(3000);
            } catch (Exception ignored) {}
            recThread = null;
            if (recBytes < recSampleRate * 2L * 3 / 10) {
                return "error:录音太短或没录到声音（" + recBytes + " 字节）" + (recError.isEmpty() ? "" : " " + recError);
            }
            return "ok:" + recBytes + ":" + recSampleRate;
        }

        @JavascriptInterface
        public String speak(String text, String lang) {
            try {
                if (tts == null) {
                    tts = new TextToSpeech(MainActivity.this, st -> ttsReady = st == TextToSpeech.SUCCESS);
                    return "init";
                }
                if (!ttsReady) return "init";
                tts.setLanguage("zh".equals(lang) ? Locale.CHINESE : Locale.US);
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tinyasr");
                return "ok";
            } catch (Exception e) { return "error"; }
        }

        @JavascriptInterface
        public String status() {
            // seconds:peak(0-100)
            double sec = recSampleRate > 0 ? recBytes / 2.0 / recSampleRate : 0;
            return sec + ":" + recPeak;
        }
    }

    private String startNative() {
        recError = "";
        recBytes = 0;
        recPeak = 0;
        int[] rates = {16000, 48000, 44100};
        int[] sources = {MediaRecorder.AudioSource.VOICE_RECOGNITION,
                         MediaRecorder.AudioSource.MIC,
                         MediaRecorder.AudioSource.DEFAULT};
        AudioRecord ar = null;
        int chosenRate = 0;
        String lastErr = "";
        outer:
        for (int rate : rates) {
            for (int src : sources) {
                try {
                    int min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT);
                    if (min <= 0) { lastErr = "minBuffer=" + min; continue; }
                    AudioRecord cand = new AudioRecord(src, rate, AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT, Math.max(min, rate));
                    if (cand.getState() == AudioRecord.STATE_INITIALIZED) {
                        ar = cand; chosenRate = rate; break outer;
                    }
                    lastErr = "state=" + cand.getState() + " src=" + src + " rate=" + rate;
                    cand.release();
                } catch (Exception e) {
                    lastErr = String.valueOf(e.getMessage());
                }
            }
        }
        if (ar == null) return "error:原生录音初始化失败 " + lastErr;
        audioRecord = ar;
        recSampleRate = chosenRate;
        recFile = new File(getCacheDir(), "recording.pcm");
        recording = true;
        recThread = new Thread(() -> {
            FileOutputStream out = null;
            try {
                out = new FileOutputStream(recFile, false);
                audioRecord.startRecording();
                if (audioRecord.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                    recError = "录音状态异常";
                    recording = false;
                    return;
                }
                byte[] buf = new byte[4096];
                while (recording) {
                    int n = audioRecord.read(buf, 0, buf.length);
                    if (n > 0) {
                        out.write(buf, 0, n);
                        out.flush();
                        recBytes += n;
                        int peak = 0;
                        for (int i = 0; i + 1 < n; i += 2) {
                            int v = (buf[i] & 0xff) | (buf[i + 1] << 8);
                            if (v > 32767) v -= 65536;
                            int a = Math.abs(v);
                            if (a > peak) peak = a;
                        }
                        recPeak = Math.min(100, peak * 100 / 32768);
                    } else if (n < 0) {
                        recError = "read=" + n;
                        break;
                    }
                }
            } catch (Exception e) {
                recError = String.valueOf(e.getMessage());
            } finally {
                recording = false;
                try { if (out != null) out.close(); } catch (Exception ignored) {}
                try { audioRecord.release(); } catch (Exception ignored) {}
            }
        }, "tinyasr-rec");
        recThread.start();
        return "ok:" + chosenRate;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC && pendingStart) {
            pendingStart = false;
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (web != null) {
                web.evaluateJavascript(granted ? "window.nativeStartAgain&&window.nativeStartAgain()"
                        : "window.nativeDenied&&window.nativeDenied()", null);
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!"tinyasr.local".equals(uri.getHost())) {
                    return new WebResourceResponse("text/plain", "utf-8", null);
                }
                String path = uri.getPath();
                if (path == null || path.equals("/")) path = "/index.html";
                String name = path.substring(1);
                Map<String, String> headers = new HashMap<>();
                headers.put("Access-Control-Allow-Origin", "*");
                headers.put("Cache-Control", "no-store");
                if (name.equals("recording.pcm")) {
                    try {
                        File f = new File(getCacheDir(), "recording.pcm");
                        return new WebResourceResponse("application/octet-stream", null, 200, "OK",
                                headers, new FileInputStream(f));
                    } catch (Exception e) {
                        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, null);
                    }
                }
                String mime = "application/octet-stream";
                if (name.endsWith(".html")) mime = "text/html";
                else if (name.endsWith(".wasm")) mime = "application/wasm";
                else if (name.endsWith(".txt")) mime = "text/plain";
                try {
                    InputStream in = getAssets().open(name);
                    return new WebResourceResponse(mime, "utf-8", 200, "OK", headers, in);
                } catch (Exception e) {
                    return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, null);
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("audio/*");
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                try {
                    startActivityForResult(Intent.createChooser(intent, "选择音频文件"), REQ_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl("https://tinyasr.local/index.html");
    }

    @Override
    protected void onDestroy() {
        recording = false;
        if (tts != null) { try { tts.stop(); tts.shutdown(); } catch (Exception ignored) {} }
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
