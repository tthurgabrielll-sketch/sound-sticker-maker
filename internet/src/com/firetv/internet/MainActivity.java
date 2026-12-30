package com.firetv.internet;
import android.app.*;import android.content.res.Configuration;import android.graphics.drawable.*;import androidx.webkit.WebViewCompat;import androidx.webkit.WebViewFeature;import androidx.webkit.ScriptHandler;import android.content.*;import android.graphics.*;import android.net.Uri;import android.net.http.SslError;import android.os.*;import android.speech.RecognizerIntent;import android.text.*;import android.view.*;import android.view.inputmethod.InputMethodManager;import android.webkit.*;import android.widget.*;import com.firetv.common.*;import org.json.*;import java.io.*;import java.net.*;import java.text.SimpleDateFormat;import java.util.*;import java.util.concurrent.atomic.AtomicInteger;
public class MainActivity extends Activity{
 private static final String[] FIXED={"Google","Multicanais HD","Multicanais IM","FuteMAX","YouTube","PobreFlix","Twitch"};
 private static final String[] DEFAULTS={"https://www.google.com/","https://multicanaishd.download/","https://multicanais.im/","https://futemax.healthcare/","https://www.youtube.com/","https://www.pobreflixtv.services/","https://www.twitch.tv/"};
 private static final int[][] PALETTES={{0xff4f81d2,0xff2455a9},{0xff2c8bc6,0xff124779},{0xffa971bd,0xff663078},{0xff28a776,0xff08724a},{0xffed3e53,0xffc61027},{0xffde6857,0xffa92320},{0xff8c4ed9,0xff5825ab},{0xff299abb,0xff075b82}};
 private static final String[] SYMBOLS={"G","M¹","M²","⚽","▶","▸","▣","⌕"};
 private LinearLayout root,bar,homePanel;private FrameLayout webPanel;private TextView title,clock,date,mode,protect,address;private boolean tv,menuHeld=false,redirectDialog=false;private ScriptHandler documentShield;private String earlyFilter="";private boolean earlySupported=false;private WebView web;private CursorLayer cursor;private View full;private WebChromeClient.CustomViewCallback fullCb;private boolean home=true,pointerMode=true,backLong=false;private volatile boolean protectOn=true;private volatile String currentUrl="";private String allowedOnce="",gestureHost="";private long lastGesture=0,lastBack=0;private final AtomicInteger blocked=new AtomicInteger();private final Handler h=new Handler(Looper.getMainLooper());private final List<String> tabs=new ArrayList<>(),history=new ArrayList<>();private final List<String[]> favs=new ArrayList<>();private Set<String> exceptions=new HashSet<>();private int activeTab=-1;private final Runnable tick=new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;updateClock();h.postDelayed(this,1000);}};
 @Override public void onCreate(Bundle b){
  super.onCreate(b);UiModeManager m=(UiModeManager)getSystemService(UI_MODE_SERVICE);tv=(m!=null&&m.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION)||getPackageManager().hasSystemFeature("android.software.leanback")||!getPackageManager().hasSystemFeature("android.hardware.touchscreen");
  if(tv)Ui.setup(this);else{getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);}
  pointerMode=tv;loadPrefs();build();showHome();h.post(tick);
  if(b!=null&&!b.getBoolean("home",true)){String u=b.getString("url","");if(Shields.allowed(u))open(u,false);}
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("home",home);b.putString("url",currentUrl);}
 private void updateClock(){
  Locale pt=new Locale("pt","BR");Date now=new Date();SimpleDateFormat f=new SimpleDateFormat("HH:mm",pt),day=new SimpleDateFormat("EEEE, dd 'de' MMMM",pt);TimeZone zone=TimeZone.getTimeZone("America/Sao_Paulo");f.setTimeZone(zone);day.setTimeZone(zone);
  if(clock!=null)clock.setText(f.format(now));
  String dt=day.format(now);if(date!=null)date.setText(dt.substring(0,1).toUpperCase(pt)+dt.substring(1));
  if(protect!=null){protect.setText(protectOn?"✓  "+blocked.get()+" bloqueios nesta sessão":"Proteção pausada");protect.setTextColor(protectOn?0xff91c2ce:0xffffc87a);}
 }
 private int d(float n){return Ui.dp(this,n);}
 private void loadPrefs(){android.content.SharedPreferences p=getSharedPreferences("browser",0);protectOn=p.getBoolean("protection",true);exceptions=Collections.synchronizedSet(new HashSet<>(p.getStringSet("exceptions",new HashSet<>())));boolean migrating=p.getInt("shortcutSchema",0)<3;for(int i=0;i<FIXED.length;i++){String link=p.getString("slot"+i,DEFAULTS[i]);if(migrating&&link.isEmpty())link=DEFAULTS[i];favs.add(new String[]{FIXED[i],link});}try{JSONArray a=new JSONArray(p.getString("extra","[]"));for(int i=0;i<a.length()&&favs.size()<25;i++){JSONObject o=a.getJSONObject(i);favs.add(new String[]{o.getString("name"),o.getString("url")});}}catch(Exception ignored){}try{JSONArray a=new JSONArray(p.getString("history","[]"));for(int i=0;i<a.length();i++)history.add(a.getString(i));}catch(Exception ignored){}if(migrating)savePrefs();}
 private void savePrefs(){android.content.SharedPreferences.Editor p=getSharedPreferences("browser",0).edit().putInt("shortcutSchema",3).putBoolean("protection",protectOn).putStringSet("exceptions",new HashSet<>(exceptions));for(int i=0;i<FIXED.length;i++)p.putString("slot"+i,favs.get(i)[1]);JSONArray a=new JSONArray();for(int i=FIXED.length;i<favs.size();i++){JSONObject j=new JSONObject();try{j.put("name",favs.get(i)[0]).put("url",favs.get(i)[1]);a.put(j);}catch(Exception ignored){}}p.putString("extra",a.toString());JSONArray list=new JSONArray();for(String x:history)list.put(x);p.putString("history",list.toString()).apply();}
 private void build(){
  root=Ui.col(this);root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff153956,0xff0d192a,0xff181d3d}));setContentView(root);
  bar=Ui.row(this);bar.setBackgroundColor(0xff101a29);Ui.pad(bar,5);root.addView(bar,Ui.lp(-1,d(52)));bar.setVisibility(View.GONE);
  homePanel=Ui.col(this);root.addView(homePanel,Ui.weight(-1,0,1));webPanel=new FrameLayout(this);root.addView(webPanel,Ui.weight(-1,0,1));webPanel.setVisibility(View.GONE);
  web=new WebView(this);web.setId(View.generateViewId());web.setBackgroundColor(0xff101722);web.setFocusable(true);web.setFocusableInTouchMode(true);
  webPanel.addView(web,new FrameLayout.LayoutParams(-1,-1));cursor=new CursorLayer();webPanel.addView(cursor,new FrameLayout.LayoutParams(-1,-1));cursor.setVisibility(View.GONE);
  try(InputStream in=getAssets().open("youtube-shields.js");ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))>0)out.write(buf,0,n);earlyFilter=out.toString("UTF-8");}catch(Exception ignored){}
  earlySupported=WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);configureWeb();
 }
 private void configureDocumentShield(){
  if(documentShield!=null){documentShield.remove();documentShield=null;}
  if(earlySupported&&shield()&&!earlyFilter.isEmpty()){
   try{documentShield=WebViewCompat.addDocumentStartJavaScript(web,earlyFilter,new HashSet<>(Arrays.asList("https://youtube.com","https://*.youtube.com","https://youtube-nocookie.com","https://*.youtube-nocookie.com")));}
   catch(RuntimeException ex){earlySupported=false;android.util.Log.w("FireTVShields","Filtro no início indisponível",ex);}
  }
 }
 private void injectIfNeeded(WebView v,String u){
  if(shield()&&Shields.isYouTube(u)&&!earlyFilter.isEmpty()&&!earlySupported)v.evaluateJavascript(earlyFilter,null);
 }
 private WebResourceResponse emptyResponse(){return new WebResourceResponse("text/plain","utf-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
 private void configureWeb(){WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setDatabaseEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);s.setTextZoom(tv?115:100);s.setSaveFormData(false);if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);android.webkit.CookieManager.getInstance().setAcceptCookie(true);android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);web.setLayerType(View.LAYER_TYPE_HARDWARE,null);
  if(WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)&&WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)){
   try{androidx.webkit.ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(new androidx.webkit.ServiceWorkerClientCompat(){@Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){if(shield()&&Shields.block(r.getUrl().toString())){blocked.incrementAndGet();return emptyResponse();}return null;}});}catch(RuntimeException ignored){}
  }
  web.setWebViewClient(new WebViewClient(){
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){String u=r.getUrl().toString();if(shield()&&Shields.block(u)){blocked.incrementAndGet();return new WebResourceResponse("text/plain","utf-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}return null;}
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){String u=r.getUrl().toString();if(!r.isForMainFrame()){if(shield()&&Shields.block(u)){blocked.incrementAndGet();return true;}return !Shields.allowed(u)&&!u.startsWith("blob:")&&!u.startsWith("about:")&&!u.startsWith("data:");}if(!Shields.allowed(u)){blocked.incrementAndGet();return true;}if(shield()&&Shields.block(u)){blockNotice();return true;}if(!protectOn||except(currentUrl)||except(u))return false;
     if(u.equals(allowedOnce)){allowedOnce="";return false;}
     if(currentUrl.isEmpty()||Shields.sameSite(currentUrl,u)||Shields.auth(u))return false;
     // A click can be hijacked by a popunder. Cross-site navigation is never silently accepted.
     if(r.hasGesture()&&!redirectDialog){redirectDialog=true;new AlertDialog.Builder(MainActivity.this).setTitle("Abrir outro site?").setMessage(Shields.host(u)).setNegativeButton("Bloquear",(a,b)->blocked.incrementAndGet()).setPositiveButton("Abrir",(a,b)->{allowedOnce=u;currentUrl=u;configureDocumentShield();web.loadUrl(u);}).setOnDismissListener(d->redirectDialog=false).show();}
     else blocked.incrementAndGet();return true;
   }
   @Override public void onPageStarted(WebView v,String u,Bitmap icon){if(!Shields.allowed(u))return;currentUrl=u;injectIfNeeded(v,u);updateAddress();if(activeTab>=0&&activeTab<tabs.size())tabs.set(activeTab,u);}
   @Override public void onPageFinished(WebView v,String u){if(!Shields.allowed(u))return;if(shield()){v.evaluateJavascript(Shields.css(),null);injectIfNeeded(v,u);}remember(u);android.webkit.CookieManager.getInstance().flush();}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler x,SslError error){x.cancel();Ui.toast(MainActivity.this,"Conexão insegura bloqueada.");}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()&&!home)Ui.toast(MainActivity.this,"Não foi possível abrir esta página.");}
  });
  web.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean userGesture,Message result){blocked.incrementAndGet();Ui.toast(MainActivity.this,"Janela extra bloqueada. Use Abas para abrir outra página.");return false;}
   @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
   @Override public void onGeolocationPermissionsShowPrompt(String origin,GeolocationPermissions.Callback cb){cb.invoke(origin,false,false);}
   @Override public void onShowCustomView(View view,CustomViewCallback cb){if(full!=null){cb.onCustomViewHidden();return;}full=view;fullCb=cb;webPanel.addView(full,new FrameLayout.LayoutParams(-1,-1));bar.setVisibility(View.GONE);cursor.setVisibility(View.GONE);}
   @Override public void onHideCustomView(){hideFull();}
   @Override public void onProgressChanged(WebView v,int progress){if(address!=null&&!home)address.setText(progress<100?"Carregando "+progress+"%":shortUrl(currentUrl));}
  });
  web.setDownloadListener((url,agent,cd,mime,len)->{if(!url.startsWith("https://")||!Shields.allowed(url)){Ui.toast(this,"Download inseguro bloqueado.");return;}if(len<0||len>20L*1024*1024){Ui.toast(this,"Download sem tamanho validado ou acima de 20 MB.");return;}new AlertDialog.Builder(this).setTitle("Download").setMessage("Baixar arquivo de "+Shields.host(url)+"?").setNegativeButton("Cancelar",null).setPositiveButton("Baixar",(a,b)->{try{DownloadManager.Request req=new DownloadManager.Request(Uri.parse(url));req.setTitle(URLUtil.guessFileName(url,cd,mime));req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);req.setDestinationInExternalFilesDir(this,Environment.DIRECTORY_DOWNLOADS,URLUtil.guessFileName(url,cd,mime));req.addRequestHeader("User-Agent",agent);String c=android.webkit.CookieManager.getInstance().getCookie(url);if(c!=null)req.addRequestHeader("Cookie",c);((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(req);Ui.toast(this,"Download iniciado.");}catch(Exception ex){Ui.toast(this,"Não foi possível iniciar o download.");}}).show();});
 }
 private boolean except(String u){return exceptions.contains(Shields.host(u));}private boolean shield(){return protectOn&&!except(currentUrl);}
 private void blockNotice(){blocked.incrementAndGet();Ui.toast(this,"Publicidade ou redirecionamento bloqueado.");}
 private void remember(String u){if(!Shields.allowed(u))return;history.remove(u);history.add(0,u);while(history.size()>80)history.remove(history.size()-1);savePrefs();}
 private String shortUrl(String s){String out=s.replaceFirst("^https?://","");return out.length()>50?out.substring(0,47)+"…":out;}
 private void updateAddress(){if(address!=null)address.setText(shortUrl(currentUrl));}
 private GradientDrawable cardGradient(int index,boolean focused){
  int[] c=PALETTES[index];GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,c);g.setCornerRadius(d(12));g.setStroke(d(focused?3:1),focused?0xffe4fbff:0x66ffffff);return g;
 }
 private StateListDrawable cardSurface(int index){
  StateListDrawable bg=new StateListDrawable();bg.addState(new int[]{android.R.attr.state_focused},cardGradient(index,true));bg.addState(new int[]{android.R.attr.state_pressed},cardGradient(index,true));bg.addState(new int[]{},cardGradient(index,false));return bg;
 }
 private TextView homeButton(String label,float font,Runnable action){
  TextView v=Ui.text(this,label,font,true);v.setGravity(Gravity.CENTER);v.setFocusable(true);v.setClickable(true);v.setId(View.generateViewId());v.setContentDescription(label);v.setBackground(Ui.focus(this,0xff20334d,0xff2b5e9b));v.setOnClickListener(w->action.run());return v;
 }
 private void showHome(){
  hideFull();home=true;web.evaluateJavascript("(function(){document.querySelectorAll('video,audio').forEach(function(m){try{m.pause()}catch(e){}})})()",null);web.onPause();web.stopLoading();
  webPanel.setVisibility(View.GONE);homePanel.setVisibility(View.VISIBLE);bar.setVisibility(View.GONE);homePanel.removeAllViews();cursor.setVisibility(View.GONE);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);homePanel.addView(scroll,Ui.lp(-1,-1));
  LinearLayout center=Ui.col(this);center.setGravity(Gravity.CENTER);scroll.addView(center,new ScrollView.LayoutParams(-1,-2));
  int sw=getResources().getConfiguration().screenWidthDp,available=Math.min(sw-(tv?64:28),tv?880:560);
  int width=d(available);int tileHeight=d(Math.min(tv?138:118,Math.max(78,(available-24)/4f*1.08f)));
  LinearLayout content=Ui.col(this);content.setPadding(0,d(24),0,d(24));center.addView(content,new LinearLayout.LayoutParams(width,-2));
  LinearLayout timeRow=Ui.row(this);timeRow.setGravity(Gravity.CENTER_VERTICAL);clock=Ui.text(this,"",tv?52:40,false);clock.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));clock.setTextColor(Color.WHITE);timeRow.addView(clock,Ui.weight(0,d(tv?75:65),1));
  LinearLayout meta=Ui.col(this);meta.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);date=Ui.text(this,"",tv?18:13,true);date.setGravity(Gravity.END);date.setMaxLines(2);meta.addView(date);Ui.gap(meta,5,false);
  protect=Ui.text(this,"",tv?15:11,false);protect.setTextColor(0xff91c2ce);protect.setGravity(Gravity.END);meta.addView(protect);timeRow.addView(meta,Ui.weight(0,-2,1.7f));content.addView(timeRow);
  Ui.gap(content,tv?26:27,false);
  int[] order={7,0,4,6,5,1,2,3};View first=null;
  for(int row=0;row<2;row++){
   LinearLayout line=Ui.row(this);line.setGravity(Gravity.TOP);content.addView(line);
   for(int col=0;col<4;col++){
    final int index=order[row*4+col];LinearLayout tile=Ui.col(this);tile.setGravity(Gravity.CENTER);tile.setPadding(d(3),d(6),d(3),d(6));tile.setBackground(cardSurface(index));tile.setFocusable(true);tile.setClickable(true);tile.setId(View.generateViewId());
    TileGlyph glyph=new TileGlyph(index);tile.addView(glyph,Ui.lp(d(tv?47:36),d(tv?47:36)));Ui.gap(tile,6,false);
    String label=index==7?"Pesquisar":FIXED[index];TextView name=Ui.text(this,label,tv?16:(index==1||index==2?11:12),true);name.setTextColor(Color.WHITE);name.setGravity(Gravity.CENTER);name.setMaxLines(2);tile.addView(name,Ui.lp(-1,-2));tile.setContentDescription(label);
    tile.setOnClickListener(v->{if(index==7)search(false);else openFavorite(index);});
    tile.setOnLongClickListener(v->{if(index==7)search(true);else editFavorite(index);return true;});
    line.addView(tile,Ui.weight(0,tileHeight,1));if(col<3)Ui.gap(line,7,true);if(first==null)first=tile;
   }
   if(row==0)Ui.gap(content,6,false);
  }
  Ui.gap(content,tv?30:32,false);View separator=new View(this);separator.setBackgroundColor(0x334f7594);content.addView(separator,Ui.lp(-1,d(1)));Ui.gap(content,16,false);
  LinearLayout footer=Ui.row(this);footer.setGravity(Gravity.CENTER);
  TextView menu=homeButton("☰  MENU",tv?14:11,()->homeMenu());menu.setOnLongClickListener(v->{confirmClearCache();return true;});footer.addView(menu,Ui.lp(d(tv?100:75),d(tv?40:35)));Ui.gap(footer,6,true);
  TextView caption=Ui.text(this,"Opções e favoritos • Segure para limpar o cache",tv?15:11,false);caption.setTextColor(0xffbbc9de);caption.setMaxLines(2);footer.addView(caption,Ui.weight(0,-2,1));content.addView(footer,Ui.lp(-1,-2));
  updateClock();if(tv&&first!=null)first.requestFocus();
  if(Budget.cache(this)>20*1048576L){web.clearCache(true);Budget.trim(this,20);}android.webkit.CookieManager.getInstance().flush();
 }
 private void confirmClearCache(){new AlertDialog.Builder(this).setTitle("Limpar cache").setMessage("Os favoritos e logins serão mantidos.").setPositiveButton("Limpar",(x,y)->{web.clearCache(true);Budget.clear(getCacheDir());Ui.toast(this,"Cache limpo.");}).setNegativeButton("Cancelar",null).show();}
 private void homeMenu(){
  String[] items={"Pesquisar por voz","Favoritos","Histórico","Abas","Proteção e configurações","Limpar cache"};
  new AlertDialog.Builder(this).setTitle("Internet").setItems(items,(x,i)->{switch(i){case 0:search(true);break;case 1:favoriteList();break;case 2:showHistory();break;case 3:showTabs();break;case 4:settings();break;case 5:confirmClearCache();break;}}).show();
 }
 private final class TileGlyph extends View{
  final int index;final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);TileGlyph(int n){super(MainActivity.this);index=n;setFocusable(false);}
  @Override protected void onDraw(Canvas canvas){
   super.onDraw(canvas);canvas.save();canvas.scale(getWidth()/48f,getHeight()/48f);ink.setColor(Color.WHITE);ink.setStrokeWidth(3.7f);ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);ink.setStyle(Paint.Style.STROKE);
   if(index==7){canvas.drawCircle(20,19,12,ink);canvas.drawLine(29,29,42,42,ink);}
   else if(index==4||index==5){ink.setStyle(Paint.Style.FILL);canvas.drawRoundRect(4,11,44,37,7,7,ink);ink.setColor(index==4?0xffda263e:0xffc74638);Path triangle=new Path();triangle.moveTo(20,16);triangle.lineTo(20,32);triangle.lineTo(32,24);triangle.close();canvas.drawPath(triangle,ink);if(index==5){for(int i=0;i<3;i++){canvas.drawRect(7,13+i*8,11,17+i*8,ink);canvas.drawRect(37,13+i*8,41,17+i*8,ink);}}}
   else if(index==6){Path bubble=new Path();bubble.moveTo(7,7);bubble.lineTo(41,7);bubble.lineTo(41,29);bubble.lineTo(30,39);bubble.lineTo(21,39);bubble.lineTo(13,46);bubble.lineTo(13,38);bubble.lineTo(7,38);bubble.close();canvas.drawPath(bubble,ink);canvas.drawLine(22,15,22,26,ink);canvas.drawLine(32,15,32,26,ink);}
   else if(index==3){canvas.drawCircle(24,24,19,ink);ink.setStyle(Paint.Style.FILL);Path pent=new Path();for(int k=0;k<5;k++){double a=-Math.PI/2+2*Math.PI*k/5;float x=24+9*(float)Math.cos(a),y=24+9*(float)Math.sin(a);if(k==0)pent.moveTo(x,y);else pent.lineTo(x,y);}pent.close();canvas.drawPath(pent,ink);ink.setStyle(Paint.Style.STROKE);for(int k=0;k<5;k++){double a=-Math.PI/2+2*Math.PI*k/5;canvas.drawLine(24+9*(float)Math.cos(a),24+9*(float)Math.sin(a),24+18*(float)Math.cos(a),24+18*(float)Math.sin(a),ink);}}
   else{ink.setStyle(Paint.Style.FILL);ink.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));ink.setTextAlign(Paint.Align.CENTER);ink.setTextSize(index==0?42:36);canvas.drawText(SYMBOLS[index],24,37,ink);}
   canvas.restore();
  }
 }
 private void showWeb(){home=false;homePanel.setVisibility(View.GONE);webPanel.setVisibility(View.VISIBLE);web.onResume();bar.removeAllViews();bar.setVisibility(tv?View.VISIBLE:View.GONE);
  LinearLayout buttons=Ui.row(this);bar.addView(buttons,Ui.weight(0,-1,1));
  buttons.addView(Ui.button(this,"Início",15,()->restoreHomeBar()),Ui.lp(d(78),d(42)));Ui.gap(buttons,5,true);
  buttons.addView(Ui.button(this,"‹ Página",15,()->{if(web.canGoBack())web.goBack();else Ui.toast(this,"Sem página anterior");}),Ui.lp(d(90),d(42)));Ui.gap(buttons,5,true);
  address=Ui.button(this,shortUrl(currentUrl),14,()->search(false));address.setSingleLine(true);address.setEllipsize(TextUtils.TruncateAt.END);buttons.addView(address,Ui.weight(0,d(42),1));Ui.gap(buttons,5,true);
  mode=Ui.button(this,pointerMode?"Cursor":"Foco",14,()->switchMode());buttons.addView(mode,Ui.lp(d(84),d(42)));Ui.gap(buttons,5,true);buttons.addView(Ui.button(this,"Menu",14,()->siteOptions()),Ui.lp(d(78),d(42)));
  cursor.setVisibility(pointerMode&&tv?View.VISIBLE:View.GONE);if(tv)web.requestFocus();
 }
 private void restoreHomeBar(){showHome();}
 private void open(String u,boolean newTab){if(protectOn&&Shields.block(u)){blockNotice();return;}if(!Shields.allowed(u)){Ui.toast(this,"Endereço não permitido.");return;}if(newTab||activeTab<0){if(tabs.size()>=8){Ui.toast(this,"Feche uma aba antes de abrir outra.");return;}tabs.add(u);activeTab=tabs.size()-1;}else tabs.set(activeTab,u);currentUrl=u;allowedOnce=u;lastGesture=SystemClock.elapsedRealtime();gestureHost=Shields.host(u);showWeb();configureDocumentShield();web.loadUrl(u);}
 private String addressOf(String input){String v=input.trim();if(Shields.allowed(v))return v;if(!v.contains(" ")&&v.contains(".")&&Shields.allowed("https://"+v))return "https://"+v;try{return "https://www.google.com/search?q="+java.net.URLEncoder.encode(v,"UTF-8");}catch(Exception e){return "https://www.google.com/";}}
 private void search(boolean voice){if(voice){try{Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR");startActivityForResult(i,8);return;}catch(Exception ex){Ui.toast(this,"Voz indisponível neste Firestick.");}}EditText e=new EditText(this);e.setSingleLine(true);e.setHint("Pesquisa ou endereço");if(!home)e.setText(currentUrl);new AlertDialog.Builder(this).setTitle("Internet").setView(e).setPositiveButton("Abrir",(a,b)->{String v=e.getText().toString().trim();if(!v.isEmpty())open(addressOf(v),home);}).setNeutralButton("Voz",(a,b)->search(true)).setNegativeButton("Cancelar",null).show();}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==8&&result==RESULT_OK&&data!=null){ArrayList<String> a=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(a!=null&&!a.isEmpty())open(addressOf(a.get(0)),home);}}
 private void openFavorite(int i){String url=favs.get(i)[1];if(url.isEmpty()){editFavorite(i);return;}open(url,false);}
 private void editFavorite(int index){LinearLayout l=Ui.col(this);Ui.pad(l,12);EditText n=new EditText(this);n.setHint("Nome");n.setSingleLine(true);n.setText(index>=0?favs.get(index)[0]:"");n.setEnabled(index<0||index>=FIXED.length);l.addView(n);EditText u=new EditText(this);u.setHint("https://…");u.setSingleLine(true);if(index>=0)u.setText(favs.get(index)[1]);l.addView(u);AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(index<0?"Adicionar favorito":"Editar favorito").setView(l).setPositiveButton("Salvar",(a,w)->{String link=u.getText().toString().trim(),name=n.getText().toString().trim();if(!Shields.allowed(link)||name.isEmpty()){Ui.toast(this,"Informe um endereço válido.");return;}if(index<0){if(favs.size()<25)favs.add(new String[]{name,link});}else favs.set(index,new String[]{name,link});savePrefs();if(home)showHome();}).setNegativeButton("Cancelar",null);if(index>=0)b.setNeutralButton("Remover",(a,w)->{if(index<FIXED.length)favs.get(index)[1]="";else favs.remove(index);savePrefs();if(home)showHome();});b.show();}
 private void favoriteList(){String[] a=new String[favs.size()+1];for(int i=0;i<favs.size();i++)a[i]=favs.get(i)[0]+(favs.get(i)[1].isEmpty()?" • configurar":"");a[favs.size()]="+ Adicionar favorito";new AlertDialog.Builder(this).setTitle("Favoritos").setItems(a,(d,i)->{if(i==favs.size())editFavorite(-1);else new AlertDialog.Builder(this).setTitle(favs.get(i)[0]).setItems(new String[]{"Abrir","Editar"},(x,n)->{if(n==0)openFavorite(i);else editFavorite(i);}).show();}).show();}
 private void showHistory(){if(history.isEmpty()){Ui.toast(this,"Histórico vazio.");return;}new AlertDialog.Builder(this).setTitle("Histórico").setItems(history.toArray(new String[0]),(d,i)->open(history.get(i),true)).setNeutralButton("Limpar",(a,b)->{history.clear();savePrefs();}).show();}
 private void showTabs(){String[] a=new String[tabs.size()+1];for(int i=0;i<tabs.size();i++)a[i]=(i==activeTab?"• ":"")+shortUrl(tabs.get(i));a[tabs.size()]="+ Nova aba";new AlertDialog.Builder(this).setTitle("Abas").setItems(a,(d,i)->{if(i==tabs.size()){search(false);return;}new AlertDialog.Builder(this).setTitle(a[i]).setItems(new String[]{"Abrir","Fechar"},(x,n)->{if(n==0){activeTab=i;open(tabs.get(i),false);}else{tabs.remove(i);if(tabs.isEmpty()){activeTab=-1;restoreHomeBar();}else{activeTab=Math.min(activeTab,tabs.size()-1);if(!home)open(tabs.get(activeTab),false);}}}).show();}).show();}
 private void siteOptions(){String host=Shields.host(currentUrl);String[] a={protectOn?"Desativar proteção global":"Ativar proteção global",except(currentUrl)?"Ativar proteção neste site":"Pausar proteção neste site","Recarregar página","Pesquisar ou abrir endereço"};new AlertDialog.Builder(this).setTitle("Proteção • "+blocked.get()+" requisições").setItems(a,(d,i)->{if(i==0)protectOn=!protectOn;if(i==1&&!host.isEmpty()){if(!exceptions.remove(host))exceptions.add(host);}if(i<3){savePrefs();configureDocumentShield();web.reload();}if(i==3)search(false);}).show();}
 private void settings(){String[] a={protectOn?"Desativar proteção":"Ativar proteção","Verificar atualizações","Limpar cache sem apagar login","Editar atalhos"};new AlertDialog.Builder(this).setTitle("Configurações • "+Budget.mb(Budget.used(this))+" estimados / 100 MB").setItems(a,(x,i)->{if(i==0){protectOn=!protectOn;savePrefs();}if(i==1)ReleaseCheck.check(this,"Internet-0.4.0.apk",true);if(i==2){if(!home){Ui.toast(this,"Volte ao início antes de limpar o cache.");return;}web.clearCache(true);Budget.clear(getCacheDir());Ui.toast(this,"Cache limpo. Cookies preservados.");}if(i==3)favoriteList();}).show();}
 private void switchMode(){pointerMode=!pointerMode;if(mode!=null)mode.setText(pointerMode?"Cursor":"Foco");cursor.setVisibility(pointerMode&&!home?View.VISIBLE:View.GONE);web.requestFocus();}
 private void hideFull(){if(full!=null){webPanel.removeView(full);full=null;bar.setVisibility(tv&&!home?View.VISIBLE:View.GONE);cursor.setVisibility(pointerMode&&tv&&!home?View.VISIBLE:View.GONE);if(fullCb!=null){fullCb.onCustomViewHidden();fullCb=null;}}}
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int key=e.getKeyCode();if(key==KeyEvent.KEYCODE_BACK){if(e.getAction()==KeyEvent.ACTION_DOWN){if(e.getRepeatCount()>0)backLong=true;return true;}if(e.getAction()==KeyEvent.ACTION_UP){if(backLong){backLong=false;return true;}long now=SystemClock.elapsedRealtime();if(now-lastBack<280)return true;lastBack=now;if(full!=null){hideFull();return true;}if(!home){restoreHomeBar();return true;}finish();return true;}}
  if(key==KeyEvent.KEYCODE_MENU){if(e.getAction()==KeyEvent.ACTION_DOWN){if(e.getRepeatCount()>0)menuHeld=true;return true;}if(e.getAction()==KeyEvent.ACTION_UP){if(home){if(menuHeld)confirmClearCache();else homeMenu();}else siteOptions();menuHeld=false;return true;}}
  if(!home&&pointerMode&&full==null&&web.hasFocus()){boolean arrow=key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT;if(arrow){if(e.getAction()==KeyEvent.ACTION_DOWN){cursor.move(key);return true;}return true;}if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER){if(e.getAction()==KeyEvent.ACTION_UP)cursor.click();return true;}}
  return super.dispatchKeyEvent(e);
 }
 private final class CursorLayer extends View{private float x=-1,y=-1;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);CursorLayer(){super(MainActivity.this);setFocusable(false);setClickable(false);}private void init(){if(x<0||x>=getWidth())x=getWidth()/2f;if(y<0||y>=getHeight())y=getHeight()/2f;}
  void move(int k){init();float step=d(25);if(k==KeyEvent.KEYCODE_DPAD_UP){if(y<=step){if(web.getScrollY()==0){((LinearLayout)bar.getChildAt(0)).getChildAt(0).requestFocus();return;}web.scrollBy(0,-d(90));}else y-=step;}if(k==KeyEvent.KEYCODE_DPAD_DOWN){if(y>=getHeight()-step)web.scrollBy(0,d(90));else y+=step;}if(k==KeyEvent.KEYCODE_DPAD_LEFT){if(x<=step)web.scrollBy(-d(80),0);else x-=step;}if(k==KeyEvent.KEYCODE_DPAD_RIGHT){if(x>=getWidth()-step)web.scrollBy(d(80),0);else x+=step;}x=Math.max(8,Math.min(getWidth()-8,x));y=Math.max(8,Math.min(getHeight()-8,y));invalidate();}
  void click(){init();long t=SystemClock.uptimeMillis();lastGesture=SystemClock.elapsedRealtime();gestureHost=Shields.host(currentUrl);MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,y,0),up=MotionEvent.obtain(t,t+50,MotionEvent.ACTION_UP,x,y,0);web.dispatchTouchEvent(down);web.dispatchTouchEvent(up);down.recycle();up.recycle();}
  @Override protected void onDraw(Canvas c){init();p.setColor(0xff0b1424);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,d(11),p);p.setColor(0xffa6d4ff);p.setStrokeWidth(d(3));p.setStyle(Paint.Style.STROKE);c.drawCircle(x,y,d(11),p);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,d(3),p);}
 }
 @Override protected void onPause(){super.onPause();android.webkit.CookieManager.getInstance().flush();} @Override protected void onDestroy(){h.removeCallbacksAndMessages(null);hideFull();if(documentShield!=null)documentShield.remove();web.stopLoading();web.destroy();super.onDestroy();}
}
