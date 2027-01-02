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
import java.io.ByteArrayOutputStream;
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
 public static final String ACTION_SET_MUTE="mx.mexicotv.player.action.SET_MUTE";
 public static final String ACTION_SET_EQUALIZER="mx.mexicotv.player.action.SET_EQUALIZER";
 public static final String EXTRA_EQ_ENABLED="eq_enabled",EXTRA_EQ_LEVELS="eq_levels";
 public static final String EXTRA_MUTED="muted";
 private float lastAudibleVolume=1f;
 private NativeAudioEqualizer nativeEqualizer;
 private boolean equalizerEnabled=false;
 private int[] equalizerLevels=new int[]{0,0,0,0,0};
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
  equalizerEnabled=getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("native_eq_enabled",false);String savedEq=getSharedPreferences(PREFS,MODE_PRIVATE).getString("native_eq_levels","0,0,0,0,0");try{String[] parts=savedEq.split(",");for(int i=0;i<Math.min(5,parts.length);i++)equalizerLevels[i]=Integer.parseInt(parts[i]);}catch(RuntimeException ignored){}
  if(getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("muted",false))player.setVolume(0f);
  getSharedPreferences(PREFS,MODE_PRIVATE).edit().putInt("audio_session_id",player.getAudioSessionId()).apply();applyNativeEqualizer();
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
  if((ACTION_STOP.equals(action)||ACTION_PLAY.equals(action)||ACTION_RESUME.equals(action)||ACTION_SET_MUTE.equals(action)||ACTION_SET_EQUALIZER.equals(action))&&!authorized(intent))return START_NOT_STICKY;
  if(ACTION_SET_MUTE.equals(action)){boolean muted=intent.getBooleanExtra(EXTRA_MUTED,false);if(player!=null){if(muted){if(player.getVolume()>0.001f)lastAudibleVolume=player.getVolume();player.setVolume(0f);}else player.setVolume(Math.max(0.05f,lastAudibleVolume));}getSharedPreferences(PREFS,MODE_PRIVATE).edit().putBoolean("muted",muted).apply();return START_NOT_STICKY;}
  if(ACTION_SET_EQUALIZER.equals(action)){equalizerEnabled=intent.getBooleanExtra(EXTRA_EQ_ENABLED,false);int[] levels=intent.getIntArrayExtra(EXTRA_EQ_LEVELS);if(levels!=null&&levels.length>=5)equalizerLevels=java.util.Arrays.copyOf(levels,5);getSharedPreferences(PREFS,MODE_PRIVATE).edit().putBoolean("native_eq_enabled",equalizerEnabled).putString("native_eq_levels",equalizerLevels[0]+","+equalizerLevels[1]+","+equalizerLevels[2]+","+equalizerLevels[3]+","+equalizerLevels[4]).apply();applyNativeEqualizer();return START_NOT_STICKY;}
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
   playResolved(url,stationTitle,isHlsUrl(url),null,token);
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
    if(player!=null&&desiredPlaying&&token==resolveGeneration)playResolved(result.url,stationTitle,result.hls,result.mimeType,token);
   });
  });}catch(java.util.concurrent.RejectedExecutionException error){scheduleRetry("resolver_unavailable");}
 }
 private boolean isPlaylistReference(String url){
  String path=android.net.Uri.parse(url).getPath();
  String p=path==null?"":path.toLowerCase(Locale.ROOT);
  if(p.endsWith(".m3u")||p.endsWith(".pls"))return true;
  return !(p.matches(".*\\.(mp3|aac|aacp|m4a|ogg|opus|flac|wav|aif|aiff|m3u8|mpd)$"));
 }
 private boolean isHlsUrl(String url){
  String path=android.net.Uri.parse(url).getPath();
  return path!=null&&path.toLowerCase(Locale.ROOT).endsWith(".m3u8");
 }
 private static final class ResolvedStream{
  final String url;final boolean hls;final String mimeType;
  ResolvedStream(String url,boolean hls){this(url,hls,null);}
  ResolvedStream(String url,boolean hls,String mimeType){this.url=url;this.hls=hls;this.mimeType=mimeType;}
 }
 private ResolvedStream resolvePlaylist(String source)throws Exception{
  HttpURLConnection connection=(HttpURLConnection)new URL(source).openConnection();
  connection.setConnectTimeout(10000);connection.setReadTimeout(3500);connection.setInstanceFollowRedirects(true);
  connection.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android) MexicoTV/4.0");
  connection.setRequestProperty("Accept","audio/*,application/vnd.apple.mpegurl,application/x-mpegURL,application/dash+xml,text/plain,*/*");
  connection.setRequestProperty("Icy-MetaData","1");connection.setRequestProperty("Range","bytes=0-16383");
  try{
   int status=connection.getResponseCode();if(status<200||status>=300)return new ResolvedStream(source,false);
   String finalUrl=connection.getURL().toString(),type=connection.getContentType();
   String normalized=type==null?"":type.toLowerCase(Locale.ROOT).split(";",2)[0].trim();
   boolean playlistType=normalized.contains("mpegurl")||normalized.contains("scpls")||normalized.contains("pls")||normalized.equals("text/plain")||normalized.equals("application/x-winamp-playlist");
   if(!playlistType&&(normalized.startsWith("audio/")||normalized.startsWith("video/")||normalized.equals("application/octet-stream"))){
    String audioMime=normalized.equals("audio/aacp")?"audio/aac":normalized.equals("audio/mp3")||normalized.equals("audio/x-mpeg")?"audio/mpeg":normalized.equals("audio/x-flac")?"audio/flac":normalized.equals("audio/x-wav")?"audio/wav":normalized.equals("application/ogg")?"audio/ogg":normalized;
    return new ResolvedStream(finalUrl,false,audioMime.isEmpty()?null:audioMime);
   }
   if(normalized.equals("application/ogg"))return new ResolvedStream(finalUrl,false,"audio/ogg");
   if(!playlistType)return new ResolvedStream(finalUrl,false,normalized.isEmpty()?null:normalized);
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   try(InputStream in=connection.getInputStream()){
    byte[] buffer=new byte[4096];int n;while(bytes.size()<16384&&(n=in.read(buffer,0,Math.min(buffer.length,16384-bytes.size())))>0)bytes.write(buffer,0,n);
   }
   String body=new String(bytes.toByteArray(),StandardCharsets.UTF_8).replace("\uFEFF",""),trimmed=body.trim(),lower=trimmed.toLowerCase(Locale.ROOT);
   if(lower.startsWith("<!doctype html")||lower.startsWith("<html")||lower.startsWith("<head"))return new ResolvedStream(finalUrl,false,normalized);
   boolean hls=lower.startsWith("#extm3u")&&(lower.contains("#ext-x-targetduration")||lower.contains("#ext-x-stream-inf")||lower.contains("#ext-x-media-sequence")||lower.contains("#ext-x-version"));
   if(hls)return new ResolvedStream(finalUrl,true,"application/vnd.apple.mpegurl");
   for(String raw:body.split("\\r?\\n")){
    String line=raw.trim();if(line.isEmpty()||line.startsWith("#")||line.startsWith(";")||line.startsWith("["))continue;
    if(line.regionMatches(true,0,"File1=",0,6))line=line.substring(6).trim();
    if(line.regionMatches(true,0,"http://",0,7)||line.regionMatches(true,0,"https://",0,8)){
     try{String resolved=new URL(new URL(finalUrl),line).toString();return new ResolvedStream(resolved,isHlsUrl(resolved),isHlsUrl(resolved)?"application/vnd.apple.mpegurl":null);}catch(Exception ignored){}
    }
   }
   for(String raw:body.split("\\r?\\n")){String line=raw.trim();if(line.regionMatches(true,0,"File1=",0,6)){String target=line.substring(6).trim();if(validStreamUrl(target))return new ResolvedStream(target,isHlsUrl(target),isHlsUrl(target)?"application/vnd.apple.mpegurl":null);}}
   return new ResolvedStream(finalUrl,false,normalized.equals("text/plain")?null:normalized);
  }finally{connection.disconnect();}
 }
 private void playResolved(String url,String title,boolean hls,String detectedMime,int token){
  if(player==null||!desiredPlaying||token!=resolveGeneration||!validStreamUrl(url))return;
  MediaMetadata metadata=new MediaMetadata.Builder().setTitle(title).setArtist("México TV · Radio").build();
  MediaItem.Builder item=new MediaItem.Builder().setUri(url).setMediaMetadata(metadata);
  String path=android.net.Uri.parse(url).getPath();
  String lower=path==null?"":path.toLowerCase(Locale.ROOT);
  if(hls||lower.endsWith(".m3u8")||lower.endsWith(".m3u"))item.setMimeType(MimeTypes.APPLICATION_M3U8);
  else if(lower.endsWith(".mpd"))item.setMimeType(MimeTypes.APPLICATION_MPD);
  else if(detectedMime!=null&&!detectedMime.isEmpty())item.setMimeType(detectedMime);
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
 private void releaseNativeEqualizer(){if(nativeEqualizer!=null){nativeEqualizer.close();nativeEqualizer=null;}}
 private void applyNativeEqualizer(){releaseNativeEqualizer();if(!equalizerEnabled||player==null)return;try{nativeEqualizer=new NativeAudioEqualizer(player.getAudioSessionId());short count=nativeEqualizer.bands();short[] range=nativeEqualizer.levelRange();for(short i=0;i<count;i++)nativeEqualizer.setBand(i,(short)Math.max(range[0],Math.min(range[1],equalizerLevels[Math.min(4,(int)i)])));nativeEqualizer.setEnabled(true);}catch(RuntimeException error){releaseNativeEqualizer();equalizerEnabled=false;getSharedPreferences(PREFS,MODE_PRIVATE).edit().putBoolean("native_eq_enabled",false).apply();}}
 @Override public void onDestroy(){
  releaseNativeEqualizer();
  handler.removeCallbacks(watchdog);
  cancelRetry();
  resolveGeneration++;
  resolver.shutdownNow();
  if(session!=null){session.release();session=null;}
  if(player!=null){try{player.release();}catch(RuntimeException ignored){}player=null;}
  super.onDestroy();
 }
}
