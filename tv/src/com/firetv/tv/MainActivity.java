package com.firetv.tv;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.http.SslError;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.*;
import com.firetv.common.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;

public class MainActivity extends Activity {
 private static final String HOME="https://seeyou.tube/";
 private final AtomicInteger blocked=new AtomicInteger();
 private LinearLayout root, toolbar, results;
 private FrameLayout panel;
 private WebView web;
 private Cursor cursor;
 private TextView initial, modeButton, status, matches;
 private View full;
 private WebChromeClient.CustomViewCallback fullCallback;
 private boolean tv,pointer,early=false,searching=false;
 private volatile String current=HOME;
 private String script="";
 private ScriptHandler shield;
 private int zoom=115;
 private boolean longBack;
 private int dp(float n){return Ui.dp(this,n);}
 private void say(String s){Ui.toast(this,s);}
 private boolean local(String u){return u.startsWith("https://")&&Shields.suffix(Shields.host(u),"seeyou.tube");}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  UiModeManager m=(UiModeManager)getSystemService(UI_MODE_SERVICE);
  tv=(m!=null&&m.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION)||getPackageManager().hasSystemFeature("android.software.leanback")||!getPackageManager().hasSystemFeature("android.hardware.touchscreen");
  pointer=tv; zoom=getPreferences(0).getInt("zoom",tv?115:100);
  if(tv)Ui.setup(this); else {getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);}
  root=Ui.col(this);root.setBackgroundColor(0xff101722);setContentView(root);
  toolbar=Ui.row(this);Ui.pad(toolbar,5);toolbar.setGravity(Gravity.CENTER_VERTICAL);root.addView(toolbar,Ui.lp(-1,dp(tv?55:48)));
  initial=Ui.button(this,"TV • Início",tv?18:13,()->home());toolbar.addView(initial,Ui.weight(0,-1,1.1f));
  add("Ao vivo",()->live());add("Buscar",()->search());modeButton=add(pointer?"Cursor":"Foco",()->toggle());add("Menu",()->menu());
  status=Ui.text(this,"",12,false);status.setPadding(dp(12),dp(3),dp(12),dp(4));root.addView(status);status.setVisibility(View.GONE);
  results=Ui.row(this);results.setGravity(Gravity.CENTER_VERTICAL);root.addView(results,Ui.lp(-1,dp(42)));results.setVisibility(View.GONE);
  matches=Ui.text(this,"Ocorrências",14,true);results.addView(matches,Ui.weight(0,-1,1));
  results.addView(Ui.button(this,"Anterior",14,()->web.findNext(false)),Ui.lp(dp(96),-1));
  results.addView(Ui.button(this,"Próximo",14,()->web.findNext(true)),Ui.lp(dp(96),-1));
  results.addView(Ui.button(this,"Fechar",14,()->endFind()),Ui.lp(dp(76),-1));
  panel=new FrameLayout(this);root.addView(panel,Ui.weight(-1,0,1));
  web=new WebView(this);web.setId(View.generateViewId());web.setBackgroundColor(0xff101722);web.setFocusable(true);web.setFocusableInTouchMode(true);
  panel.addView(web,new FrameLayout.LayoutParams(-1,-1));cursor=new Cursor();panel.addView(cursor,new FrameLayout.LayoutParams(-1,-1));cursor.setVisibility(pointer?View.VISIBLE:View.GONE);
  configure();
  // Do not clear cache at each launch or while media is playing.
  if(Budget.cache(this)>20*1048576L){web.clearCache(true);Budget.trim(this,20);}
  if(b==null||web.restoreState(b)==null)web.loadUrl(HOME);
  web.requestFocus();
 }
 private TextView add(String s,Runnable r){TextView x=Ui.button(this,s,tv?17:12,r);LinearLayout.LayoutParams p=Ui.weight(0,-1,1);p.leftMargin=dp(4);toolbar.addView(x,p);return x;}
 private void home(){endFind();web.loadUrl(HOME);web.requestFocus();}
 private void configure(){
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setDatabaseEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setTextZoom(zoom);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
  CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  try(InputStream in=getAssets().open("shields.js");ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);script=out.toString("UTF-8");}catch(Exception ignored){}
  if(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)&&!script.isEmpty()){
    try{shield=WebViewCompat.addDocumentStartJavaScript(web,script,new HashSet<>(Arrays.asList("https://seeyou.tube","https://*.seeyou.tube")));early=true;}catch(RuntimeException ignored){}
  }
  web.setWebViewClient(new WebViewClient(){
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
    if(Shields.block(r.getUrl().toString())){blocked.incrementAndGet();return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}return null;
   }
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    String u=r.getUrl().toString();
    if(!Shields.allowed(u)||!u.startsWith("https://")||Shields.block(u)){blocked.incrementAndGet();return true;}
    if(!r.isForMainFrame())return false;
    if(local(u)||Shields.auth(u)||Shields.sameSite(current,u))return false;
    // External navigation needs an explicit decision; a popup never opens on its own.
    if(r.hasGesture())new AlertDialog.Builder(MainActivity.this).setTitle("Abrir link externo?").setMessage(Shields.host(u)).setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(a,b)->v.loadUrl(u)).show();
    else {blocked.incrementAndGet();say("Redirecionamento bloqueado");}
    return true;
   }
   @Override public void onPageStarted(WebView v,String u,Bitmap b){current=u;status.setVisibility(View.VISIBLE);status.setText("Carregando…");if(!early&&local(u)&&!script.isEmpty())v.evaluateJavascript(script,null);}
   @Override public void onPageFinished(WebView v,String u){if(local(u)&&!script.isEmpty())v.evaluateJavascript(script,null);status.setVisibility(View.GONE);CookieManager.getInstance().flush();}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();say("Conexão insegura bloqueada");}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){status.setVisibility(View.VISIBLE);status.setText("Não foi possível conectar. Abra Início ou Menu para tentar novamente.");}}
  });
  web.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onCreateWindow(WebView w,boolean d,boolean g,Message m){blocked.incrementAndGet();return false;}
   @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
   @Override public void onShowCustomView(View v,CustomViewCallback cb){if(full!=null){cb.onCustomViewHidden();return;}full=v;fullCallback=cb;panel.addView(v,new FrameLayout.LayoutParams(-1,-1));toolbar.setVisibility(View.GONE);results.setVisibility(View.GONE);status.setVisibility(View.GONE);cursor.setVisibility(View.GONE);v.requestFocus();}
   @Override public void onHideCustomView(){hideFull();}
  });
  web.setDownloadListener((u,a,c,m,l)->say("Downloads automáticos bloqueados"));
  web.setFindListener((active,total,done)->{if(done)matches.setText(total==0?"Sem resultados":(active+1)+" de "+total);});
 }
 private void live(){
  endFind(); if(!local(current)){home();say("Abra Ao vivo após carregar o site");return;}
  // Website's own navigation; no guessed API, stream or catalog route.
  web.evaluateJavascript("(function(){function norm(t){return(t||'').normalize('NFD').replace(/[\\u0300-\\u036f]/g,'').trim().toLowerCase()}var a=[...document.querySelectorAll('a,button,[role=button],[role=tab]')];var e=a.find(x=>x.getClientRects().length&&['ao vivo','tv ao vivo','canais ao vivo','live'].includes(norm(x.getAttribute('aria-label')||x.innerText)));if(e){e.scrollIntoView({block:'center'});e.click();return true}return false})()",r->{if(!"true".equals(r)){say("Use a busca ou o menu Ao vivo do site");find("Ao vivo");}});web.requestFocus();
 }
 private void search(){EditText e=new EditText(this);e.setSingleLine(true);e.setHint("Nome do canal ou categoria");new AlertDialog.Builder(this).setTitle("Buscar na página").setView(e).setPositiveButton("Buscar",(a,b)->{String q=e.getText().toString().trim();if(!q.isEmpty())find(q);}).setNegativeButton("Cancelar",null).show();}
 private void find(String q){searching=true;results.setVisibility(View.VISIBLE);matches.setText("Buscando…");web.findAllAsync(q);web.requestFocus();}
 private void endFind(){if(web!=null)web.clearMatches();searching=false;if(results!=null)results.setVisibility(View.GONE);}
 private void toggle(){pointer=!pointer;modeButton.setText(pointer?"Cursor":"Foco");cursor.setVisibility(pointer?View.VISIBLE:View.GONE);web.requestFocus();}
 private void menu(){
  String[] a={"Recarregar", "Tamanho da fonte", "Alternar cursor / foco", "Limpar cache sem apagar login", "Sobre e proteção"};
  new AlertDialog.Builder(this).setTitle("TV • "+blocked.get()+" bloqueios").setItems(a,(d,i)->{if(i==0)web.reload();if(i==1){String[] labels={"Padrão (100%)","Grande (115%)","Muito grande (130%)","Extra grande (150%)"};int[] v={100,115,130,150};new AlertDialog.Builder(this).setTitle("Tamanho da fonte").setItems(labels,(di,k)->{zoom=v[k];web.getSettings().setTextZoom(zoom);getPreferences(0).edit().putInt("zoom",zoom).apply();}).show();}if(i==2)toggle();if(i==3)new AlertDialog.Builder(this).setTitle("Limpar cache?").setMessage("Faça isso fora da reprodução. Cookies e login permanecem.").setPositiveButton("Limpar",(x,y)->{web.clearCache(true);Budget.clear(getCacheDir());say("Cache limpo");}).setNegativeButton("Cancelar",null).show();if(i==4)new AlertDialog.Builder(this).setTitle("TV • 0.1.0").setMessage("Acesso independente ao site SeeYou. Filtro de requisições publicitárias conhecidas, pop-ups e redirecionamentos externos. Bloqueios nesta sessão: "+blocked.get()+". Filtro precoce: "+(early?"ativo":"limitado pelo WebView")+". Uso estimado: "+Budget.mb(Budget.used(this))+". Nem todo anúncio incorporado ao vídeo pode ser detectado.").setPositiveButton("OK",null).show();}).show();
 }
 private void hideFull(){if(full==null)return;panel.removeView(full);full=null;toolbar.setVisibility(View.VISIBLE);results.setVisibility(searching?View.VISIBLE:View.GONE);cursor.setVisibility(pointer?View.VISIBLE:View.GONE);if(fullCallback!=null){fullCallback.onCustomViewHidden();fullCallback=null;}web.requestFocus();}
 private void back(){if(full!=null){hideFull();return;}if(searching){endFind();return;}if(web.canGoBack()){web.goBack();return;}if(!HOME.equals(current)){home();return;}new AlertDialog.Builder(this).setTitle("Sair de TV?").setPositiveButton("Sair",(a,b)->finish()).setNegativeButton("Continuar",null).show();}
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int k=e.getKeyCode();if(k==KeyEvent.KEYCODE_BACK){if(e.getAction()==KeyEvent.ACTION_DOWN){if(e.getRepeatCount()>0)longBack=true;return true;}if(e.getAction()==KeyEvent.ACTION_UP){if(!longBack)back();longBack=false;return true;}}
  if(k==KeyEvent.KEYCODE_MENU){if(e.getAction()==KeyEvent.ACTION_UP)menu();return true;}
  if(pointer&&full==null&&web.hasFocus()){
   if(k==KeyEvent.KEYCODE_DPAD_UP||k==KeyEvent.KEYCODE_DPAD_DOWN||k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT){if(e.getAction()==KeyEvent.ACTION_DOWN)cursor.move(k);return true;}
   if(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER){if(e.getAction()==KeyEvent.ACTION_UP)cursor.click();return true;}
  }return super.dispatchKeyEvent(e);
 }
 private final class Cursor extends View{
  float x=-1,y=-1;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);Cursor(){super(MainActivity.this);setClickable(false);setFocusable(false);}
  void init(){if(x<0||x>=getWidth())x=getWidth()/2f;if(y<0||y>=getHeight())y=getHeight()/2f;}
  void move(int k){init();float step=dp(24);if(k==KeyEvent.KEYCODE_DPAD_UP){if(y<=step){if(web.getScrollY()==0){initial.requestFocus();return;}web.scrollBy(0,-dp(85));}else y-=step;}if(k==KeyEvent.KEYCODE_DPAD_DOWN){if(y>=getHeight()-step)web.scrollBy(0,dp(85));else y+=step;}if(k==KeyEvent.KEYCODE_DPAD_LEFT){if(x<=step)web.scrollBy(-dp(75),0);else x-=step;}if(k==KeyEvent.KEYCODE_DPAD_RIGHT){if(x>=getWidth()-step)web.scrollBy(dp(75),0);else x+=step;}x=Math.max(8,Math.min(getWidth()-8,x));y=Math.max(8,Math.min(getHeight()-8,y));invalidate();}
  void click(){init();long t=SystemClock.uptimeMillis();MotionEvent a=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,y,0),b=MotionEvent.obtain(t,t+45,MotionEvent.ACTION_UP,x,y,0);web.dispatchTouchEvent(a);web.dispatchTouchEvent(b);a.recycle();b.recycle();}
  @Override protected void onDraw(Canvas c){init();p.setColor(0xff13213a);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,dp(11),p);p.setColor(0xffb3d6ff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));c.drawCircle(x,y,dp(11),p);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,dp(3),p);}
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);web.saveState(b);}
 @Override protected void onPause(){super.onPause();CookieManager.getInstance().flush();}
 @Override protected void onDestroy(){hideFull();if(shield!=null)shield.remove();if(web!=null){web.stopLoading();panel.removeView(web);web.destroy();}super.onDestroy();}
}
