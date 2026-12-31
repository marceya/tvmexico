package mx.mexicotv.player;

import android.content.Intent;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@androidx.media3.common.util.UnstableApi
public final class RadioPlaybackService extends MediaSessionService {
 public static final String ACTION_PLAY="mx.mexicotv.player.action.PLAY_RADIO";
 public static final String ACTION_STOP="mx.mexicotv.player.action.STOP_RADIO";
 public static final String ACTION_RESUME="mx.mexicotv.player.action.RESUME_RADIO";
 public static final String EXTRA_URL="radio_url";
 public static final String EXTRA_TITLE="radio_title";
 public static final String EXTRA_AUTH_TOKEN="auth_token";
 private static final String PREFS="radio_playback";
 private static final String CHANNEL_ID="mexicotv_radio_playback";
 private static final int NOTIFICATION_ID=31701;
 private static final long WATCHDOG_INTERVAL_MS=30000L;
 private static final long BUFFER_STALL_MS=45000L;
 private static final long RETRY_STALL_MS=60000L;
 private ExoPlayer player;
 private MediaSession session;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final ExecutorService resolver=Executors.newSingleThreadExecutor();
 private int retryCount=0;
 private int resolveGeneration=0;
 private boolean desiredPlaying=false;
 private long bufferingSinceMs=0L;
 private long readyButStoppedSinceMs=0L;
 private Runnable retryTask;
 private Runnable stablePlaybackReset;
 private final Runnable watchdog=new Runnable(){
  @Override public void run(){
   if(player!=null&&desiredPlaying&&player.getPlayWhenReady()){
    long now=SystemClock.elapsedRealtime();
    int state=player.getPlaybackState();
    if(state==Player.STATE_BUFFERING){
     if(bufferingSinceMs==0L)bufferingSinceMs=now;
     if(now-bufferingSinceMs>=BUFFER_STALL_MS)scheduleRetry("buffering_timeout");
    }else if(state==Player.STATE_READY&&player.getPlaybackSuppressionReason()==Player.PLAYBACK_SUPPRESSION_REASON_NONE&&!player.isPlaying()){
     if(readyButStoppedSinceMs==0L)readyButStoppedSinceMs=now;
     if(now-readyButStoppedSinceMs>=RETRY_STALL_MS)scheduleRetry("ready_without_audio");
    }else{
     bufferingSinceMs=0L;
     readyButStoppedSinceMs=0L;
    }
   }
   if(desiredPlaying)handler.postDelayed(this,WATCHDOG_INTERVAL_MS);
  }
 };

