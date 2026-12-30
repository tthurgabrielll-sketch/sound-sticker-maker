package com.firetv.radio;
import android.app.*;import android.content.*;import android.media.*;import android.media.session.*;import android.os.*;import android.graphics.Color;import java.io.IOException;
public class RadioService extends Service {
 public static final String PLAY="play",TOGGLE="toggle",STOP="stop",CHANNEL="radio_playback";
 static volatile String name="Portal FM",id="portal-corinto",status="Aguardando conexão";static volatile boolean playing=false,active=false;
 private MediaPlayer player;private MediaSession session;private AudioManager audio;private Handler h=new Handler(Looper.getMainLooper());private String url="";private int focusRetry;private boolean want=false,focusPaused=false;private int retry=0,generation=0;
 private final AudioManager.OnAudioFocusChangeListener focus=change->h.post(()->{
   if(change==AudioManager.AUDIOFOCUS_GAIN&&focusPaused){focusPaused=false;if(want)prepare();}
   else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){focusPaused=want;release();status="Pausado por outro aplicativo";notifyState();}
   else if(change==AudioManager.AUDIOFOCUS_LOSS){want=false;focusPaused=false;release();status="Pausado";notifyState();}
 });
 @Override public void onCreate(){super.onCreate();active=true;audio=(AudioManager)getSystemService(AUDIO_SERVICE);session=new MediaSession(this,"RadioFireTV");session.setCallback(new MediaSession.Callback(){@Override public void onPlay(){if(!want){want=true;prepare();}}@Override public void onPause(){pause();}@Override public void onStop(){stopSelf();}});session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);session.setActive(true);if(Build.VERSION.SDK_INT>=26){NotificationChannel n=new NotificationChannel(CHANNEL,"Rádio ao vivo",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager.class).createNotificationChannel(n);}}
 @Override public int onStartCommand(Intent i,int flags,int startId){startForeground(10,notification());if(i==null)return START_NOT_STICKY;String action=i.getAction();
  if(PLAY.equals(action)){String u=i.getStringExtra("url");if(!Catalog.https(u)){status="Fonte de áudio ainda não disponível";notifyState();return START_NOT_STICKY;}id=i.getStringExtra("id");name=i.getStringExtra("name");url=u;retry=0;focusRetry=0;want=true;focusPaused=false;prepare();}
  else if(TOGGLE.equals(action)){if(want&&!focusPaused)pause();else if(Catalog.https(url)){want=true;focusPaused=false;retry=0;prepare();}}
  else if(STOP.equals(action)){want=false;stopSelf();}
  return START_NOT_STICKY;
 }
 private void pause(){want=false;focusPaused=false;release();audio.abandonAudioFocus(focus);status="Pausado";notifyState();}
 private void release(){generation++;playing=false;h.removeCallbacksAndMessages(null);if(player!=null){try{player.reset();player.release();}catch(Exception ignored){}player=null;}}
 private void prepare(){
  release();if(!want||focusPaused||!Catalog.https(url))return;
  if(audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){status="Aguardando foco de áudio";notifyState();if(want&&focusRetry++<8)h.postDelayed(()->{if(want&&!focusPaused)prepare();},1500);return;}
  final int gen=generation;status="Conectando…";notifyState();
  try{MediaPlayer p=new MediaPlayer();player=p;p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
   p.setOnPreparedListener(m->{if(gen!=generation||!want)return;try{m.start();playing=true;retry=0;focusRetry=0;status="AO VIVO";notifyState();}catch(Exception e){failed(gen);}});
   p.setOnErrorListener((m,w,e)->{failed(gen);return true;});p.setOnCompletionListener(m->failed(gen));
   java.util.Map<String,String> headers=new java.util.HashMap<>();headers.put("User-Agent","RadioFM/1.0 Android");headers.put("Icy-MetaData","0");p.setDataSource(this,android.net.Uri.parse(url),headers);p.prepareAsync();h.postDelayed(()->{if(gen==generation&&!playing&&want)failed(gen);},20000);
  }catch(Exception e){failed(gen);}
 }
 private void failed(int gen){if(gen!=generation)return;release();if(!want||focusPaused)return;status="Sem sinal • reconectando ("+(retry+1)+")";notifyState();int delay=Math.min(30000,2000*(++retry));h.postDelayed(()->{if(want&&!focusPaused)prepare();},delay);}
 private PendingIntent pending(String a,int code){Intent i=new Intent(this,RadioService.class).setAction(a);return PendingIntent.getService(this,code,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 private Notification notification(){Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);return b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(name).setContentText(status).setContentIntent(open).setOngoing(want).setOnlyAlertOnce(true).addAction(playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,playing?"Pausar":"Tocar",pending(TOGGLE,1)).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Parar",pending(STOP,2)).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0)).build();}
 private void notifyState(){int state=playing?PlaybackState.STATE_PLAYING:(want&&!focusPaused?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PAUSED);session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP).setState(state,PlaybackState.PLAYBACK_POSITION_UNKNOWN,playing?1f:0f).build());session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,name).build());getSystemService(NotificationManager.class).notify(10,notification());}
 @Override public void onDestroy(){want=false;release();audio.abandonAudioFocus(focus);session.release();stopForeground(true);active=false;status="Pausado";super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
