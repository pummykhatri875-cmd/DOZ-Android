package in.doz.seoorbit;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import java.io.ByteArrayOutputStream;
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
import java.net.URL;
import java.net.IDN;
import java.net.InetAddress;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.HttpURLConnection;
import java.nio.charset.Charset;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final String HOST = "seo.doz.local";
    private static final String ORIGIN = "https://" + HOST;
    private static final int PICK = 11, SAVE = 12;
    private WebView web;
    private ValueCallback<Uri[]> chooser;
    private byte[] pendingSave;
    private String pendingName;
    private volatile boolean bootReady=false, bootFailed=false;
    private final ExecutorService network=Executors.newSingleThreadExecutor();
    private final AtomicBoolean scanning=new AtomicBoolean(false);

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
        // CI can inspect the UI only through authorized adb; disable WebView debugging on ordinary launches.
        WebView.setWebContentsDebuggingEnabled((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0 && getIntent().getBooleanExtra("doz_ci_test",false));
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(17,19,45));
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
                return blocked();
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
        try (InputStream in=getAssets().open("index.html"); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buffer=new byte[8192];int n;
            while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            String html=new String(out.toByteArray(),StandardCharsets.UTF_8);
            Log.i("SeoOrbitBoot","Loading packaged workspace");
            web.loadDataWithBaseURL(ORIGIN+"/index.html",html,"text/html","UTF-8",ORIGIN+"/index.html");
            web.postDelayed(()->{
                if(!bootReady&&!bootFailed) {
                    Log.e("SeoOrbitBoot","Workspace did not signal ready");
                    message("Workspace is taking longer than expected. Reopen the app if needed.");
                }
            },15000);
        } catch(Exception e){
            Log.e("SeoOrbitBoot","Unable to read packaged workspace",e);
            web.loadDataWithBaseURL(ORIGIN+"/index.html","<html><body><h1>SEO Orbit</h1><p>Workspace files could not be opened. Reinstall the verified APK.</p></body></html>","text/html","UTF-8",null);
        }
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
        @JavascriptInterface public void scan(String token,String url,String mode) {
            if(token==null||token.length()>150||url==null||url.length()>2000||!("audit".equals(mode)||"link".equals(mode)))return;
            if(!scanning.compareAndSet(false,true)){finishNetwork(token,errorJson("A network check is already running."));return;}
            network.execute(()->{
                JSONObject result;
                try {
                    long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(52);
                    result=fetchPublic(url,1600000,deadline,true);
                    if("audit".equals(mode)&&result.optInt("status")>=200&&result.optInt("status")<300){
                        URL u=new URL(result.getString("url"));String origin="https://"+u.getHost();
                        int robotsStatus=0,sitemapStatus=0;String sitemap=origin+"/sitemap.xml";
                        try{
                            JSONObject r=fetchPublic(origin+"/robots.txt",120000,deadline,false);robotsStatus=r.optInt("status");
                            if(robotsStatus==200){
                                for(String line:r.optString("html").split("\r?\n")){
                                    if(line.toLowerCase(Locale.ROOT).startsWith("sitemap:")){
                                        String candidate=line.substring(8).trim();
                                        try{URL q=new URL(candidate);if(q.getProtocol().equals("https")&&q.getHost().equalsIgnoreCase(u.getHost())){sitemap=q.toString();break;}}catch(Exception ignored){}
                                    }
                                }
                            }
                        }catch(Exception ignored){}
                        try{sitemapStatus=fetchPublic(sitemap,8192,deadline,false).optInt("status");}catch(Exception ignored){}
                        result.put("robotsStatus",robotsStatus);result.put("sitemapStatus",sitemapStatus);result.put("sitemapUrl",sitemap);
                    }
                }catch(Exception e){result=errorJson(e.getMessage()==null?"Website could not be reached.":e.getMessage());}
                scanning.set(false);finishNetwork(token,result);
            });
        }
        @JavascriptInterface public void ready(){if(!bootFailed){bootReady=true;Log.i("SeoOrbitBoot","Workspace rendered");}}
        @JavascriptInterface public void bootError(){bootFailed=true;Log.e("SeoOrbitBoot","Workspace initialization failed");}

        @JavascriptInterface public void openExternal(String url) {
            runOnUiThread(()->{
                try{Uri u=Uri.parse(url);if(!"https".equals(u.getScheme())||u.getHost()==null)throw new IllegalArgumentException();
                    startActivity(new Intent(Intent.ACTION_VIEW,u));}
                catch(Exception e){message("Cannot open link");}
            });
        }
        @JavascriptInterface public void share(String text){runOnUiThread(()->{
            Intent intent=new Intent(Intent.ACTION_SEND);intent.setType("text/plain");intent.putExtra(Intent.EXTRA_TEXT,text);
            startActivity(Intent.createChooser(intent,"Share SEO Orbit report"));
        });}
        @JavascriptInterface public void printReport(){runOnUiThread(()->{android.print.PrintManager pm=(android.print.PrintManager)getSystemService(Context.PRINT_SERVICE);pm.print("DOZ SEO Orbit report",web.createPrintDocumentAdapter("DOZ SEO Orbit report"),new android.print.PrintAttributes.Builder().build());});}
        @JavascriptInterface public void copy(String text){runOnUiThread(()->{
            ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("DOZ",text));
        });}
        @JavascriptInterface public void saveText(String name,String mime,String text){runOnUiThread(()->saveFile(name,mime,text.getBytes(StandardCharsets.UTF_8)));}
        @JavascriptInterface public void saveData(String name,String mime,String data){runOnUiThread(()->{
            try{int i=data.indexOf(",");if(i<0)throw new IllegalArgumentException();saveFile(name,mime,Base64.decode(data.substring(i+1),Base64.DEFAULT));}
            catch(Exception e){message("Invalid file data");}
        });}
    }
    private JSONObject errorJson(String message){JSONObject r=new JSONObject();try{r.put("error",message);}catch(Exception ignored){}return r;}
    private void finishNetwork(String token,JSONObject data){
        runOnUiThread(()->{if(web!=null&&!isFinishing())web.evaluateJavascript("window.seoNetworkResult && window.seoNetworkResult("+JSONObject.quote(token)+",JSON.parse("+JSONObject.quote(data.toString())+"))",null);});
    }
    private boolean publicAddress(InetAddress a){
        if(a.isAnyLocalAddress()||a.isLoopbackAddress()||a.isLinkLocalAddress()||a.isSiteLocalAddress()||a.isMulticastAddress())return false;
        byte[] b=a.getAddress();
        if(a instanceof Inet4Address){
            int x=b[0]&255,y=b[1]&255;
            return x!=0&&x!=10&&x!=127&&x<224&&!(x==100&&y>=64&&y<=127)&&!(x==169&&y==254)&&!(x==172&&y>=16&&y<=31)&&!(x==192&&(y==0||y==168||y==2))&&!(x==198&&(y==18||y==19||y==51))&&!(x==203&&y==0);
        }
        if(a instanceof Inet6Address){
            int x=b[0]&255,y=b[1]&255;
            // Allow global unicast only; block private/ULA, mapped, link-local and reserved ranges.
            return (x&0xe0)==0x20 && !(x==0x20&&y==0x01&&b[2]==0x0d&&(b[3]&255)==0xb8);
        }
        return false;
    }
    private URL checkedUrl(String raw)throws Exception{
        URL u=new URL(raw);
        if(!"https".equalsIgnoreCase(u.getProtocol())||u.getUserInfo()!=null||u.getHost()==null||u.getHost().isEmpty()||(u.getPort()!=-1&&u.getPort()!=443))throw new Exception("Only public HTTPS URLs on the default port are supported.");
        String host=IDN.toASCII(u.getHost()).toLowerCase(Locale.ROOT);
        if(!host.contains(".")||host.matches("[0-9.]+")||host.endsWith(".local")||host.endsWith(".localhost")||host.endsWith(".internal"))throw new Exception("Enter a public website domain, not a private network address.");
        InetAddress[] addresses=InetAddress.getAllByName(host);
        if(addresses.length==0)throw new Exception("Website hostname did not resolve.");
        for(InetAddress a:addresses)if(!publicAddress(a))throw new Exception("Private or reserved network destinations are blocked.");
        return u;
    }
    private JSONObject fetchPublic(String raw,int limit,long deadline,boolean requireHtml)throws Exception{
        long started=System.nanoTime();URL url=checkedUrl(raw);
        for(int hop=0;hop<4;hop++){
            long remain=java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime());
            if(remain<500)throw new Exception("Network deadline exceeded.");
            HttpsURLConnection conn=(HttpsURLConnection)url.openConnection();
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout((int)Math.min(7500,remain));conn.setReadTimeout((int)Math.min(8500,remain));
            conn.setRequestMethod("GET");conn.setUseCaches(false);
            conn.setRequestProperty("User-Agent","DOZ-SEO-Orbit/1.0 (user-initiated page audit)");
            conn.setRequestProperty("Accept",requireHtml?"text/html,application/xhtml+xml;q=0.9,*/*;q=0.1":"text/plain,application/xml,text/xml,*/*;q=0.5");
            try{
                int status=conn.getResponseCode();
                if(status==301||status==302||status==303||status==307||status==308){
                    String location=conn.getHeaderField("Location");if(location==null||hop==3)throw new Exception("Redirect chain exceeded the limit.");
                    url=checkedUrl(new URL(url,location).toString());continue;
                }
                JSONObject r=new JSONObject();r.put("url",url.toString());r.put("status",status);r.put("xRobots",conn.getHeaderField("X-Robots-Tag")==null?"":conn.getHeaderField("X-Robots-Tag"));
                String type=conn.getContentType()==null?"":conn.getContentType();
                if(status<200||status>=300){r.put("html","");return r;}
                if(requireHtml&&!type.isEmpty()&&!type.toLowerCase(Locale.ROOT).contains("text/html")&&!type.toLowerCase(Locale.ROOT).contains("application/xhtml+xml"))throw new Exception("The URL did not return an HTML webpage.");
                ByteArrayOutputStream out=new ByteArrayOutputStream();boolean truncated=false;
                try(InputStream in=conn.getInputStream()){
                    byte[] buf=new byte[8192];int count,total=0;
                    while((count=in.read(buf))!=-1){
                        if(System.nanoTime()>deadline)throw new Exception("Network deadline exceeded.");
                        int keep=Math.min(count,limit-total);if(keep>0)out.write(buf,0,keep);total+=keep;
                        if(keep<count){truncated=true;break;}
                    }
                }
                Charset charset=StandardCharsets.UTF_8;
                for(String x:type.split(";")){String v=x.trim();if(v.toLowerCase(Locale.ROOT).startsWith("charset=")){try{charset=Charset.forName(v.substring(8).replace("\"","").trim());}catch(Exception ignored){}}}
                r.put("html",new String(out.toByteArray(),charset));r.put("truncated",truncated);r.put("durationMs",java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-started));return r;
            }finally{conn.disconnect();}
        }
        throw new Exception("Unable to retrieve page.");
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
    @Override protected void onDestroy(){if(chooser!=null){chooser.onReceiveValue(null);chooser=null;}network.shutdownNow();if(web!=null){web.removeJavascriptInterface("DozNative");web.destroy();web=null;}super.onDestroy();}
}
