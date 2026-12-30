package com.firetv.radio;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.os.*;
import android.speech.RecognizerIntent;
import android.view.*;
import android.widget.*;
import com.firetv.common.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final int BG=0xff11111e, CARD=0xff1b192d, CHIP=0xff26243b,
            PURPLE=0xff302650, LIGHT=0xffeee9ff, MUTED=0xffb8afd2, MINT=0xff81f0ce;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final String[] classes={"Todas","Favoritas","Minas Gerais","Evangélicas","Notícias e esportes","Música","Minhas rádios"};
    private List<Station> stations=new ArrayList<>(), visible=new ArrayList<>();
    private Station current;
    private Set<String> favorites;
    private String category="Todas",query="";
    private boolean refreshing=false,manualPause=false,initialLaunch=true,tv=false;
    private TextView title,city,status,clock,play,genre,caption;
    private LinearLayout categories,rows;
    private ScrollView page;
    private HorizontalScrollView categoryScroll;
    private final Map<String,LinearLayout> stationViews=new HashMap<>();
    private int d(float n){return Ui.dp(this,n);}
    private float sz(float n){return tv?n*1.15f:n;}
    private TextView text(String label,float size,boolean bold,int color){
        TextView t=Ui.text(this,label,sz(size),bold);t.setTextColor(color);return t;
    }
    private GradientDrawable round(int color,int radius){return Ui.box(color,radius,0,0,this);}
    private GradientDrawable gradient(int[] colors,int radius){
        GradientDrawable out=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);out.setCornerRadius(d(radius));return out;
    }
    private StateListDrawable surface(int base,int focus,int radius){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused},Ui.box(focus,radius,MINT,3,this));
        s.addState(new int[]{android.R.attr.state_pressed},Ui.box(focus,radius,MINT,2,this));
        s.addState(new int[]{},round(base,radius));return s;
    }
    private TextView button(String label,float font,int base,int color,Runnable action){
        TextView v=text(label,font,true,color);v.setGravity(Gravity.CENTER);v.setFocusable(true);v.setClickable(true);v.setId(View.generateViewId());
        v.setBackground(surface(base,base==MINT?0xff66dfba:0xff423468,26));v.setPadding(d(12),d(4),d(12),d(4));
        v.setOnClickListener(w->action.run());v.setContentDescription(label);return v;
    }
    private boolean isTv(){
        UiModeManager manager=(UiModeManager)getSystemService(UI_MODE_SERVICE);
        return (manager!=null&&manager.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION)||getPackageManager().hasSystemFeature("android.software.leanback")||!getPackageManager().hasSystemFeature("android.hardware.touchscreen");
    }
    private final Runnable tick=new Runnable(){public void run(){
        if(isFinishing()||isDestroyed())return;
        SimpleDateFormat f=new SimpleDateFormat("HH:mm",new Locale("pt","BR"));f.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));
        clock.setText(f.format(new Date()));
        if(current!=null){
            boolean active=RadioService.active&&current.id.equals(RadioService.id);
            boolean live=active&&RadioService.playing;
            String label=active?RadioService.status:(initialLaunch?"Conectando…":"Pronto para tocar");
            status.setText(live?"●  AO VIVO":label);
            status.setTextColor(live?MINT:MUTED);
            play.setText(live?"Ⅱ  Pausar":active&&RadioService.connecting?"Conectando…":"▶  Tocar");
            play.setContentDescription(live?"Pausar":active&&RadioService.connecting?"Cancelar conexão":"Tocar");
        }
        handler.postDelayed(this,500);
    }};
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);tv=isTv();
        if(tv){Ui.setup(this);}else{
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        }
        favorites=new HashSet<>(getSharedPreferences("prefs",0).getStringSet("favorites",new HashSet<>()));
        favorites.add("portal-corinto");
        stations=Catalog.load(this);current=stations.get(0);
        if(saved!=null){
            String id=saved.getString("station","portal-corinto");
            for(Station s:stations)if(s.id.equals(id)){current=s;break;}
            category=saved.getString("category","Todas");query=saved.getString("query","");
            manualPause=saved.getBoolean("paused",false);initialLaunch=!manualPause;
        }
        build();showStation(current);filter(false);handler.post(tick);
        // The audio is started onResume, independently of the directory query.
        if(saved==null)refresh();
        Budget.trim(this,8);
    }
    @Override protected void onResume(){
        super.onResume();
        if(initialLaunch){
            initialLaunch=false;
            if(!manualPause&&!(RadioService.active&&current.id.equals(RadioService.id)&&(RadioService.playing||RadioService.connecting))){
                status.setText("Conectando…");send(RadioService.PLAY,current);
            }
        }
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putString("station",current.id);b.putString("category",category);b.putString("query",query);b.putBoolean("paused",manualPause);
    }
    private void build(){
        LinearLayout root=Ui.col(this);root.setBackgroundColor(BG);setContentView(root);
        int pad=d(tv?26:14);
        LinearLayout head=Ui.row(this);head.setPadding(pad,d(7),pad,d(7));root.addView(head,Ui.lp(-1,d(tv?62:54)));
        TextView mark=text("▏▂▆▃▏",19,true,0xffb39aff);mark.setGravity(Gravity.CENTER);head.addView(mark,Ui.lp(d(42),-1));Ui.gap(head,6,true);
        TextView brand=text("Rádio Voz",19,false,Color.WHITE);head.addView(brand,Ui.weight(0,-1,1));
        head.addView(button("Buscar",14,BG,0xffc7b5ff,()->search(false)),Ui.lp(d(tv?108:77),d(42)));Ui.gap(head,3,true);
        TextView menu=button("☰",22,BG,Color.WHITE,()->settings());menu.setContentDescription("Menu");head.addView(menu,Ui.lp(d(48),d(42)));

        page=new ScrollView(this);page.setFillViewport(false);page.setVerticalScrollBarEnabled(false);root.addView(page,Ui.weight(-1,0,1));
        LinearLayout content=Ui.col(this);content.setPadding(pad,0,pad,d(18));page.addView(content,new ScrollView.LayoutParams(-1,-2));

        LinearLayout player=Ui.col(this);player.setBackground(gradient(new int[]{0xff59409c,0xff39295e,0xff201c3e},23));player.setPadding(d(17),d(14),d(17),d(15));
        content.addView(player,Ui.lp(-1,-2));
        LinearLayout top=Ui.row(this);status=text("Conectando…",12,true,MINT);top.addView(status,Ui.weight(0,d(26),1));
        clock=text("",12,false,MUTED);clock.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);top.addView(clock,Ui.lp(d(68),d(26)));player.addView(top);
        Ui.gap(player,4,false);title=text("Portal FM",27,false,Color.WHITE);title.setMaxLines(2);player.addView(title);
        Ui.gap(player,5,false);city=text("100,5 FM  Corinto • MG",15,false,LIGHT);city.setMaxLines(2);player.addView(city);
        Ui.gap(player,8,false);genre=text("Música",12,false,MUTED);player.addView(genre);
        Ui.gap(player,9,false);LinearLayout controls=Ui.row(this);player.addView(controls);
        TextView prev=button("◂",20,0xff382964,LIGHT,()->step(-1));prev.setContentDescription("Rádio anterior");controls.addView(prev,Ui.lp(d(46),d(46)));
        Ui.gap(controls,8,true);play=button("▶  Tocar",16,0xffe9e1ff,0xff211b39,()->toggle());play.setBackground(surface(0xffe9e1ff,0xffc7b5ff,26));controls.addView(play,Ui.weight(0,d(46),1));
        Ui.gap(controls,8,true);TextView next=button("▸",20,0xff382964,LIGHT,()->step(1));next.setContentDescription("Próxima rádio");controls.addView(next,Ui.lp(d(46),d(46)));
        Ui.gap(content,10,false);
        categoryScroll=new HorizontalScrollView(this);categoryScroll.setHorizontalScrollBarEnabled(false);categories=Ui.row(this);categories.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);categoryScroll.addView(categories,new HorizontalScrollView.LayoutParams(-2,-2));content.addView(categoryScroll,Ui.lp(-1,d(49)));
        renderCategories();Ui.gap(content,10,false);caption=text("Todas",13,false,MUTED);content.addView(caption,Ui.lp(-1,d(30)));
        rows=Ui.col(this);content.addView(rows,Ui.lp(-1,-2));
        if(tv)play.requestFocus();
    }
    private void renderCategories(){
        boolean hadFocus=categoryScroll.hasFocus();categories.removeAllViews();
        for(String x:classes){
            boolean selected=x.equals(category);
            TextView b=button(x,13,selected?MINT:CHIP,selected?0xff142a25:LIGHT,()->{category=x;query="";renderCategories();filter(false);});
            b.setPadding(d(16),0,d(16),0);categories.addView(b,Ui.lp(-2,d(45)));Ui.gap(categories,7,true);
        }
        for(int i=0;i<categories.getChildCount();i+=2){
            View child=categories.getChildAt(i);
            if(child instanceof TextView && ((TextView)child).getText().toString().equals(category)){
                if(tv&&hadFocus)child.requestFocus();
                else if(!tv)categoryScroll.post(()->categoryScroll.smoothScrollTo(child.getLeft(),0));
                break;
            }
        }
    }
    private boolean matches(Station s){
        switch(category){
            case "Todas":return true;
            case "Favoritas":case "Minhas rádios":return favorites.contains(s.id);
            case "Minas Gerais":return s.city.contains("• MG")||Ui.norm(s.city).contains("minas gerais")||"Regionais".equals(s.category);
            case "Evangélicas":return "Evangélicas".equals(s.category);
            case "Notícias e esportes":return "Notícias".equals(s.category)||"Esportes".equals(s.category);
            case "Música":return "Músicas".equals(s.category)||s.id.equals("portal-corinto");
            default:return true;
        }
    }
    private void filter(boolean focusRows){
        visible=new ArrayList<>();
        for(Station s:stations)if(matches(s)&&Ui.norm(s.name+" "+s.city+" "+s.category).contains(Ui.norm(query)))visible.add(s);
        caption.setText((query.isEmpty()?category:"Busca: "+query)+"  ·  "+visible.size());
        int sy=page.getScrollY();String focused=null;
        for(Map.Entry<String,LinearLayout> e:stationViews.entrySet())if(e.getValue().hasFocus()){focused=e.getKey();break;}
        rows.removeAllViews();stationViews.clear();
        for(Station s:visible){
            boolean chosen=s.id.equals(current.id),fav=favorites.contains(s.id);
            LinearLayout row=Ui.row(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(d(12),d(7),d(8),d(7));
            row.setBackground(round(chosen?PURPLE:CARD,16));rows.addView(row,Ui.lp(-1,d(tv?72:65)));Ui.gap(rows,6,false);
            LinearLayout description=Ui.col(this);description.setGravity(Gravity.CENTER_VERTICAL);description.setFocusable(true);description.setClickable(true);description.setBackground(surface(chosen?PURPLE:CARD,0xff423468,12));description.setPadding(d(2),0,d(3),0);
            TextView name=text(s.name,16,false,chosen?MINT:LIGHT);name.setMaxLines(1);name.setEllipsize(android.text.TextUtils.TruncateAt.END);description.addView(name);
            TextView sub=text(detail(s),12,false,MUTED);sub.setMaxLines(1);sub.setEllipsize(android.text.TextUtils.TruncateAt.END);description.addView(sub);
            description.setContentDescription(s.name+" "+detail(s));description.setOnClickListener(v->select(s,true));row.addView(description,Ui.weight(0,-1,1));Ui.gap(row,6,true);
            TextView heart=button(fav?"♥":"♡",24,chosen?PURPLE:CARD,fav?0xffff3554:0xffc9b8ff,()->toggleFavorite(s));heart.setContentDescription((fav?"Remover dos favoritos: ":"Favoritar: ")+s.name);row.addView(heart,Ui.lp(d(49),d(49)));
            stationViews.put(s.id,row);
        }
        if(visible.isEmpty()){TextView empty=text("Nenhuma estação encontrada.",16,false,MUTED);rows.addView(empty);}
        if(focusRows&&!visible.isEmpty())stationViews.get(visible.get(0).id).getChildAt(0).requestFocus();
        else if(focused!=null&&stationViews.containsKey(focused)&&tv)stationViews.get(focused).getChildAt(0).requestFocus();
        else page.post(()->page.scrollTo(0,sy));
    }
    private String detail(Station s){
        if(s.id.equals("portal-corinto"))return "100,5 FM  •  Corinto • MG";
        String f=Catalog.frequency(s.id);return f.isEmpty()?s.city:f+" FM  •  "+s.city;
    }
    private void showStation(Station s){
        title.setText(s.name);city.setText(detail(s));genre.setText(s.id.equals("portal-corinto")||s.category.equals("Músicas")?"Música":s.category);
    }
    private void select(Station s,boolean start){
        current=s;showStation(s);filter(false);if(start){manualPause=false;status.setText("Conectando…");send(RadioService.PLAY,s);}
    }
    private void send(String action,Station s){
        Intent intent=new Intent(this,RadioService.class).setAction(action);
        if(s!=null)intent.putExtra("id",s.id).putExtra("name",s.name).putExtra("url",s.url);
        try{if(Build.VERSION.SDK_INT>=26)startForegroundService(intent);else startService(intent);}
        catch(RuntimeException e){android.util.Log.e("RadioFireTV","Serviço de áudio indisponível",e);status.setText("Não foi possível iniciar. Tente Tocar.");}
    }
    private void toggle(){
        if(RadioService.active&&current.id.equals(RadioService.id)){
            manualPause=RadioService.playing||RadioService.connecting;send(RadioService.TOGGLE,null);
        }else select(current,true);
    }
    private void step(int delta){
        List<Station> a=visible.isEmpty()?stations:visible;if(a.isEmpty())return;
        int pos=0;for(int i=0;i<a.size();i++)if(a.get(i).id.equals(current.id)){pos=i;break;}
        select(a.get((pos+delta+a.size())%a.size()),true);
    }
    private void toggleFavorite(Station s){
        if(s.id.equals("portal-corinto")){Ui.toast(this,"Portal FM é sua favorita principal.");return;}
        if(!favorites.remove(s.id))favorites.add(s.id);
        getSharedPreferences("prefs",0).edit().putStringSet("favorites",new HashSet<>(favorites)).apply();filter(false);
    }
    private void refresh(){
        if(refreshing)return;refreshing=true;
        List<Station> before=new ArrayList<>(stations);
        io.execute(()->{
            try{
                List<Station> result=Catalog.refresh(this,before);
                handler.post(()->{if(isFinishing()||isDestroyed())return;refreshing=false;stations=result;
                    for(Station s:stations)if(s.id.equals(current.id)){
                        String oldUrl=current.url;current=s;showStation(s);
                        if(s.id.equals("portal-corinto")&&!manualPause&&!s.url.equals(oldUrl)&&!RadioService.playing)send(RadioService.PLAY,s);
                        break;
                    }
                    filter(false);
                });
            }catch(Exception ex){handler.post(()->{refreshing=false;if(!isFinishing()&&!isDestroyed())filter(false);});}
        });
    }
    private void search(boolean voice){
        if(voice){try{
            Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR");
            startActivityForResult(i,11);return;
        }catch(Exception ex){Ui.toast(this,"Pesquisa por voz indisponível.");}}
        EditText e=new EditText(this);e.setSingleLine(true);e.setHint("Nome ou categoria da rádio");e.setText(query);
        new AlertDialog.Builder(this).setTitle("Buscar rádio").setView(e).setPositiveButton("Buscar",(a,b)->{query=e.getText().toString();category="Todas";renderCategories();filter(true);}).setNeutralButton("Voz",(a,b)->search(true)).setNegativeButton("Cancelar",null).show();
    }
    @Override protected void onActivityResult(int r,int c,Intent i){
        super.onActivityResult(r,c,i);if(r==11&&c==RESULT_OK&&i!=null){ArrayList<String> found=i.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(found!=null&&!found.isEmpty()){query=found.get(0);category="Todas";renderCategories();filter(true);}}
    }
    private void settings(){
        String[] options={"Atualizar catálogo","Endereço da Portal FM","Verificar atualização","Limpar cache ("+Budget.mb(Budget.cache(this))+")","Parar reprodução"};
        new AlertDialog.Builder(this).setTitle("Menu • Rádio").setItems(options,(a,n)->{
            if(n==0)refresh();if(n==1)portalSource();if(n==2)ReleaseCheck.check(this,"Radio-0.3.0.apk",true);
            if(n==3){Budget.clear(getCacheDir());Ui.toast(this,"Cache limpo.");}
            if(n==4){manualPause=true;stopService(new Intent(this,RadioService.class));}
        }).show();
    }
    private void portalSource(){
        EditText e=new EditText(this);e.setSingleLine(true);e.setText(stations.get(0).url);
        new AlertDialog.Builder(this).setTitle("Portal FM 100,5 Corinto").setMessage("Use o endereço HTTPS de áudio fornecido pela emissora.").setView(e).setPositiveButton("Salvar",(a,b)->{
            String u=e.getText().toString().trim();if(!Catalog.https(u)){Ui.toast(this,"Endereço HTTPS inválido.");return;}
            Station s=Catalog.portal(u,"","Fonte informada pelo usuário");stations.set(0,s);Catalog.save(this,stations);select(s,true);
        }).setNegativeButton("Cancelar",null).show();
    }
    @Override public boolean onKeyDown(int key,KeyEvent e){
        if(key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||key==KeyEvent.KEYCODE_MEDIA_PLAY||key==KeyEvent.KEYCODE_MEDIA_PAUSE){toggle();return true;}
        if(key==KeyEvent.KEYCODE_MEDIA_NEXT){step(1);return true;}if(key==KeyEvent.KEYCODE_MEDIA_PREVIOUS){step(-1);return true;}
        if(key==KeyEvent.KEYCODE_MENU){settings();return true;}return super.onKeyDown(key,e);
    }
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);io.shutdownNow();super.onDestroy();}
}
