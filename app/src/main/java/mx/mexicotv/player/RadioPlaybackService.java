package mx.mexicotv.player;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import java.util.Locale;

@androidx.media3.common.util.UnstableApi
public final class RadioPlaybackService extends MediaSessionService {
 public static final String ACTION_PLAY="mx.mexicotv.player.action.PLAY_RADIO";
 public static final String ACTION_STOP="mx.mexicotv.player.action.STOP_RADIO";
 public static final String EXTRA_URL="radio_url";
 public static final String EXTRA_TITLE="radio_title";
 public static final String EXTRA_AUTH_TOKEN="auth_token";
 private ExoPlayer player;
 private MediaSession session;
 private final Handler retryHandler=new Handler(Looper.getMainLooper());
 private int retryCount=0;
 private Runnable retryTask;
 private Runnable stablePlaybackReset;

 @Override public void onCreate(){
  super.onCreate();
  AudioAttributes audio=new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build();
  // ExoPlayer administra CPU + Wi-Fi locks solo mientras reproduce o mantiene el búfer.
  player=new ExoPlayer.Builder(this).setWakeMode(C.WAKE_MODE_NETWORK).build();
  player.setAudioAttributes(audio,true);
  player.addListener(new Player.Listener(){
   @Override public void onIsPlayingChanged(boolean playing){
    if(playing){
     getSharedPreferences("radio_playback",MODE_PRIVATE).edit().putBoolean("playing",true).apply();
     if(stablePlaybackReset!=null)retryHandler.removeCallbacks(stablePlaybackReset);
     stablePlaybackReset=()->{if(player!=null&&player.isPlaying())retryCount=0;};
     retryHandler.postDelayed(stablePlaybackReset,30000L);
    }else{
     if(player!=null&&!player.getPlayWhenReady())getSharedPreferences("radio_playback",MODE_PRIVATE).edit().putBoolean("playing",false).apply();
     if(stablePlaybackReset!=null){retryHandler.removeCallbacks(stablePlaybackReset);stablePlaybackReset=null;}
    }
   }
   @Override public void onPlaybackStateChanged(int state){
    if(state==Player.STATE_ENDED)scheduleRetry();
   }
   @Override public void onPlayerError(PlaybackException error){scheduleRetry();}
  });
  session=new MediaSession.Builder(this,player).build();
 }
 @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo){return session;}
 @Override public int onStartCommand(Intent intent,int flags,int startId){
  // MediaSessionService must receive every start intent so it can manage media-button
  // events, crash recovery and the foreground media notification lifecycle.
  int baseResult=super.onStartCommand(intent,flags,startId);
  if(intent==null){
   String savedUrl=getSharedPreferences("radio_playback",MODE_PRIVATE).getString("url",""),savedTitle=getSharedPreferences("radio_playback",MODE_PRIVATE).getString("title","Radio");
   if(validStreamUrl(savedUrl)&&getSharedPreferences("radio_playback",MODE_PRIVATE).getBoolean("playing",false)){startRadio(savedUrl,savedTitle);return START_STICKY;}
   return baseResult;
  }
  String action=intent.getAction();
  if((ACTION_STOP.equals(action)||ACTION_PLAY.equals(action))&&!authorized(intent))return START_NOT_STICKY;
  if(ACTION_STOP.equals(action)){
   getSharedPreferences("radio_playback",MODE_PRIVATE).edit().clear().apply();
   if(retryTask!=null){retryHandler.removeCallbacks(retryTask);retryTask=null;}
   retryCount=5;
   if(player!=null)player.stop();
   pauseAllPlayersAndStopSelf();
   return START_NOT_STICKY;
  }
  if(ACTION_PLAY.equals(action)){
   String url=intent.getStringExtra(EXTRA_URL),title=intent.getStringExtra(EXTRA_TITLE);
   if(!validStreamUrl(url))return START_NOT_STICKY;
   getSharedPreferences("radio_playback",MODE_PRIVATE).edit().putString("url",url).putString("title",title==null?"Radio":title).putBoolean("playing",true).apply();
   startRadio(url,title);
   return START_STICKY;
  }
  return baseResult;
 }
 private boolean authorized(Intent intent){String expected=getSharedPreferences("radio_playback",MODE_PRIVATE).getString("service_token",""),supplied=intent.getStringExtra(EXTRA_AUTH_TOKEN);return !expected.isEmpty()&&expected.equals(supplied);}
 private boolean validStreamUrl(String url){try{android.net.Uri u=android.net.Uri.parse(url);String scheme=u.getScheme();return ("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme))&&u.getHost()!=null&&u.getUserInfo()==null;}catch(Exception e){return false;}}
 private void startRadio(String url,String title){
  MediaMetadata metadata=new MediaMetadata.Builder().setTitle(title==null?"Radio":title).setArtist("México TV · Radio").build();
  MediaItem.Builder item=new MediaItem.Builder().setUri(url).setMediaMetadata(metadata);
  String path=android.net.Uri.parse(url).getPath();String lower=path==null?"":path.toLowerCase(Locale.ROOT);
  if(lower.endsWith(".m3u8")||lower.endsWith(".m3u"))item.setMimeType(MimeTypes.APPLICATION_M3U8);
  if(retryTask!=null){retryHandler.removeCallbacks(retryTask);retryTask=null;}
  if(stablePlaybackReset!=null){retryHandler.removeCallbacks(stablePlaybackReset);stablePlaybackReset=null;}
  retryCount=0;player.setMediaItem(item.build());player.prepare();player.play();
 }
 private void scheduleRetry(){
  if(player==null||retryTask!=null)return;
  if(retryCount>=5){player.pause();getSharedPreferences("radio_playback",MODE_PRIVATE).edit().putBoolean("playing",false).apply();return;}
  retryCount++;
  long delay=Math.min(30000L,3000L*(1L<<(retryCount-1)));
  retryTask=()->{retryTask=null;if(player!=null){player.prepare();player.play();}};
  retryHandler.postDelayed(retryTask,delay);
 }
 @Override public void onDestroy(){
  if(retryTask!=null){retryHandler.removeCallbacks(retryTask);retryTask=null;}
  if(stablePlaybackReset!=null){retryHandler.removeCallbacks(stablePlaybackReset);stablePlaybackReset=null;}
  if(session!=null){session.release();session=null;}
  if(player!=null){player.release();player=null;}
  super.onDestroy();
 }
}