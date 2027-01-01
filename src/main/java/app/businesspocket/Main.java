package app.businesspocket;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintManager;
import android.webkit.*;
import android.graphics.Color;

public class Main extends Activity {
    private WebView view;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(16,69,56));
        view = new WebView(this);
        setContentView(view);
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        view.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r){ return true; }
        });
        view.addJavascriptInterface(new Object(){
            @JavascriptInterface public void printReceipt(){
                runOnUiThread(() -> ((PrintManager)getSystemService(PRINT_SERVICE))
                    .print("BusinessPocket",view.createPrintDocumentAdapter("BusinessPocket"),null));
            }
            @JavascriptInterface public void updates(){
                runOnUiThread(() -> startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/modiammar6-gif/BusinessPocket/releases"))));
            }
        },"Pocket");
        view.loadUrl("file:///android_asset/index.html");
    }
    @Override public void onBackPressed(){
        view.evaluateJavascript("back()", result -> { if (!"true".equals(result)) moveTaskToBack(true); });
    }
}
