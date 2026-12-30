package com.firetv.tv;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.http.SslError;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import androidx.webkit.*;
import com.firetv.common.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;

public class MainActivity extends Activity {
 private static final String HOME="https://seeyou.tube/";
 private final AtomicInteger blocked=new AtomicInteger();
 private FrameLayout panel;private WebView web;private View full;
 private WebChromeClient.CustomViewCallback fullCallback;
 private boolean tv,early=false,remoteBusy=false,loading=false;
 private volatile String current=HOME;
 private String shields="",navigation="";
 private ScriptHandler shieldHandler,navHandler;
 private long lastMove=0; private int pageGeneration=0;
 private boolean local(String u){return u!=null&&u.startsWith("https://")&&Shields.suffix(Shields.host(u),"seeyou.tube");}
 private void say(String s){Ui.toast(this,s);}
 private String asset(String name){try(InputStream in=getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}catch(IOException e){return "";}}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  UiModeManager m=(UiModeManager)getSystemService(UI_MODE_SERVICE);
  tv=(m!=null&&m.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION)||getPackageManager().hasSystemFeature("android.software.leanback")||!getPackageManager().hasSystemFeature("android.hardware.touchscreen");
  if(tv)Ui.setup(this);else{getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);}
  panel=new FrameLayout(this);panel.setBackgroundColor(0xff101722);setContentView(panel);
  web=new WebView(this);web.setBackgroundColor(0xff101722);web.setFocusable(true);web.setFocusableInTouchMode(true);
  panel.addView(web,new FrameLayout.LayoutParams(-1,-1));
  shields=asset("shields.js");navigation=asset("navigation.js");configure();
  if(Budget.cache(this)>20*1048576L){web.clearCache(true);Budget.trim(this,20);}
  if(b==null||web.restoreState(b)==null)web.loadUrl(HOME);
  web.requestFocus();
 }
 private WebResourceResponse empty(){return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
 private void configure(){
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setTextZoom(tv?130:100);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
  CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  HashSet<String> origins=new HashSet<>(Arrays.asList("https://seeyou.tube","https://*.seeyou.tube"));
  if(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
    try{if(!shields.isEmpty())shieldHandler=WebViewCompat.addDocumentStartJavaScript(web,shields,origins);
        if(tv&&!navigation.isEmpty())navHandler=WebViewCompat.addDocumentStartJavaScript(web,navigation,origins);
        early=true;
    }catch(RuntimeException ignored){}
  }
  if(WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)&&WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)){
    try{ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(new ServiceWorkerClientCompat(){@Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){if(Shields.block(r.getUrl().toString())){blocked.incrementAndGet();return empty();}return null;}});}catch(RuntimeException ignored){}
  }
  web.setWebViewClient(new WebViewClient(){
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){if(Shields.block(r.getUrl().toString())){blocked.incrementAndGet();return empty();}return null;}
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    String u=r.getUrl().toString();
    if(!r.isForMainFrame())return Shields.block(u)||(!Shields.allowed(u)&&!u.startsWith("blob:")&&!u.startsWith("about:"));
    if(!Shields.allowed(u)||!u.startsWith("https://")||Shields.block(u)){blocked.incrementAndGet();return true;}
    if(local(u)||Shields.auth(u)||Shields.sameSite(current,u))return false;
    if(r.hasGesture())new AlertDialog.Builder(MainActivity.this).setTitle("Abrir link externo?").setMessage(Shields.host(u)).setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(a,b)->v.loadUrl(u)).show();
    else blocked.incrementAndGet();return true;
   }
   @Override public void onPageStarted(WebView v,String u,Bitmap b){current=u;pageGeneration++;remoteBusy=false;loading=true;}
   @Override public void onPageFinished(WebView v,String u){loading=false;if(local(u)){if(!shields.isEmpty())v.evaluateJavascript(shields,null);if(tv&&!navigation.isEmpty())v.evaluateJavascript(navigation,null);}CookieManager.getInstance().flush();}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();say("Conexão insegura bloqueada");}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){loading=false;say("Não foi possível conectar ao SeeYou. Volte e tente novamente.");}}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){if(Build.VERSION.SDK_INT>=26){say("A página foi reiniciada para liberar memória.");panel.removeView(v);shieldHandler=null;navHandler=null;v.destroy();web=null;recreate();return true;}return false;}
  });
  web.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onCreateWindow(WebView w,boolean d,boolean g,Message m){blocked.incrementAndGet();return false;}
   @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
   @Override public void onShowCustomView(View v,CustomViewCallback cb){if(full!=null){cb.onCustomViewHidden();return;}full=v;fullCallback=cb;panel.addView(v,new FrameLayout.LayoutParams(-1,-1));v.requestFocus();}
   @Override public void onHideCustomView(){hideFull();}
  });
  web.setDownloadListener((u,a,c,m,l)->say("Downloads automáticos bloqueados"));
 }
 private boolean keyboardVisible(){
  if(Build.VERSION.SDK_INT>=30){WindowInsets in=getWindow().getDecorView().getRootWindowInsets();if(in!=null&&in.isVisible(WindowInsets.Type.ime()))return true;}
  Rect r=new Rect();getWindow().getDecorView().getWindowVisibleDisplayFrame(r);android.util.DisplayMetrics dm=new android.util.DisplayMetrics();getWindowManager().getDefaultDisplay().getRealMetrics(dm);return dm.heightPixels-r.height()>Ui.dp(this,150);
 }
 private void hideFull(){if(full==null)return;panel.removeView(full);full=null;if(fullCallback!=null){fullCallback.onCustomViewHidden();fullCallback=null;}if(web!=null)web.requestFocus();}
 private void back(){if(full!=null){hideFull();return;}if(web==null)return;if(web.canGoBack()){web.goBack();return;}if(!HOME.equals(current)){web.loadUrl(HOME);return;}finish();}
 private void nativeKey(int k){if(web==null)return;long t=SystemClock.uptimeMillis();web.dispatchKeyEvent(new KeyEvent(t,t,KeyEvent.ACTION_DOWN,k,0));web.dispatchKeyEvent(new KeyEvent(t,t+1,KeyEvent.ACTION_UP,k,0));}
 private void direction(int key,String dir){
  long now=SystemClock.elapsedRealtime();if(remoteBusy||now-lastMove<90||web==null)return;lastMove=now;remoteBusy=true;int gen=pageGeneration;
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.move('"+dir+"') : false",r->{if(gen!=pageGeneration)return;remoteBusy=false;if(!"true".equals(r))nativeKey(key);});
 }
 private void select(){
  if(web==null)return;int gen=pageGeneration;
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.target() : null",r->{
   if(web==null||gen!=pageGeneration)return;
   try{
    JSONObject o=new JSONObject(r);float x=(float)o.getDouble("x")*web.getWidth(),y=(float)o.getDouble("y")*web.getHeight();
    if(x<0||y<0||x>web.getWidth()||y>web.getHeight()){nativeKey(KeyEvent.KEYCODE_DPAD_CENTER);return;}
    long t=SystemClock.uptimeMillis();MotionEvent a=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,y,0),b=MotionEvent.obtain(t,t+40,MotionEvent.ACTION_UP,x,y,0);
    web.dispatchTouchEvent(a);web.dispatchTouchEvent(b);a.recycle();b.recycle();
    if(o.optBoolean("editable"))web.postDelayed(()->{if(web!=null){web.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(web,InputMethodManager.SHOW_IMPLICIT);}},100);
   }catch(Exception e){nativeKey(KeyEvent.KEYCODE_DPAD_CENTER);}
  });
 }
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int k=e.getKeyCode();if(web==null)return super.dispatchKeyEvent(e);
  if(k==KeyEvent.KEYCODE_BACK){if(keyboardVisible())return super.dispatchKeyEvent(e);if(e.getAction()==KeyEvent.ACTION_UP)back();return true;}
  if(!tv||full!=null||keyboardVisible()||!local(current))return super.dispatchKeyEvent(e);
  String dir=k==KeyEvent.KEYCODE_DPAD_UP?"up":k==KeyEvent.KEYCODE_DPAD_DOWN?"down":k==KeyEvent.KEYCODE_DPAD_LEFT?"left":k==KeyEvent.KEYCODE_DPAD_RIGHT?"right":null;
  if(dir!=null){if(e.getAction()==KeyEvent.ACTION_DOWN)direction(k,dir);return true;}
  if(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER){if(e.getAction()==KeyEvent.ACTION_UP)select();return true;}
  return super.dispatchKeyEvent(e);
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(web!=null)web.saveState(b);}
 @Override protected void onPause(){super.onPause();CookieManager.getInstance().flush();}
 @Override protected void onDestroy(){hideFull();if(shieldHandler!=null)shieldHandler.remove();if(navHandler!=null)navHandler.remove();if(web!=null){web.stopLoading();panel.removeView(web);web.destroy();web=null;}super.onDestroy();}
}