 @Override public void onCreate(){
  super.onCreate();
  AudioAttributes audio=new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build();
  DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory()
    .setUserAgent("MexicoTV/4.0")
    .setConnectTimeoutMs(12000)
    .setReadTimeoutMs(25000)
    .setAllowCrossProtocolRedirects(true)
    .setDefaultRequestProperties(java.util.Collections.unmodifiableMap(new java.util.HashMap<String,String>(){{put("Accept","audio/*,application/vnd.apple.mpegurl,application/x-mpegURL,application/dash+xml,*/*");put("Icy-MetaData","1");}}));
  DefaultLoadControl loadControl=new DefaultLoadControl.Builder()
    .setBufferDurationsMs(8000,30000,1500,3000)
    .setPrioritizeTimeOverSizeThresholds(true)
    .build();
  player=new ExoPlayer.Builder(this)
    .setWakeMode(C.WAKE_MODE_NETWORK)
    .setLoadControl(loadControl)
    .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(http))
    .build();
  player.setAudioAttributes(audio,true);
  player.setHandleAudioBecomingNoisy(true);
  player.addListener(new Player.Listener(){
   @Override public void onPlaybackStateChanged(int state){
    if(state==Player.STATE_BUFFERING){if(bufferingSinceMs==0L)bufferingSinceMs=SystemClock.elapsedRealtime();}
    else bufferingSinceMs=0L;
    if(state==Player.STATE_READY){readyButStoppedSinceMs=0L;clearLastError();}
    if(state==Player.STATE_ENDED)scheduleRetry("stream_ended");
   }
   @Override public void onPlayerError(PlaybackException error){
    saveError(error.getErrorCodeName());
    scheduleRetry(error.getErrorCodeName());
   }
   @Override public void onIsPlayingChanged(boolean playing){
    if(playing){
     readyButStoppedSinceMs=0L;
     if(stablePlaybackReset!=null)handler.removeCallbacks(stablePlaybackReset);
     stablePlaybackReset=()->{if(player!=null&&player.isPlaying()){retryCount=0;getSharedPreferences(PREFS,MODE_PRIVATE).edit().putInt("retry_count",0).apply();}};
     handler.postDelayed(stablePlaybackReset,45000L);
    }else if(stablePlaybackReset!=null){
     handler.removeCallbacks(stablePlaybackReset);
     stablePlaybackReset=null;
    }
   }
  });
  session=new MediaSession.Builder(this,player).build();
  // El watchdog sólo se activa durante la reproducción de radio.
 }
 @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo){return session;}
 @Override public void onUpdateNotification(MediaSession mediaSession,boolean startInForegroundRequired){
  if(desiredPlaying&&!startInForegroundRequired){
   ensureRadioForegroundNotification();
   return;
  }
  super.onUpdateNotification(mediaSession,startInForegroundRequired);
 }
 private void ensureRadioForegroundNotification(){
  try{
   NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
   if(Build.VERSION.SDK_INT>=26&&manager!=null&&manager.getNotificationChannel(CHANNEL_ID)==null)
    manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID,"Radio de México TV",NotificationManager.IMPORTANCE_LOW));
   Intent stop=new Intent(this,RadioPlaybackService.class).setAction(ACTION_STOP)
     .putExtra(EXTRA_AUTH_TOKEN,getSharedPreferences(PREFS,MODE_PRIVATE).getString("service_token",""));
   PendingIntent stopPending=PendingIntent.getService(this,NOTIFICATION_ID,stop,
     PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
   Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL_ID):new Notification.Builder(this);
   builder.setSmallIcon(R.drawable.ic_mexico_tv).setContentTitle(getSharedPreferences(PREFS,MODE_PRIVATE).getString("title","Radio"))
     .setContentText("México TV · Reproducción en segundo plano")
     .setCategory(Notification.CATEGORY_TRANSPORT).setVisibility(Notification.VISIBILITY_PUBLIC)
     .setOngoing(true).setOnlyAlertOnce(true)
     .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"Detener",stopPending).build());
   Notification notification=builder.build();
   if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION_ID,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
   else startForeground(NOTIFICATION_ID,notification);
  }catch(RuntimeException error){saveError("FOREGROUND_NOTIFICATION_"+error.getClass().getSimpleName());}
 }

 @Override public int onStartCommand(Intent intent,int flags,int startId){
  int baseResult=super.onStartCommand(intent,flags,startId);
  if(intent==null){
   String savedUrl=getSharedPreferences(PREFS,MODE_PRIVATE).getString("url","");
   String savedTitle=getSharedPreferences(PREFS,MODE_PRIVATE).getString("title","Radio");
   if(validStreamUrl(savedUrl)&&getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("playing",false)){
    desiredPlaying=true;
    ensureRadioForegroundNotification();
    startWatchdog();
    startRadio(savedUrl,savedTitle,false);
    return START_STICKY;
   }
   return baseResult;
  }
  String action=intent.getAction();
  if((ACTION_STOP.equals(action)||ACTION_PLAY.equals(action)||ACTION_RESUME.equals(action))&&!authorized(intent))return START_NOT_STICKY;
  if(ACTION_STOP.equals(action)){
   desiredPlaying=false;
   handler.removeCallbacks(watchdog);
   resolveGeneration++;
   getSharedPreferences(PREFS,MODE_PRIVATE).edit().clear().putBoolean("playing",false).apply();
   cancelRetry();
   retryCount=0;
   if(player!=null){try{player.stop();player.clearMediaItems();}catch(RuntimeException ignored){}}
   pauseAllPlayersAndStopSelf();
   return START_NOT_STICKY;
  }
  if(ACTION_RESUME.equals(action)){
   String savedUrl=getSharedPreferences(PREFS,MODE_PRIVATE).getString("url",intent.getStringExtra(EXTRA_URL));
   String savedTitle=getSharedPreferences(PREFS,MODE_PRIVATE).getString("title",intent.getStringExtra(EXTRA_TITLE));
   if(!getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("playing",false)||!validStreamUrl(savedUrl))return START_NOT_STICKY;
   desiredPlaying=true;ensureRadioForegroundNotification();startWatchdog();
   if(player==null||player.getPlaybackState()==Player.STATE_IDLE||player.getPlaybackState()==Player.STATE_ENDED||player.getPlayerError()!=null)startRadio(savedUrl,savedTitle,false);
   else if(!player.getPlayWhenReady())player.play();
   return START_STICKY;
  }
  if(ACTION_PLAY.equals(action)){
   String url=intent.getStringExtra(EXTRA_URL),title=intent.getStringExtra(EXTRA_TITLE);
   if(!validStreamUrl(url))return START_NOT_STICKY;
   desiredPlaying=true;
   startWatchdog();
   getSharedPreferences(PREFS,MODE_PRIVATE).edit()
     .putString("url",url).putString("title",title==null?"Radio":title)
     .putBoolean("playing",true).putInt("retry_count",0).apply();
   ensureRadioForegroundNotification();
   startRadio(url,title,true);
   return START_STICKY;
  }
  return baseResult;
 }

 private boolean authorized(Intent intent){
  String expected=getSharedPreferences(PREFS,MODE_PRIVATE).getString("service_token","");
  String supplied=intent.getStringExtra(EXTRA_AUTH_TOKEN);
  return !expected.isEmpty()&&expected.equals(supplied);
 }
 private boolean validStreamUrl(String url){
  try{
   android.net.Uri u=android.net.Uri.parse(url);
   String scheme=u.getScheme();
   return ("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme))&&u.getHost()!=null&&u.getUserInfo()==null;
  }catch(Exception e){return false;}
 }
 private void startWatchdog(){
  handler.removeCallbacks(watchdog);
  if(desiredPlaying)handler.postDelayed(watchdog,WATCHDOG_INTERVAL_MS);
 }
 private void cancelRetry(){
  if(retryTask!=null){handler.removeCallbacks(retryTask);retryTask=null;}
  if(stablePlaybackReset!=null){handler.removeCallbacks(stablePlaybackReset);stablePlaybackReset=null;}
 }
 private void startRadio(String url,String title,boolean resetRetries){
  if(player==null||!desiredPlaying)return;
  cancelRetry();
  try{player.stop();}catch(RuntimeException ignored){}
  bufferingSinceMs=0L;
  readyButStoppedSinceMs=0L;
  if(resetRetries)retryCount=0;
  final int token=++resolveGeneration;
  final String stationTitle=title==null?"Radio":title;
  boolean needsResolve=isPlaylistReference(url);
  if(!needsResolve){
   playResolved(url,stationTitle,isHlsUrl(url),token);
   return;
  }
  handler.post(()->{
   if(player!=null&&desiredPlaying&&token==resolveGeneration)player.setPlayWhenReady(true);
  });
  try{resolver.execute(()->{
   ResolvedStream resolved;
   try{resolved=resolvePlaylist(url);}catch(Exception e){resolved=new ResolvedStream(url,false);}
   final ResolvedStream result=resolved;
   handler.post(()->{
    if(player!=null&&desiredPlaying&&token==resolveGeneration)playResolved(result.url,stationTitle,result.hls,token);
   });
  });}catch(java.util.concurrent.RejectedExecutionException error){scheduleRetry("resolver_unavailable");}
 }
 private boolean isPlaylistReference(String url){
  String path=android.net.Uri.parse(url).getPath();
  if(path==null)return false;
  String p=path.toLowerCase(Locale.ROOT);
  return p.endsWith(".m3u")||p.endsWith(".pls");
 }
 private boolean isHlsUrl(String url){
  String path=android.net.Uri.parse(url).getPath();
  return path!=null&&path.toLowerCase(Locale.ROOT).endsWith(".m3u8");
 }
 private static final class ResolvedStream{
  final String url;final boolean hls;
  ResolvedStream(String url,boolean hls){this.url=url;this.hls=hls;}
 }
 private ResolvedStream resolvePlaylist(String source)throws Exception{
  HttpURLConnection connection=(HttpURLConnection)new URL(source).openConnection();
  connection.setConnectTimeout(12000);
  connection.setReadTimeout(12000);
  connection.setInstanceFollowRedirects(true);
  connection.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android) MexicoTV/3.16");
  connection.setRequestProperty("Accept","audio/*,application/vnd.apple.mpegurl,application/x-mpegURL,text/plain,*/*");
  try{
   int status=connection.getResponseCode();
   if(status<200||status>=300)return new ResolvedStream(source,false);
   String finalUrl=connection.getURL().toString();
   String type=connection.getContentType();
   if(type!=null){String normalizedType=type.toLowerCase(Locale.ROOT);boolean playlistType=normalizedType.contains("mpegurl")||normalizedType.contains("scpls");if(!playlistType&&(normalizedType.startsWith("audio/")||normalizedType.startsWith("video/")||normalizedType.contains("octet-stream")))return new ResolvedStream(finalUrl,false);}
   StringBuilder body=new StringBuilder();
   try(InputStream in=connection.getInputStream();BufferedReader reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
    String line;
    while((line=reader.readLine())!=null&&body.length()<65536){body.append(line).append('\n');}
   }
   String text=body.toString();
   boolean hls=text.contains("#EXT-X-TARGETDURATION")||text.contains("#EXT-X-STREAM-INF")||text.contains("#EXT-X-MEDIA-SEQUENCE");
   if(hls)return new ResolvedStream(finalUrl,true);
   for(String raw:text.split("\\r?\\n")){
    String line=raw.trim();
    if(line.isEmpty()||line.startsWith("#"))continue;
    if(line.regionMatches(true,0,"File1=",0,6))line=line.substring(6).trim();
    if(line.regionMatches(true,0,"http://",0,7)||line.regionMatches(true,0,"https://",0,8)){
     try{return new ResolvedStream(new URL(new URL(finalUrl),line).toString(),isHlsUrl(line));}
     catch(Exception ignored){}
    }
   }
   for(String raw:text.split("\\r?\\n")){
    String line=raw.trim();
    if(line.regionMatches(true,0,"File1=",0,6)){
     String target=line.substring(6).trim();
     if(validStreamUrl(target))return new ResolvedStream(target,isHlsUrl(target));
    }
   }
   return new ResolvedStream(finalUrl,false);
  }finally{connection.disconnect();}
 }
 private void playResolved(String url,String title,boolean hls,int token){
  if(player==null||!desiredPlaying||token!=resolveGeneration||!validStreamUrl(url))return;
  MediaMetadata metadata=new MediaMetadata.Builder().setTitle(title).setArtist("México TV · Radio").build();
  MediaItem.Builder item=new MediaItem.Builder().setUri(url).setMediaMetadata(metadata);
  String path=android.net.Uri.parse(url).getPath();
  String lower=path==null?"":path.toLowerCase(Locale.ROOT);
  if(hls||lower.endsWith(".m3u8")||lower.endsWith(".m3u"))item.setMimeType(MimeTypes.APPLICATION_M3U8);
  else if(lower.endsWith(".mpd"))item.setMimeType(MimeTypes.APPLICATION_MPD);
  else if(lower.endsWith(".mp3"))item.setMimeType("audio/mpeg");
  else if(lower.endsWith(".aac")||lower.endsWith(".aacp"))item.setMimeType("audio/aac");
  else if(lower.endsWith(".m4a"))item.setMimeType("audio/mp4");
  else if(lower.endsWith(".ogg")||lower.endsWith(".opus"))item.setMimeType("audio/ogg");
  else if(lower.endsWith(".flac"))item.setMimeType("audio/flac");
  else if(lower.endsWith(".wav"))item.setMimeType("audio/wav");
  try{
   player.setMediaItem(item.build());
   player.prepare();
   player.play();
   getSharedPreferences(PREFS,MODE_PRIVATE).edit().putBoolean("playing",true).putString("resolved_url",url).apply();
  }catch(RuntimeException error){
   saveError("PLAYER_SETUP_"+error.getClass().getSimpleName());
   scheduleRetry("player_setup");
  }
 }
 private void scheduleRetry(String reason){
  if(player==null||!desiredPlaying||retryTask!=null)return;
  retryCount=Math.min(20,retryCount+1);
  try{player.stop();player.clearMediaItems();}catch(RuntimeException ignored){}
  long delay=Math.min(60000L,3000L*(1L<<Math.min(4,retryCount-1)));
  getSharedPreferences(PREFS,MODE_PRIVATE).edit().putBoolean("playing",true)
    .putInt("retry_count",retryCount).putString("last_retry_reason",reason==null?"unknown":reason)
    .putLong("last_retry_at",System.currentTimeMillis()).apply();
  retryTask=()->{
   retryTask=null;
   if(player!=null&&desiredPlaying){
    String url=getSharedPreferences(PREFS,MODE_PRIVATE).getString("url","");
    String title=getSharedPreferences(PREFS,MODE_PRIVATE).getString("title","Radio");
    if(validStreamUrl(url))startRadio(url,title,false);
   }
  };
  handler.postDelayed(retryTask,delay);
 }
 private void saveError(String error){
  getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString("last_error",error==null?"unknown":error)
    .putLong("last_error_at",System.currentTimeMillis()).apply();
 }
 private void clearLastError(){
  getSharedPreferences(PREFS,MODE_PRIVATE).edit().remove("last_error").apply();
 }
 @Override public void onDestroy(){
  handler.removeCallbacks(watchdog);
  cancelRetry();
  resolveGeneration++;
  resolver.shutdownNow();
  if(session!=null){session.release();session=null;}
  if(player!=null){try{player.release();}catch(RuntimeException ignored){}player=null;}
  super.onDestroy();
 }
}
