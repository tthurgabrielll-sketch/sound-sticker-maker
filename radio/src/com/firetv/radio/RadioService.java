package com.firetv.radio;

import android.app.*;
import android.content.*;
import android.media.session.*;
import android.os.*;
import androidx.media3.common.*;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
public class RadioService extends Service {
    public static final String PLAY="play",TOGGLE="toggle",STOP="stop",CHANNEL="radio_playback";
    static volatile String name="Portal FM",id="portal-corinto",status="Aguardando conexão";
    static volatile boolean playing=false,connecting=false,active=false;
    private ExoPlayer player;
    private MediaSession session;
    private final Handler h=new Handler(Looper.getMainLooper());
    private String url="",backup="";
    private boolean want=false;
    private int retry=0,generation=0;
    @Override public void onCreate(){
        super.onCreate();active=true;
        session=new MediaSession(this,"RadioFireTV");
        session.setCallback(new MediaSession.Callback(){
            @Override public void onPlay(){if(!want&&Catalog.https(url)){want=true;retry=0;prepare();}}
            @Override public void onPause(){pause();}
            @Override public void onStop(){stopSelf();}
        });
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);session.setActive(true);
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel c=new NotificationChannel(CHANNEL,"Rádio ao vivo",NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(c);
        }
    }
    @Override public int onStartCommand(Intent i,int flags,int sid){
        startForeground(10,notification());
        if(i==null)return START_NOT_STICKY;
        String action=i.getAction();
        if(PLAY.equals(action)){
            String u=i.getStringExtra("url");
            if(!Catalog.https(u)){status="Endereço de áudio indisponível";notifyState();return START_NOT_STICKY;}
            id=i.getStringExtra("id");name=i.getStringExtra("name");url=u;backup=i.getStringExtra("backup");if(!Catalog.https(backup)||backup.equals(url))backup="";retry=0;want=true;prepare();
        }else if(TOGGLE.equals(action)){
            if(want)pause();else if(Catalog.https(url)){want=true;retry=0;prepare();}
        }else if(STOP.equals(action)){want=false;stopSelf();}
        return START_NOT_STICKY;
    }
    private void pause(){want=false;release();status="Pausado";notifyState();}
    private void release(){
        generation++;h.removeCallbacksAndMessages(null);playing=false;connecting=false;
        if(player!=null){ExoPlayer p=player;player=null;try{p.release();}catch(Exception ignored){}}
    }
    private void prepare(){
        release();if(!want||!Catalog.https(url))return;
        final int gen=generation;status="Conectando…";connecting=true;notifyState();
        try{
            DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setUserAgent("RadioFM/1.0 Android")
                    .setConnectTimeoutMs(6000).setReadTimeoutMs(9000).setAllowCrossProtocolRedirects(false);
            DefaultLoadControl buffer=new DefaultLoadControl.Builder().setBufferDurationsMs(1500,12000,350,750).build();
            ExoPlayer p=new ExoPlayer.Builder(this)
                    .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(http))
                    .setLoadControl(buffer).build();
            player=p;p.setWakeMode(C.WAKE_MODE_LOCAL);
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),true);
            p.setHandleAudioBecomingNoisy(true);
            p.addListener(new Player.Listener(){
                @Override public void onIsPlayingChanged(boolean value){
                    if(gen!=generation)return;
                    playing=value;
                    if(value){connecting=false;retry=0;status="AO VIVO";}
                    else if(want){connecting=p.getPlaybackState()!=Player.STATE_READY;status=connecting?"Carregando áudio…":"Pausado por outro aplicativo";}
                    else{connecting=false;status="Pausado";}
                    notifyState();
                }
                @Override public void onPlaybackStateChanged(int state){
                    if(gen!=generation)return;
                    if(state==Player.STATE_BUFFERING&&want){connecting=true;playing=false;status="Carregando áudio…";notifyState();h.postDelayed(()->{if(gen==generation&&want&&p.getPlaybackState()==Player.STATE_BUFFERING&&!playing)failed(gen);},18000);}
                    else if(state==Player.STATE_ENDED&&want){h.post(()->failed(gen));}
                }
                @Override public void onPlayerError(PlaybackException error){
                    android.util.Log.w("RadioFireTV","Áudio: "+error.getErrorCodeName());
                    h.post(()->failed(gen));
                }
                @Override public void onPlayWhenReadyChanged(boolean ready,int reason){
                    if(gen!=generation)return;
                    if(!ready&&reason==Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS){want=false;connecting=false;playing=false;status="Pausado por outro aplicativo";notifyState();}
                }
            });
            p.setMediaItem(MediaItem.fromUri(url));p.prepare();p.play();
            h.postDelayed(()->{if(gen==generation&&want&&connecting&&!playing)failed(gen);},15000);
        }catch(RuntimeException e){android.util.Log.e("RadioFireTV","Preparação do áudio falhou",e);failed(gen);}
    }
    private void failed(int gen){
        if(gen!=generation)return;release();if(!want)return;
        retry++;
        if(retry==1&&!backup.isEmpty()){String first=url;url=backup;backup=first;status="Tentando a fonte alternativa…";}
        else if(retry>=4){want=false;connecting=false;status="Sem sinal • pressione Tocar para tentar novamente";notifyState();return;}
        else status="Sem sinal • reconectando";
        connecting=true;notifyState();
        int delay=Math.min(10000,1000*retry);
        h.postDelayed(()->{if(want)prepare();},delay);
    }
    private PendingIntent pending(String action,int req){
        return PendingIntent.getService(this,req,new Intent(this,RadioService.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private Notification notification(){
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(name).setContentText(status)
                .setContentIntent(open).setOngoing(want).setOnlyAlertOnce(true)
                .addAction(playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,want?"Pausar":"Tocar",pending(TOGGLE,1))
                .addAction(android.R.drawable.ic_menu_close_clear_cancel,"Parar",pending(STOP,2))
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0)).build();
    }
    private void notifyState(){
        if(session==null)return;
        int state=playing?PlaybackState.STATE_PLAYING:(connecting?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PAUSED);
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP)
                .setState(state,PlaybackState.PLAYBACK_POSITION_UNKNOWN,playing?1f:0f).build());
        session.setMetadata(new android.media.MediaMetadata.Builder().putString(android.media.MediaMetadata.METADATA_KEY_TITLE,name).build());
        getSystemService(NotificationManager.class).notify(10,notification());
    }
    @Override public void onDestroy(){want=false;release();session.release();stopForeground(true);active=false;status="Pausado";super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}
