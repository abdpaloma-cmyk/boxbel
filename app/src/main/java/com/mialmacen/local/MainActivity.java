package com.mialmacen.local;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.google.android.gms.tasks.Task;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.ImageLabel;
import com.google.mlkit.vision.label.ImageLabeler;
import com.google.mlkit.vision.label.ImageLabeling;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class MainActivity extends Activity {
    private static final int PICK_IMAGE = 401;
    private WebView webView;
    private ValueCallback<Uri[]> pendingFile;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        webView.addJavascriptInterface(new MlKitBridge(), "MiAlmacenMLKit");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (pendingFile != null) pendingFile.onReceiveValue(null);
                pendingFile = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                try { startActivityForResult(Intent.createChooser(intent, "Elige o toma una foto"), PICK_IMAGE); return true; }
                catch (Exception error) { pendingFile = null; return false; }
            }
        });
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE && pendingFile != null) {
            Uri[] result = resultCode == RESULT_OK && data != null && data.getData() != null ? new Uri[]{data.getData()} : null;
            pendingFile.onReceiveValue(result); pendingFile = null;
        }
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack(); else super.onBackPressed();
    }

    private final class MlKitBridge {
        @JavascriptInterface public boolean isAvailable() { return true; }

        @JavascriptInterface public void analyzeImage(String dataUrl, String requestId) {
            try {
                int comma = dataUrl.indexOf(',');
                String encoded = comma >= 0 ? dataUrl.substring(comma + 1) : dataUrl;
                byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bitmap == null) { sendError(requestId, "No se pudo abrir la imagen."); return; }
                InputImage image = InputImage.fromBitmap(bitmap, 0);
                ImageLabeler labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS);
                TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
                BarcodeScannerOptions options = new BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build();
                BarcodeScanner scanner = BarcodeScanning.getClient(options);
                JSONObject output = new JSONObject();
                output.put("ok", true);
                AtomicInteger remaining = new AtomicInteger(3);
                Task<List<ImageLabel>> labelTask = labeler.process(image);
                labelTask.addOnSuccessListener(labels -> {
                    JSONArray array = new JSONArray();
                    for (ImageLabel label : labels) { JSONObject item = new JSONObject(); item.put("text", label.getText()); item.put("confidence", label.getConfidence()); array.put(item); }
                    put(output, "labels", array);
                }).addOnFailureListener(error -> put(output, "labels", new JSONArray()))
                  .addOnCompleteListener(task -> finishPart(remaining, output, requestId, labeler, recognizer, scanner, bitmap));
                Task<Text> textTask = recognizer.process(image);
                textTask.addOnSuccessListener(text -> put(output, "text", text.getText()))
                        .addOnFailureListener(error -> put(output, "text", ""))
                        .addOnCompleteListener(task -> finishPart(remaining, output, requestId, labeler, recognizer, scanner, bitmap));
                Task<List<Barcode>> barcodeTask = scanner.process(image);
                barcodeTask.addOnSuccessListener(codes -> {
                    JSONArray array = new JSONArray();
                    for (Barcode code : codes) { JSONObject item = new JSONObject(); item.put("rawValue", code.getRawValue() == null ? "" : code.getRawValue()); item.put("format", code.getFormat()); array.put(item); }
                    put(output, "barcodes", array);
                }).addOnFailureListener(error -> put(output, "barcodes", new JSONArray()))
                  .addOnCompleteListener(task -> finishPart(remaining, output, requestId, labeler, recognizer, scanner, bitmap));
            } catch (Exception error) { sendError(requestId, "No se pudo analizar la foto."); }
        }
    }

    private void put(JSONObject target, String key, Object value) { synchronized (target) { try { target.put(key, value); } catch (Exception ignored) {} } }
    private void finishPart(AtomicInteger remaining, JSONObject output, String requestId, ImageLabeler labeler, TextRecognizer recognizer, BarcodeScanner scanner, Bitmap bitmap) {
        if (remaining.decrementAndGet() != 0) return;
        labeler.close(); recognizer.close(); scanner.close(); bitmap.recycle();
        runOnUiThread(() -> { if (webView != null) webView.evaluateJavascript("window.onMiAlmacenMLKitResult && window.onMiAlmacenMLKitResult(" + JSONObject.quote(requestId) + "," + output.toString() + ")", null); });
    }
    private void sendError(String requestId, String message) {
        JSONObject result = new JSONObject(); try { result.put("ok", false); result.put("error", message); } catch (Exception ignored) {}
        runOnUiThread(() -> { if (webView != null) webView.evaluateJavascript("window.onMiAlmacenMLKitResult && window.onMiAlmacenMLKitResult(" + JSONObject.quote(requestId) + "," + result.toString() + ")", null); });
    }
}
