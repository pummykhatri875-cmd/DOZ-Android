package in.doz.socialorbit;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class MainActivity extends Activity {
    private static final String HOST = "doz.local";
    private static final String ORIGIN = "https://" + HOST;
    private static final int PICK = 11, SAVE = 12;
    private WebView web;
    private ValueCallback<Uri[]> chooser;
    private byte[] pendingSave;
    private String pendingName;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(17,19,45));
        getWindow().setNavigationBarColor(Color.rgb(17,19,45));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(17,19,45));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            }
            return insets;
        });
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true); // only OS picker grants file access
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest r) {
                Uri u=r.getUrl();
                if(!"https".equals(u.getScheme())||!HOST.equals(u.getHost()))return true;
                return !"/index.html".equals(u.getPath())&&!"/".equals(u.getPath());
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest r) {
                Uri u=r.getUrl();
                if(!"https".equals(u.getScheme())||!HOST.equals(u.getHost())||!"GET".equals(r.getMethod()))return blocked();
                String path=u.getPath();
                if(path==null||path.equals("/"))path="/index.html";
                String name=path.substring(1);
                String mime;
                switch(name) {
                    case "index.html": mime="text/html"; break;
                    case "app.js": case "core.js": case "xlsx.js": case "sw.js": mime="text/javascript"; break;
                    case "styles.css": mime="text/css"; break;
                    case "manifest.webmanifest": mime="application/manifest+json"; break;
                    case "icon-192.png": mime="image/png"; break;
                    case "icon-512.webp": mime="image/webp"; break;
                    default:return blocked();
                }
                try {
                    InputStream input=getAssets().open(name);
                    Map<String,String> headers=new HashMap<>();
                    headers.put("Content-Security-Policy","default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; media-src 'self' data: blob:; connect-src 'self' data: blob:; object-src 'none'; frame-src 'none'; base-uri 'none'; form-action 'none'");
                    headers.put("X-Content-Type-Options","nosniff");
                    return new WebResourceResponse(mime, (name.endsWith(".png")||name.endsWith(".webp"))?null:"UTF-8",200,"OK",headers,input);
                }catch(Exception ignored){return blocked();}
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if(chooser!=null)chooser.onReceiveValue(null);
                chooser=cb;
                Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                String[] accepted=params.getAcceptTypes();
                if(accepted!=null&&accepted.length>0&&accepted[0].contains("/"))intent.putExtra(Intent.EXTRA_MIME_TYPES,accepted);
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,params.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE);
                try { startActivityForResult(intent,PICK);return true; }
                catch(Exception e){chooser.onReceiveValue(null);chooser=null;return true;}
            }
        });
        web.addJavascriptInterface(new Bridge(),"DozNative");
        web.loadUrl(ORIGIN+"/index.html");
    }
    private WebResourceResponse blocked(){
        return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",new HashMap<>(),new ByteArrayInputStream("Blocked".getBytes(StandardCharsets.UTF_8)));
    }
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void saveFile(String name,String mime,byte[] data){
        if(pendingSave!=null){message("Finish the current export first");return;}
        pendingSave=data;pendingName=name;
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);i.putExtra(Intent.EXTRA_TITLE,name);
        try { startActivityForResult(i,SAVE); }catch(Exception e){pendingSave=null;message("File saver unavailable");}
    }
    private final class Bridge {
        @JavascriptInterface public void openExternal(String url) {
            runOnUiThread(()->{
                try{Uri u=Uri.parse(url);if(!"https".equals(u.getScheme())||u.getHost()==null)throw new IllegalArgumentException();
                    startActivity(new Intent(Intent.ACTION_VIEW,u));}
                catch(Exception e){message("Cannot open link");}
            });
        }
        @JavascriptInterface public void share(String text){runOnUiThread(()->{
            Intent intent=new Intent(Intent.ACTION_SEND);intent.setType("text/plain");intent.putExtra(Intent.EXTRA_TEXT,text);
            startActivity(Intent.createChooser(intent,"Share Social Orbit report"));
        });}
        @JavascriptInterface public void printReport(){runOnUiThread(()->{android.print.PrintManager pm=(android.print.PrintManager)getSystemService(Context.PRINT_SERVICE);pm.print("DOZ Social Orbit report",web.createPrintDocumentAdapter("DOZ Social Orbit report"),new android.print.PrintAttributes.Builder().build());});}
        @JavascriptInterface public void copy(String text){runOnUiThread(()->{
            ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("DOZ",text));
        });}
        @JavascriptInterface public void saveText(String name,String mime,String text){runOnUiThread(()->saveFile(name,mime,text.getBytes(StandardCharsets.UTF_8)));}
        @JavascriptInterface public void saveData(String name,String mime,String data){runOnUiThread(()->{
            try{int i=data.indexOf(",");if(i<0)throw new IllegalArgumentException();saveFile(name,mime,Base64.decode(data.substring(i+1),Base64.DEFAULT));}
            catch(Exception e){message("Invalid file data");}
        });}
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==PICK&&chooser!=null){
            Uri[] uris=null;
            if(resultCode==RESULT_OK&&data!=null){
                ClipData clip=data.getClipData();
                if(clip!=null){uris=new Uri[clip.getItemCount()];for(int i=0;i<uris.length;i++)uris[i]=clip.getItemAt(i).getUri();}
                else if(data.getData()!=null)uris=new Uri[]{data.getData()};
            }
            chooser.onReceiveValue(uris);chooser=null;
        }
        if(requestCode==SAVE){
            byte[] bytes=pendingSave;String name=pendingName;pendingSave=null;pendingName=null;
            if(resultCode==RESULT_OK&&data!=null&&data.getData()!=null&&bytes!=null){
                new Thread(()->{
                    try(OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new IllegalStateException();out.write(bytes);runOnUiThread(()->message("Saved "+name));}
                    catch(Exception e){runOnUiThread(()->message("Export failed"));}
                }).start();
            }
        }
    }
    @Override public void onBackPressed(){web.evaluateJavascript("window.dozGoBack && window.dozGoBack()",value->{if("false".equals(value))super.onBackPressed();});}
    @Override protected void onDestroy(){if(chooser!=null){chooser.onReceiveValue(null);chooser=null;}if(web!=null){web.removeJavascriptInterface("DozNative");web.destroy();}super.onDestroy();}
}
