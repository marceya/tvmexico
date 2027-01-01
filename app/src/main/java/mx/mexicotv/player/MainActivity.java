package mx.mexicotv.player;

import android.app.*;
import android.os.*;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.util.Rational;
import android.view.*;
import android.widget.*;
import android.text.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.mediarouter.app.MediaRouteButton;
import com.google.android.gms.cast.MediaInfo;
import com.google.android.gms.cast.MediaStatus;
import com.google.android.gms.cast.MediaMetadata;
import com.google.android.gms.cast.MediaLoadRequestData;
import com.google.android.gms.cast.framework.CastContext;
import com.google.android.gms.cast.framework.CastSession;
import com.google.android.gms.cast.framework.SessionManagerListener;
import com.google.android.gms.cast.framework.CastButtonFactory;
import com.google.android.gms.cast.framework.media.RemoteMediaClient;
import java.io.*;
import java.util.*;

@androidx.media3.common.util.UnstableApi
public class MainActivity extends androidx.fragment.app.FragmentActivity {
 static class Channel { final String name,url,category,country,kind,language,description,subtitle,state,city,poster; Channel(String n,String u){this(n,u,"General","mx","live","es","","","","","");} Channel(String n,String u,String g,String co,String k,String l,String d,String sub){this(n,u,g,co,k,l,d,sub,"","","");} Channel(String n,String u,String g,String co,String k,String l,String d,String sub,String cityValue){this(n,u,g,co,k,l,d,sub,"",cityValue,"");} Channel(String n,String u,String g,String co,String k,String l,String d,String sub,String cityValue,String artwork){this(n,u,g,co,k,l,d,sub,"",cityValue,artwork);} Channel(String n,String u,String g,String co,String k,String l,String d,String sub,String stateValue,String cityValue,String artwork){name=n;url=u;category=g;country=co;kind=k;language=l;description=d;subtitle=sub;state=stateValue==null?"":stateValue.trim();city=cityValue==null?"":cityValue.trim();poster=artwork==null?"":artwork.trim();} }
 final ArrayList<Channel> channels=new ArrayList<>(); final ArrayList<Channel> baseChannels=new ArrayList<>(); final ArrayList<Channel> radioChannels=new ArrayList<>();
 final ArrayList<Channel> vod=new ArrayList<>();
 final ArrayList<Xtream.Profile> xtProfiles=new ArrayList<>(); final ArrayList<Channel> xtLive=new ArrayList<>(),xtVod=new ArrayList<>();
 int xtLiveCount=0,xtMovieCount=0,xtSeriesCount=0; final HashMap<String,String> xtPlaylistMedia=new HashMap<>(); static final int PICK_M3U=719,PICK_PRIVATE=720,PICK_EXPORT_ACCOUNTS=721,PICK_IMPORT_ACCOUNTS=722,PICK_EXPORT_PLAIN=723,PICK_IMPORT_PLAIN=724; char[] pendingExportPassword; Xtream.Profile xtActive; boolean xtBusy=false,xtStoreError=false,xtAllowHls=true,xtAllowTs=true; String xtPlayingFormat="",xtDiagnostic=""; boolean xtTriedAlternative=false; int xtGeneration=0; long xtLast=0; final java.util.concurrent.ExecutorService xtLoader=java.util.concurrent.Executors.newSingleThreadExecutor(); java.util.concurrent.Future<?> xtTask; final java.util.concurrent.ExecutorService privateDisk=java.util.concurrent.Executors.newSingleThreadExecutor(); final java.util.concurrent.ExecutorService radioLoader=java.util.concurrent.Executors.newSingleThreadExecutor(); java.util.concurrent.Future<?> radioTask; volatile java.net.HttpURLConnection activeRadioConnection; volatile boolean radioCatalogLoading=false,forceRadioCatalogRefresh=false,pendingRadioCatalogRefresh=false; boolean xtRestored=false; String xtStage="",xtImportDiagnostic=""; final java.util.concurrent.ExecutorService privateValidation=java.util.concurrent.Executors.newSingleThreadExecutor(); final Handler catalogHandler=new Handler(Looper.getMainLooper()); final Runnable autoRefresh=new Runnable(){public void run(){if(!closing){if(foreground&&!inPip()&&!getSharedPreferences("radio_playback",MODE_PRIVATE).getBoolean("playing",false)){refreshCatalog();refreshRadioCatalog(false);}catalogHandler.postDelayed(this,REFRESH_MS);}}};
 final Set<String> favorites=new HashSet<>();
 LinearLayout root,header,bar,rows; LinearLayout home,rail,browser,categoryColumn,categoryRows,preview; ScrollView homeScroll; TextView homeAccount,previewTitle,previewInfo,listTitle,homeCount; Button previewFavorite,barFavorite,homeMovies,homeSeries,homeRadio,railMovies,railSeries,railHome; boolean homeVisible=true; int presentationMode=-1; String categorySignature=""; String artworkSectionSignature=""; final java.util.concurrent.ExecutorService viewLoader=java.util.concurrent.Executors.newSingleThreadExecutor(); static final android.util.LruCache<String,android.graphics.Bitmap> PRIVATE_ART_CACHE=new android.util.LruCache<String,android.graphics.Bitmap>(4*1024*1024){protected int sizeOf(String key,android.graphics.Bitmap value){return value.getByteCount();}}; final java.util.concurrent.ConcurrentHashMap<String,java.util.concurrent.CopyOnWriteArrayList<java.lang.ref.WeakReference<ImageView>>> artworkTargets=new java.util.concurrent.ConcurrentHashMap<>(); final java.util.Set<String> artworkMetadataAttempts=java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>()); final java.util.Set<java.net.HttpURLConnection> activeArtworkConnections=java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>()); final java.util.concurrent.ThreadPoolExecutor artworkLoader=new java.util.concurrent.ThreadPoolExecutor(2,2,0L,java.util.concurrent.TimeUnit.MILLISECONDS,new java.util.concurrent.ArrayBlockingQueue<Runnable>(256),new java.util.concurrent.ThreadPoolExecutor.AbortPolicy()); java.util.concurrent.Future<?> viewTask; int viewGeneration=0; TextView homeClock,browserClock; boolean focusAfterRender=false,cacheLoading=false; boolean autoNext=false, advancing=false; int autoSteps=0;
 Button timerButton;
 long shutdownAtMs=0L;
 final Runnable shutdownTimerTask=new Runnable(){public void run(){if(closing)return;long left=getPreferences(0).getLong("timer_shutdown_at",0L)-System.currentTimeMillis();if(left>0){catalogHandler.postDelayed(this,Math.min(left,1000L));return;}Toast.makeText(MainActivity.this,"Temporizador finalizado · Cerrando México TV",Toast.LENGTH_LONG).show();closeApp();}}; Button nextSignal; Runnable nextTask; List<Channel> zapOrder=Collections.emptyList(); final Runnable tickClock=new Runnable(){public void run(){if(closing||!foreground)return;String now=new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date());if(homeClock!=null)homeClock.setText(now);if(browserClock!=null)browserClock.setText(now);catalogHandler.postDelayed(this,60000);}};
 FrameLayout stage;
 PlayerView video;
 ExoPlayer player;
 EditText search;
 TextView status;
 ScrollView scroll;
 Button fav,full,pip,volumeBtn,dlnaBtn; MediaRouteButton castRouteButton; CastContext castContext; CastSession castSession; RemoteMediaClient.Callback castRemoteCallback; DlnaManager dlnaManager; boolean castMuted=false; Spinner categories,countrySpinner; TextView updateInfo; String country="Todos"; final String[] countryCodes={"Todos","mx","ar","bo","cl","co","cr","cu","do","ec","sv","es","gt","hn","ni","pa","py","pe","pr","uy","ve","us","gq","fr","de","it","pt","gb","ch","nl","be","at","ca","se","no","dk","fi","ie","pl","gr","br","bz","ht","ad","cz","ro","hr","hu","sk","si","ua","ru","tr","Otros"}; final String[] countryLabels={"Todos los países","México","Argentina","Bolivia","Chile","Colombia","Costa Rica","Cuba","República Dominicana","Ecuador","El Salvador","España","Guatemala","Honduras","Nicaragua","Panamá","Paraguay","Perú","Puerto Rico","Uruguay","Venezuela","Estados Unidos","Guinea Ecuatorial","Francia","Alemania","Italia","Portugal","Reino Unido","Suiza","Países Bajos","Bélgica","Austria","Canadá","Suecia","Noruega","Dinamarca","Finlandia","Irlanda","Polonia","Grecia","Brasil","Belice","Haití","Andorra","Chequia","Rumania","Croacia","Hungría","Eslovaquia","Eslovenia","Ucrania","Rusia","Turquía","Otros"}; String category="Todos", section="TV en vivo"; volatile boolean destroyed=false,closing=false,internationalCatalogLoading=false; LinearLayout tabs,filters,categoryChips,shell,content,cardRow; int cardCount=0,limit=60; final ArrayList<Channel> pendingDisplayMatches=new ArrayList<>(); int displayedCount=0,pendingBatchSize=200; boolean databasePaging=false,databasePageLoading=false; int databaseOffset=0,databaseTotal=0,databaseWindowRendered=0; static final int MAX_RENDERED_CATALOG_ITEMS=1000; Button nextCatalogWindowButton; java.util.concurrent.Future<?> databasePageTask; boolean pendingCatalogRefresh=false; String databaseKind="",databaseQuery="",databaseCountry="",databaseCategory="",databaseState="",databaseCity=""; boolean databaseFavorites=false,databaseSpanish=false,databaseOther=false,databaseFavoritesSection=false,sqlitePreferencesListenerRegistered=false; android.content.SharedPreferences.OnSharedPreferenceChangeListener sqlitePreferencesListener; String databaseScope=""; TextView pageLoadingHint; HorizontalScrollView chipScroll; Button reset,exit; volatile java.net.HttpURLConnection activeConnection; java.util.concurrent.ExecutorService loader=java.util.concurrent.Executors.newSingleThreadExecutor(); java.util.concurrent.Future<?> catalogTask;
 boolean only=false,fullscreen=false,wasPlaying=false;
 Channel selected; boolean energySaver=false; final HashMap<String,View> tiles=new HashMap<>();
 int generation=0,retries=0,themeIndex=0; volatile boolean foreground=false; boolean otherLanguages=false,allLanguages=true,firstRefresh=true;
 long lastErrorRefresh=0; Runnable retryTask,timeoutTask,stablePlaybackReset,pipExitTask;
 TextView signalOverlay,playingTitleOverlay; Button radioStopButton; Runnable titleHideTask; boolean autoPip=true; android.webkit.WebView maussanWeb; static final String MAUSSAN_URL="https://maussantelevision.com/tv-en-vivo/"; String maussanVideoId="zb9trM0YERc"; Button languageButton,countryButton,categoryButton,cityButton,searchButton; String selectedCity="Todos",selectedState="Todos"; final Handler searchHandler=new Handler(Looper.getMainLooper()); Runnable searchUpdateTask;
 final int[][] colors={{0xff0b1525,0xff172c46,0xff294c75},{0xff101114,0xff202329,0xff444850},{0xff0d201c,0xff183a30,0xff28684e},{0xff1b1329,0xff302243,0xff60457f},{0xff241418,0xff3e242c,0xff743c4a},{0xff1b2634,0xff32445b,0xff516c8b},{0xff0a1824,0xff133b4b,0xff237b90},{0xff17191f,0xff35313c,0xff8a5c9d},{0xff211c13,0xff3b3021,0xff87613a},{0xff121e20,0xff274244,0xff497c73},{0xff151828,0xff25345b,0xff4c72ad},{0xff222029,0xff3a2f42,0xff865d75},{0xff100c20,0xff211b36,0xff7545a6},{0xff091823,0xff183341,0xff207b99},{0xff170f13,0xff34232c,0xffa34c76},{0xff171209,0xff30251b,0xff95652c},{0xff111318,0xff282b32,0xffd5ad62},{0xff101c2c,0xff1b3552,0xffd8c39a},{0xff0c211b,0xff174238,0xff45c49a},{0xff0b1730,0xff1c376b,0xff4e91ff}};
 final String[] themeNames={"Azul marino","Negro elegante","Verde petróleo","Violeta oscuro","Rojo vino","Gris azulado","Azul turquesa","Grafito y lavanda","Café y ámbar","Jade y grafito","Azul índigo","Ciruela y rosa","Premium violeta y oro","Premium océano","Premium rubí","Premium ámbar","Negro titanio y oro","Premium marfil y azul","Esmeralda premium","Cobalto eléctrico"};
 static final ThreadLocal<java.text.Collator> SPANISH_COLLATOR=new ThreadLocal<java.text.Collator>(){@Override protected java.text.Collator initialValue(){java.text.Collator c=java.text.Collator.getInstance(new Locale("es","MX"));c.setStrength(java.text.Collator.PRIMARY);return c;}};
 final SessionManagerListener<CastSession> castSessionListener=new SessionManagerListener<CastSession>(){
  public void onSessionStarting(CastSession s){} public void onSessionStarted(CastSession s,String id){castSession=s;castMuted=s.isMute();if(volumeBtn!=null)volumeBtn.setText(castMuted?"🔇":"🔊");if(selected!=null)castSelected();}
  public void onSessionStartFailed(CastSession s,int error){} public void onSessionEnding(CastSession s){}
  public void onSessionEnded(CastSession s,int error){detachCastRemote(s);castSession=null;if(volumeBtn!=null)volumeBtn.setText("🔊");showSignal("Google Cast desconectado\nSelecciona un canal");}
  public void onSessionResuming(CastSession s,String id){} public void onSessionResumed(CastSession s,boolean suspended){castSession=s;castMuted=s.isMute();if(selected!=null)castSelected();}
  public void onSessionResumeFailed(CastSession s,int error){} public void onSessionSuspended(CastSession s,int reason){}
 };
 static int compareSpanish(String a,String b){java.text.Collator c=SPANISH_COLLATOR.get();int result=c.compare(a,b);return result!=0?result:a.compareToIgnoreCase(b);}
 static int menuRank(String label){if(label.equals("Todos")||label.equals("Todos los países"))return -1;if(label.equals("Otros")||label.startsWith("Salir completamente"))return 1;return 0;}
 static Integer[] sortedIndices(String[] items){Integer[] order=new Integer[items.length];for(int i=0;i<order.length;i++)order[i]=i;Arrays.sort(order,(a,b)->{int r=Integer.compare(menuRank(items[a]),menuRank(items[b]));return r==0?compareSpanish(items[a],items[b]):r;});return order;}
 static String[] sortedLabels(String[] items,Integer[] order){String[] labels=new String[order.length];for(int i=0;i<order.length;i++)labels[i]=items[order[i]];return labels;}
 AlertDialog.Builder sortedMenu(AlertDialog.Builder builder,String[] items,android.content.DialogInterface.OnClickListener listener){Integer[] order=sortedIndices(items);return builder.setItems(sortedLabels(items,order),(d,i)->listener.onClick(d,order[i]));}
 AlertDialog.Builder sortedChoice(AlertDialog.Builder builder,String[] items,int current,android.content.DialogInterface.OnClickListener listener){Integer[] order=sortedIndices(items);int checked=Arrays.asList(order).indexOf(current);return builder.setSingleChoiceItems(sortedLabels(items,order),checked,(d,i)->listener.onClick(d,order[i]));}
 int bg(){return colors[themeIndex][0];} int surface(){return colors[themeIndex][1];} int accent(){return colors[themeIndex][2];}
 boolean wide(){return tvMode()||getResources().getConfiguration().screenWidthDp>=600;}

 boolean tvMode(){return ("Amazon".equalsIgnoreCase(Build.MANUFACTURER)&&Build.MODEL.toUpperCase(Locale.ROOT).startsWith("AFT"))|| getPackageManager().hasSystemFeature("android.software.leanback")||getPackageManager().hasSystemFeature("android.hardware.type.television")||((getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION);}
 int videoHeight(){int h=getResources().getConfiguration().screenHeightDp,w=getResources().getConfiguration().screenWidthDp;return Math.max(72,Math.min((int)(w*9f/16f),(int)(h*(wide()?0.47f:0.40f))));}
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(0xffe1e9f5);t.setTextSize(size);t.setPadding(dp(12),dp(8),dp(12),dp(8));return t;}
 Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(0xffe1e9f5);b.setTextSize(tvMode()?13:wide()?15:12);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(5),0,dp(5),0);b.setSingleLine(true);b.setEllipsize(TextUtils.TruncateAt.END);b.setFocusable(true);styleButton(b,false);b.setOnFocusChangeListener((v,focus)->styleButton(b,b.isSelected()));return b;}
 void styleButton(Button b,boolean selected){b.setSelected(selected);boolean focus=b.hasFocus();android.graphics.drawable.GradientDrawable d=panel(focus||selected?accent():surface(),focus||selected?surface():bg(),12);d.setStroke(dp(focus?3:1),focus?0xfff0dcff:selected?accent():0x445e6580);b.setBackground(d);}
 void addButton(LinearLayout parent,Button b,float weight,int height){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(height),weight);lp.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(b,lp);}

 boolean supportsPip(){return !tvMode() && Build.VERSION.SDK_INT>=26 && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);}
 boolean inPip(){return Build.VERSION.SDK_INT>=26 && isInPictureInPictureMode();}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  trimOversizedCatalogCaches();restoreUnifiedPublicSources();
  autoNext=getPreferences(0).getBoolean("auto_next",false);autoPip=getPreferences(0).getBoolean("auto_pip",true);energySaver=getPreferences(0).getBoolean("energy_saver",false);allLanguages=getPreferences(0).getBoolean("all_languages",false);otherLanguages=getPreferences(0).getBoolean("other_languages",false);
  themeIndex=Math.max(0,Math.min(colors.length-1,getPreferences(0).getInt("theme",12)));if(!getPreferences(0).getBoolean("premium_theme_initialized",false)){themeIndex=12;getPreferences(0).edit().putInt("theme",themeIndex).putBoolean("premium_theme_initialized",true).apply();}
  favorites.addAll(getPreferences(0).getStringSet("favorites",Collections.emptySet()));try{favorites.addAll(catalogDb().readFavoriteKeys());persistFavorites();syncPreferencesToSqlite();}catch(RuntimeException ignored){}if(!getPreferences(0).getBoolean("spanish_catalog_default_v1",false)){allLanguages=false;otherLanguages=false;getPreferences(0).edit().putBoolean("all_languages",false).putBoolean("other_languages",false).putBoolean("spanish_catalog_default_v1",true).apply();try{catalogDb().putSetting("pref:all_languages","false");catalogDb().putSetting("pref:other_languages","false");catalogDb().putSetting("pref:spanish_catalog_default_v1","true");}catch(RuntimeException ignored){}}readXtream();ensureSuperLatinoProfile();
  try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("channels.txt"),"UTF-8"))){
   String line,name="";while((line=r.readLine())!=null){line=line.trim();if(line.isEmpty())continue;if(line.startsWith("http://")||line.startsWith("https://"))channels.add(new Channel(name,line));else name=line;}
  }catch(IOException ignored){}
  baseChannels.addAll(channels);readOfficialCache();clearLegacyVoice();hideFailed=getPreferences(0).getBoolean("hide_failed",false);readSignalHealth();
  shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);shell.setBackground(premiumBackground());
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
  shell.addView(root,new LinearLayout.LayoutParams(-1,-1));setContentView(shell);
  if(Build.VERSION.SDK_INT>=30)shell.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());boolean compact=fullscreen||inPip();int pad=dp(wide()?12:5);v.setPadding(compact?0:x.left+pad,compact?0:x.top+pad,compact?0:x.right+pad,compact?0:x.bottom+pad);return i;});
  else shell.setPadding(dp(5),dp(5),dp(5),dp(5));
  stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);root.addView(stage,new LinearLayout.LayoutParams(-1,dp(videoHeight())));
  video=new PlayerView(this);video.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);video.setUseController(true);video.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener)(visibility->{if(visibility==View.VISIBLE)showChannelTitle();}));video.setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER);video.setKeepContentOnPlayerReset(false);stage.addView(video,new FrameLayout.LayoutParams(-1,-1));
  signalOverlay=text("MÉXICO TV\nSelecciona un canal",18);signalOverlay.setGravity(Gravity.CENTER);signalOverlay.setMaxLines(3);signalOverlay.setBackgroundColor(0xb008111e);stage.addView(signalOverlay,new FrameLayout.LayoutParams(-1,-1));
   playingTitleOverlay=text("",10);playingTitleOverlay.setTextColor(0xffffffff);playingTitleOverlay.setTypeface(null,android.graphics.Typeface.BOLD);playingTitleOverlay.setPadding(dp(9),dp(4),dp(9),dp(4));playingTitleOverlay.setBackground(panel(0xaa111827,0xaa111827,9));playingTitleOverlay.setMaxLines(1);playingTitleOverlay.setEllipsize(TextUtils.TruncateAt.END);FrameLayout.LayoutParams titleBounds=new FrameLayout.LayoutParams(-2,dp(27),Gravity.TOP|Gravity.START);titleBounds.setMargins(dp(7),dp(7),dp(7),0);stage.addView(playingTitleOverlay,titleBounds);playingTitleOverlay.setVisibility(View.GONE);
   radioStopButton=button("■ Detener radio");radioStopButton.setContentDescription("Detener reproducción de radio");FrameLayout.LayoutParams radioStopBounds=new FrameLayout.LayoutParams(-2,dp(44),Gravity.BOTTOM|Gravity.START);radioStopBounds.setMargins(dp(8),0,0,dp(8));stage.addView(radioStopButton,radioStopBounds);radioStopButton.setVisibility(View.GONE);radioStopButton.setOnClickListener(v->stopRadioFromControls());
   nextSignal=button("Siguiente canal  ›");nextSignal.setVisibility(View.GONE);nextSignal.setContentDescription("Siguiente canal de la lista");FrameLayout.LayoutParams nextBounds=new FrameLayout.LayoutParams(-2,dp(42),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);nextBounds.bottomMargin=dp(8);stage.addView(nextSignal,nextBounds);nextSignal.setOnClickListener(v->{autoSteps=0;advanceChannel(false);});
  bar=new LinearLayout(this);bar.setGravity(Gravity.END);FrameLayout.LayoutParams controls=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);controls.setMargins(dp(4),dp(4),dp(4),0);stage.addView(bar,controls);
  full=button("⛶");full.setContentDescription("Pantalla completa");bar.addView(full,new LinearLayout.LayoutParams(dp(48),dp(42)));full.setOnClickListener(v->toggle());
  pip=button("▣");pip.setContentDescription("Ventana flotante");bar.addView(pip,new LinearLayout.LayoutParams(dp(48),dp(42)));pip.setOnClickListener(v->{if(!enterFloating())Toast.makeText(this,"Inicia una señal y permite imagen en imagen.",Toast.LENGTH_SHORT).show();});pip.setVisibility(supportsPip()?View.VISIBLE:View.GONE);
  castRouteButton=new MediaRouteButton(this);castRouteButton.setContentDescription("Transmitir con Google Cast");bar.addView(castRouteButton,new LinearLayout.LayoutParams(dp(48),dp(42)));try{castContext=CastContext.getSharedInstance(this);CastButtonFactory.setUpMediaRouteButton(this,castRouteButton);castContext.getSessionManager().addSessionManagerListener(castSessionListener,CastSession.class);}catch(RuntimeException e){castRouteButton.setVisibility(View.GONE);}dlnaBtn=button("DLNA");dlnaBtn.setContentDescription("Buscar televisores y reproductores DLNA");bar.addView(dlnaBtn,new LinearLayout.LayoutParams(dp(52),dp(42)));dlnaManager=new DlnaManager(this);dlnaBtn.setOnClickListener(v->discoverDlna());
  barFavorite=button("☆");barFavorite.setContentDescription("Agregar o quitar favorito");bar.addView(barFavorite,new LinearLayout.LayoutParams(dp(42),dp(42)));barFavorite.setOnClickListener(v->toggleFavorite(selected));volumeBtn=button("🔊");volumeBtn.setContentDescription("Silenciar o ajustar volumen; mantener pulsado para abrir el control");bar.addView(volumeBtn,new LinearLayout.LayoutParams(dp(44),dp(42)));volumeBtn.setOnClickListener(v->toggleMute());volumeBtn.setOnLongClickListener(v->{volumeDialog();return true;});Button tracks=button("⋮");tracks.setContentDescription("Ajustes de reproducción");bar.addView(tracks,new LinearLayout.LayoutParams(dp(42),dp(42)));tracks.setOnClickListener(v->trackOptions());if(tvMode()){Button quick=button("Menú");quick.setContentDescription("Menú rápido de Fire TV");bar.addView(quick,new LinearLayout.LayoutParams(dp(70),dp(42)));quick.setOnClickListener(v->quickTvMenu());}
  androidx.media3.datasource.DefaultHttpDataSource.Factory http=new androidx.media3.datasource.DefaultHttpDataSource.Factory().setUserAgent("MexicoTV/3.16").setConnectTimeoutMs(15000).setReadTimeoutMs(30000).setAllowCrossProtocolRedirects(true);
  androidx.media3.datasource.DefaultDataSource.Factory data=new androidx.media3.datasource.DefaultDataSource.Factory(this,http);androidx.media3.exoplayer.LoadControl loadControl=new androidx.media3.exoplayer.DefaultLoadControl.Builder().setBufferDurationsMs(20000,60000,4000,8000).setPrioritizeTimeOverSizeThresholds(true).build();player=new ExoPlayer.Builder(this).setLoadControl(loadControl).setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(this).setDataSourceFactory(data)).build();video.setPlayer(player);
  player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredAudioLanguage("es").setPreferredTextLanguage("es").build());
  player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
  player.addListener(new Player.Listener(){
   @Override public void onPlaybackStateChanged(int state){if(selected==null||closing)return;if(state==Player.STATE_BUFFERING){showSignal("Conectando…");armTimeout();}else if(state==Player.STATE_READY){if(signalHealth.success(selected.url)){saveSignalHealth();render();}autoSteps=0;cancelRetry();xtDiagnostic="";showSignal("");}else if(state==Player.STATE_ENDED){if(selected.kind.equals("live"))signalLost();else showSignal("Reproducción finalizada");}refreshPip();}
   @Override public void onPlayerError(PlaybackException error){if(selected!=null&&!closing){if(Xtream.isRef(selected.url))xtPlaybackError(error);else{int code=xtHttpStatus(error);if(code==401||code==403){cancelRetry();showUnavailable("HTTP "+code+" · Acceso rechazado",false);}else if(code==429){signalLost();}else if(SignalHealth.channelHttpFailure(code)){if(retries>=3)markSignalFailed();signalLost();}else if(code==0&&(error.errorCode==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED||error.errorCode==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)){signalLost();}else signalLost();}}}
   @Override public void onIsPlayingChanged(boolean playing){if(playing){cancelRetry();if(stablePlaybackReset!=null)catalogHandler.removeCallbacks(stablePlaybackReset);stablePlaybackReset=()->{if(player!=null&&player.isPlaying())retries=0;};catalogHandler.postDelayed(stablePlaybackReset,30000L);}else if(stablePlaybackReset!=null){catalogHandler.removeCallbacks(stablePlaybackReset);stablePlaybackReset=null;}updateKeepScreenOn();refreshPip();updatePipAudioOverlay();}
   @Override public void onPlayWhenReadyChanged(boolean ready,int reason){refreshPip();updatePipAudioOverlay();}
   @Override public void onTracksChanged(Tracks tracks){refreshPip();updatePipAudioOverlay();}
  });
  filters=new LinearLayout(this);filters.setGravity(Gravity.CENTER_VERTICAL);root.addView(filters,new LinearLayout.LayoutParams(-1,-2));
  languageButton=button("Todos los idiomas");addButton(filters,languageButton,1.0f,42);languageButton.setOnClickListener(v->{if(section.equals("Radio")){chooseState();return;}if(xtActive!=null){xtreamMenu();return;}new AlertDialog.Builder(this).setTitle("Idioma del contenido").setSingleChoiceItems(new String[]{"Todos los idiomas","Solo español y subtítulos en español","Otros idiomas / no confirmados"},allLanguages?0:otherLanguages?2:1,(d,i)->{allLanguages=i==0;otherLanguages=i==2;getPreferences(0).edit().putBoolean("all_languages",allLanguages).putBoolean("other_languages",otherLanguages).apply();limit=60;d.dismiss();refreshCategories();render();}).setNeutralButton("Mis listas",(d,i)->xtreamMenu()).setNegativeButton("Cancelar",null).show();});
  countryButton=button("País");addButton(filters,countryButton,1.0f,42);countryButton.setOnClickListener(v->chooseCountry());
  categoryButton=button("Categoría");addButton(filters,categoryButton,1.0f,42);categoryButton.setOnClickListener(v->chooseCategory());
  cityButton=button("Ciudad");cityButton.setContentDescription("Filtrar estaciones por ciudad o localidad");addButton(filters,cityButton,0.95f,42);cityButton.setOnClickListener(v->chooseCity());
  search=new EditText(this);search.setSingleLine(true);search.setVisibility(View.GONE);
  searchButton=button("⌕");searchButton.setContentDescription("Abrir búsqueda");addButton(filters,searchButton,0.48f,42);searchButton.setOnClickListener(v->searchDialog());
  fav=button("☆");fav.setContentDescription("Mostrar favoritos");addButton(filters,fav,0.48f,42);fav.setOnClickListener(v->{only=!only;limit=60;refreshCategories();render();});
  scroll=new ScrollView(this);scroll.setFillViewport(false);rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows,new ScrollView.LayoutParams(-1,-2));scroll.setOnScrollChangeListener((View v,int sx,int sy,int ox,int oy)->{loadVisibleArtwork();if(sy+scroll.getHeight()>=rows.getHeight()-dp(480))appendNextPage();});root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  tabs=new LinearLayout(this);tabs.setGravity(Gravity.CENTER_VERTICAL);root.addView(tabs,new LinearLayout.LayoutParams(-1,-2));
  for(String name:new String[]{"TV","Películas","Series","Radio","Ajustes","Salir"}){String glyph=name.equals("TV")?"📺":name.equals("Películas")?"🎬":name.equals("Series")?"▤":name.equals("Radio")?"♫":name.equals("Ajustes")?"⚙":"⏻";Button t=button(glyph+"  "+name);t.setTag(name);t.setTextSize(wide()?15:11);addButton(tabs,t,1,46);t.setOnClickListener(v->{if(name.equals("Salir")){closeApp();return;}if(name.equals("Ajustes")){settingsDialog();return;}section=name.equals("TV")?"TV en vivo":name;refreshSelected();country="Todos";category="Todos";selectedCity="Todos";selectedState="Todos";only=false;limit=60;search.setText("");refreshCategories();render();});}
  updateInfo=new TextView(this);updateInfo.setText("Catálogos guardados · esperando actualización");updateInfo.setTextColor(0xffaab9d0);updateInfo.setTextSize(10);updateInfo.setGravity(Gravity.CENTER);updateInfo.setMaxLines(1);updateInfo.setEllipsize(TextUtils.TruncateAt.END);updateInfo.setPadding(dp(8),dp(3),dp(8),dp(3));root.addView(updateInfo,2,new LinearLayout.LayoutParams(-1,dp(25)));
  buildHome();layoutMode();refreshCategories();refreshSelected();tickClock.run();readCachedCatalog();readPrivateSeed();if(tvMode())home.post(()->{if(homeVisible)focusHome();});
  catalogHandler.postDelayed(autoRefresh,REFRESH_MS);
 }
 String favoriteIdentity(Channel c){try{String raw=c.kind+"|"+c.name.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ")+"|"+c.description.trim().toLowerCase(Locale.ROOT);byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));StringBuilder out=new StringBuilder("fav:v1:");for(byte b:digest)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}catch(Exception e){return "fav:v1:"+c.kind+":"+c.name.trim().toLowerCase(Locale.ROOT);}}
 boolean isFavorite(Channel c){return c!=null&&(favorites.contains(c.url)||favorites.contains(favoriteIdentity(c)));}
 void persistFavorites(){HashSet<String> snapshot=new HashSet<>(favorites);getPreferences(0).edit().putStringSet("favorites",snapshot).apply();try{catalogDb().replaceFavoriteKeys(snapshot);}catch(RuntimeException ignored){}}
 void syncPreferencesToSqlite(){
  try{
   android.content.SharedPreferences prefs=getPreferences(0);CatalogDatabase db=catalogDb();
   boolean migrated="1".equals(db.getSetting("settings_migrated","0"));
   if(migrated){
    java.util.Map<String,String> stored=db.readSettings("pref:");android.content.SharedPreferences.Editor restore=prefs.edit();
    for(java.util.Map.Entry<String,String> entry:stored.entrySet()){
     String key=entry.getKey().substring(5),value=entry.getValue();Object old=prefs.getAll().get(key);
     if(old instanceof Boolean)restore.putBoolean(key,Boolean.parseBoolean(value));
     else if(old instanceof Integer)try{restore.putInt(key,Integer.parseInt(value));}catch(NumberFormatException ignored){}
     else if(old instanceof Long)try{restore.putLong(key,Long.parseLong(value));}catch(NumberFormatException ignored){}
     else if(old instanceof Float)try{restore.putFloat(key,Float.parseFloat(value));}catch(NumberFormatException ignored){}
     else restore.putString(key,value);
    }
    restore.commit();
   }else{
    for(java.util.Map.Entry<String,?> e:prefs.getAll().entrySet()){Object v=e.getValue();if(v instanceof String||v instanceof Boolean||v instanceof Integer||v instanceof Long||v instanceof Float)db.putSetting("pref:"+e.getKey(),String.valueOf(v));}
    db.putSetting("settings_migrated","1");
   }
   if(!sqlitePreferencesListenerRegistered){
    sqlitePreferencesListener=(shared,key)->{try{Object v=shared.getAll().get(key);if(v==null)catalogDb().removeSetting("pref:"+key);else if(v instanceof String||v instanceof Boolean||v instanceof Integer||v instanceof Long||v instanceof Float)catalogDb().putSetting("pref:"+key,String.valueOf(v));}catch(RuntimeException ignored){}};
    prefs.registerOnSharedPreferenceChangeListener(sqlitePreferencesListener);sqlitePreferencesListenerRegistered=true;
   }
  }catch(RuntimeException ignored){}
 }
 void upgradeFavoriteKeys(Collection<Channel> items){boolean changed=false;for(Channel c:items)if(c!=null&&favorites.contains(c.url))changed|=favorites.add(favoriteIdentity(c));if(changed)persistFavorites();}
 String favoriteLabel(Channel c){return isFavorite(c)?"Quitar de favoritos":"Agregar a favoritos";}
 void toggleFavorite(Channel c){if(c==null){Toast.makeText(this,"Selecciona un contenido primero",Toast.LENGTH_SHORT).show();return;}String identity=favoriteIdentity(c);boolean added=!isFavorite(c);if(added){favorites.add(c.url);favorites.add(identity);}else{favorites.remove(c.url);favorites.remove(identity);try{catalogDb().setFavorite(identity,c.url,c.kind,false);}catch(RuntimeException ignored){}}persistFavorites();View star=rows==null?null:rows.findViewWithTag("item:star:"+c.url);if(star instanceof Button)((Button)star).setText(added?"★":"☆");Toast.makeText(this,added?"Guardado en favoritos":"Eliminado de favoritos",Toast.LENGTH_SHORT).show();refreshSelected();render();}
 boolean inRows(View v){for(View current=v;current!=null;){if(current==rows||current==scroll)return true;android.view.ViewParent parent=current.getParent();current=parent instanceof View?(View)parent:null;}return false;}
 void quickTvMenu(){if(closing)return;String[] labels={fullscreen?"Salir de pantalla completa":"Pantalla completa","Buscar","Categorías","Mis listas","Ajustes","TV / Películas / Series","Ver favoritos","Opciones de reproducción",favoriteLabel(selected),"Volver a canales","Salir de México TV"};sortedMenu(new AlertDialog.Builder(this).setTitle("Menú rápido · Fire TV"),labels,(d,i)->{switch(i){case 0:toggle();break;case 1:if(fullscreen)toggle();homeVisible=false;layoutMode();searchDialog();break;case 2:if(fullscreen)toggle();homeVisible=false;layoutMode();chooseCategory();break;case 3:if(fullscreen)toggle();xtreamMenu();break;case 4:if(fullscreen)toggle();settingsDialog();break;case 5:if(fullscreen)toggle();ArrayList<String> names=new ArrayList<>();names.add("TV");if(hasVod("movie"))names.add("Películas");if(hasVod("series"))names.add("Series");new AlertDialog.Builder(this).setTitle("Secciones").setItems(names.toArray(new String[0]),(a,n)->{View t=tabs.findViewWithTag(names.get(n));if(t!=null){homeVisible=false;layoutMode();t.performClick();}}).setNegativeButton("Cancelar",null).show();break;case 6:if(fullscreen)toggle();openSection("Favoritos",true);break;case 7:trackOptions();break;case 8:toggleFavorite(selected);break;case 9:if(fullscreen)toggle();homeVisible=false;layoutMode();focusChannels();break;case 10:confirmExit();break;}}).setNegativeButton("Cerrar",null).show();}
 void focusChannels(){scroll.post(()->{View tile=selected==null?null:tiles.get(selected.url);if(tile!=null&&tile.requestFocus())return;for(int i=0;i<rows.getChildCount();i++)if(rows.getChildAt(i) instanceof LinearLayout){LinearLayout row=(LinearLayout)rows.getChildAt(i);if(row.isFocusable()&&row.requestFocus())return;if(row.getChildCount()>0&&row.getChildAt(0).requestFocus())return;}});}
 void confirmExit(){new AlertDialog.Builder(this).setTitle("¿Salir de México TV?").setMessage("Se detendrá la reproducción.").setNegativeButton("Cancelar",null).setPositiveButton("Salir",(d,w)->closeApp()).show();}
 @android.annotation.SuppressLint("RestrictedApi") @Override public boolean dispatchKeyEvent(KeyEvent event){if(tvMode()&&!closing){int code=event.getKeyCode();if(code==KeyEvent.KEYCODE_MENU){if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)quickTvMenu();return true;}if(event.getAction()==KeyEvent.ACTION_DOWN&&presentationMode==1&&!homeVisible&&inRows(getCurrentFocus())&&(code==KeyEvent.KEYCODE_DPAD_LEFT||code==KeyEvent.KEYCODE_DPAD_RIGHT)){if(code==KeyEvent.KEYCODE_DPAD_LEFT)categoryButton.requestFocus();else if(selected!=null)previewFavorite.requestFocus();else full.requestFocus();return true;}if(event.getAction()==KeyEvent.ACTION_DOWN&&inRows(getCurrentFocus())&&event.getRepeatCount()>0&&(code==KeyEvent.KEYCODE_DPAD_UP||code==KeyEvent.KEYCODE_DPAD_DOWN)){if(code==KeyEvent.KEYCODE_DPAD_UP)searchButton.requestFocus();else{View t=presentationMode==1?rail.findViewWithTag("rail:Ajustes"):tabs.findViewWithTag("Ajustes");if(t!=null)t.requestFocus();}return true;}}return super.dispatchKeyEvent(event);}
 void trackOptions(){if(maussanWeb!=null){sortedMenu(new AlertDialog.Builder(this).setTitle("Maussan Televisión"),new String[]{"Detener reproducción","Recargar señal oficial",favoriteLabel(selected)},(d,i)->{if(i==2){toggleFavorite(selected);return;}if(i==0){closeMaussan();selected=null;refreshSelected();showSignal("MÉXICO TV\nSelecciona un canal");refreshPip();}else if(selected!=null)showMaussan(selected);}).show();return;}if(player==null||selected==null){Toast.makeText(this,"Selecciona un contenido primero",Toast.LENGTH_SHORT).show();return;}sortedMenu(new AlertDialog.Builder(this).setTitle("Reproducción"),new String[]{"Calidad de vídeo","Audio","Subtítulos","Detener reproducción","Diagnóstico de reproducción",favoriteLabel(selected),"Volumen / silencio"},(d,i)->{if(i==6){volumeDialog();return;}if(i==5){toggleFavorite(selected);return;}if(i==4){new AlertDialog.Builder(this).setTitle("Diagnóstico").setMessage(Xtream.isRef(selected.url)?"Formato: "+(xtPlayingFormat.isEmpty()?"Vídeo":xtPlayingFormat)+"\n"+(xtDiagnostic.isEmpty()?"Sin error registrado":xtDiagnostic)+"\nNo se muestran credenciales ni direcciones privadas.":"No hay diagnóstico Xtream para esta señal.").setPositiveButton("Cerrar",null).show();return;}if(i==3){cancelRetry();generation++;android.content.Intent stopRadioIntent=new android.content.Intent(this,RadioPlaybackService.class).setAction(RadioPlaybackService.ACTION_STOP).putExtra(RadioPlaybackService.EXTRA_AUTH_TOKEN,radioServiceToken());try{startService(stopRadioIntent);}catch(RuntimeException ignored){}getPreferences(0).edit().remove("resume_playback").apply();selected=null;refreshSelected();player.stop();player.clearMediaItems();showSignal("MÉXICO TV\nSelecciona un canal");refreshPip();return;}int type=i==0?C.TRACK_TYPE_VIDEO:i==1?C.TRACK_TYPE_AUDIO:C.TRACK_TYPE_TEXT;try{new androidx.media3.ui.TrackSelectionDialogBuilder(this,i==0?"Calidad":i==1?"Audio":"Subtítulos",player,type).setShowDisableOption(i==2).build().show();}catch(RuntimeException e){Toast.makeText(this,"No hay opciones disponibles para esta señal",Toast.LENGTH_SHORT).show();}}).show();}
 String mediaUrlForSelected(){if(selected==null||selected.kind.equals("maussan"))return null;String url=selected.url;if(Xtream.isRef(url)){try{if(xtActive==null)return null;url=xtPlaylistMedia.containsKey(url)?xtPlaylistMedia.get(url):(url.contains("/playlist/")?catalogDb().readScopedMediaUrl(xtActive.id,url):Xtream.streamUrl(xtActive,url));}catch(Exception e){return null;}}try{android.net.Uri u=android.net.Uri.parse(url);if(u.getHost()==null||!("http".equalsIgnoreCase(u.getScheme())||"https".equalsIgnoreCase(u.getScheme()))||u.getUserInfo()!=null)return null;}catch(Exception e){return null;}return url;}
 String castMime(String url,Channel channel){String path=android.net.Uri.parse(url).getPath();path=path==null?"":path.toLowerCase(Locale.ROOT);if(path.endsWith(".m3u8")||path.endsWith(".m3u"))return "application/x-mpegURL";if(path.endsWith(".mpd"))return "application/dash+xml";if(path.endsWith(".mp4")||path.endsWith(".m4v"))return "video/mp4";if(path.endsWith(".mp3"))return "audio/mpeg";if(path.endsWith(".aac"))return "audio/aac";if(path.endsWith(".ts"))return "video/mp2t";if(channel!=null&&channel.kind.equals("radio"))return "audio/mpeg";if(channel!=null&&channel.kind.equals("live"))return "application/x-mpegURL";return "video/mp4";}
 void detachCastRemote(CastSession session){try{RemoteMediaClient remote=session==null?null:session.getRemoteMediaClient();if(remote!=null&&castRemoteCallback!=null)remote.unregisterCallback(castRemoteCallback);}catch(RuntimeException ignored){}castRemoteCallback=null;}
  void watchCastRemote(RemoteMediaClient remote){if(remote==null)return;if(castRemoteCallback!=null)try{remote.unregisterCallback(castRemoteCallback);}catch(RuntimeException ignored){}castRemoteCallback=new RemoteMediaClient.Callback(){@Override public void onStatusUpdated(){if(closing||destroyed||castSession==null)return;int state=remote.getPlayerState();if(state==MediaStatus.PLAYER_STATE_PLAYING){if(player!=null)player.pause();if(selected!=null&&selected.kind.equals("radio")){getSharedPreferences("radio_playback",MODE_PRIVATE).edit().putBoolean("playing",false).apply();stopService(new android.content.Intent(MainActivity.this,RadioPlaybackService.class));}showSignal("Reproduciendo en Google Cast\n"+(selected==null?"Contenido remoto":selected.name));}else if(state==MediaStatus.PLAYER_STATE_BUFFERING){showSignal("Google Cast · Cargando contenido…");}else if(state==MediaStatus.PLAYER_STATE_PAUSED){showSignal("Google Cast · En pausa");}else if(state==MediaStatus.PLAYER_STATE_IDLE){showSignal("Google Cast · Sin reproducción activa");}}};remote.registerCallback(castRemoteCallback);}
  void castSelected(){if(castSession==null||selected==null)return;String url=mediaUrlForSelected();if(url==null){Toast.makeText(this,"Este contenido no se puede enviar como enlace directo.",Toast.LENGTH_LONG).show();return;}RemoteMediaClient remote=castSession.getRemoteMediaClient();if(remote==null){Toast.makeText(this,"El receptor Cast no está listo.",Toast.LENGTH_SHORT).show();return;}watchCastRemote(remote);boolean radio=selected.kind.equals("radio"),live=selected.kind.equals("live");MediaMetadata metadata=new MediaMetadata(radio?MediaMetadata.MEDIA_TYPE_MUSIC_TRACK:live?MediaMetadata.MEDIA_TYPE_TV_SHOW:MediaMetadata.MEDIA_TYPE_MOVIE);metadata.putString(MediaMetadata.KEY_TITLE,selected.name);MediaInfo info=new MediaInfo.Builder(url).setContentType(castMime(url,selected)).setStreamType(live||radio?MediaInfo.STREAM_TYPE_LIVE:MediaInfo.STREAM_TYPE_BUFFERED).setMetadata(metadata).build();remote.load(new MediaLoadRequestData.Builder().setMediaInfo(info).setAutoplay(true).build());showSignal("Google Cast · Solicitando reproducción…\n"+selected.name);}
 void discoverDlna(){if(selected==null){Toast.makeText(this,"Primero selecciona un canal o contenido.",Toast.LENGTH_SHORT).show();return;}if(dlnaManager==null)dlnaManager=new DlnaManager(this);Toast.makeText(this,"Buscando reproductores DLNA en tu red…",Toast.LENGTH_SHORT).show();dlnaManager.discover(new DlnaManager.Listener(){public void onDevices(List<DlnaManager.Device> devices){if(isFinishing()||closing)return;if(devices.isEmpty()){new AlertDialog.Builder(MainActivity.this).setTitle("DLNA").setMessage("No se encontraron reproductores DLNA en la misma red Wi-Fi. Activa DLNA/UPnP en el televisor y comprueba que ambos estén en la misma red.").setPositiveButton("Volver a buscar",(d,w)->discoverDlna()).setNegativeButton("Cerrar",null).show();return;}String[] names=new String[devices.size()];for(int i=0;i<devices.size();i++)names[i]=devices.get(i).name;new AlertDialog.Builder(MainActivity.this).setTitle("Enviar a dispositivo DLNA").setItems(names,(d,index)->sendDlna(devices.get(index))).setNegativeButton("Cancelar",null).show();}public void onResult(boolean ok,String message){Toast.makeText(MainActivity.this,message,Toast.LENGTH_LONG).show();}});}
 void sendDlna(DlnaManager.Device device){String url=mediaUrlForSelected();if(url==null){Toast.makeText(this,"El contenido no tiene una URL directa compatible.",Toast.LENGTH_LONG).show();return;}Toast.makeText(this,"Enviando a "+device.name+"…",Toast.LENGTH_SHORT).show();dlnaManager.play(device,url,selected.name,new DlnaManager.Listener(){public void onDevices(List<DlnaManager.Device> d){}public void onResult(boolean ok,String message){Toast.makeText(MainActivity.this,message,Toast.LENGTH_LONG).show();if(ok&&player!=null){player.pause();showSignal("Transmitiendo por DLNA\n"+selected.name);}}});}
 float lastVolume=1f;
 void safeCastMute(boolean muted){try{if(castSession!=null)castSession.setMute(muted);}catch(IOException e){Toast.makeText(this,"No se pudo cambiar el silencio de Google Cast",Toast.LENGTH_SHORT).show();}}
 void safeCastVolume(double value){try{if(castSession!=null)castSession.setVolume(value);}catch(IOException e){Toast.makeText(this,"No se pudo ajustar el volumen de Google Cast",Toast.LENGTH_SHORT).show();}}
 void toggleMute(){if(volumeBtn==null)return;if(castSession!=null){castMuted=!castMuted;safeCastMute(castMuted);volumeBtn.setText(castMuted?"🔇":"🔊");return;}if(player==null)return;float current=player.getVolume();if(current>0.001f){lastVolume=current;player.setVolume(0f);volumeBtn.setText("🔇");}else{player.setVolume(Math.max(0.05f,lastVolume));volumeBtn.setText("🔊");}}
 void volumeDialog(){if(castSession!=null){LinearLayout p=new LinearLayout(this);p.setPadding(dp(20),dp(12),dp(20),dp(8));p.setOrientation(LinearLayout.VERTICAL);TextView label=text("Volumen del televisor",15);p.addView(label);SeekBar seek=new SeekBar(this);seek.setMax(100);seek.setProgress((int)Math.round(castSession.getVolume()*100));p.addView(seek);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean user){if(user)safeCastVolume(v/100.0);label.setText("Volumen: "+v+"%");}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});new AlertDialog.Builder(this).setTitle("Volumen de Google Cast").setView(p).setNegativeButton("Cerrar",null).setNeutralButton("Silenciar",(d,w)->{castMuted=true;safeCastMute(true);volumeBtn.setText("🔇");}).show();return;}if(player==null){Toast.makeText(this,"Reproductor no disponible",Toast.LENGTH_SHORT).show();return;}LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(20),dp(12),dp(20),dp(8));TextView value=text("Volumen: "+Math.round(player.getVolume()*100)+"%",15);panel.addView(value);SeekBar slider=new SeekBar(this);slider.setMax(100);slider.setProgress(Math.round(player.getVolume()*100));panel.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int progress,boolean user){float v=progress/100f;player.setVolume(v);if(v>0.001f)lastVolume=v;value.setText("Volumen: "+progress+"%");if(volumeBtn!=null)volumeBtn.setText(v>0.001f?"🔊":"🔇");}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});new AlertDialog.Builder(this).setTitle("Control de volumen").setView(panel).setNegativeButton("Cerrar",null).setNeutralButton("Silenciar",(d,w)->{player.setVolume(0f);volumeBtn.setText("🔇");}).show();}
 void energyDialog(){new AlertDialog.Builder(this).setTitle("Ahorro de energía").setMessage("Limita el vídeo a 720p si hay una pista compatible.").setPositiveButton(energySaver?"Desactivar":"Activar",(d,w)->{energySaver=!energySaver;getPreferences(0).edit().putBoolean("energy_saver",energySaver).apply();applyVideoLimit();}).setNegativeButton("Cancelar",null).show();}
 void applyVideoLimit(){if(player!=null)player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setMaxVideoSize(energySaver||inPip()?1280:Integer.MAX_VALUE,energySaver||inPip()?720:Integer.MAX_VALUE).build());}
 void pipSettings(){sortedMenu(new AlertDialog.Builder(this).setTitle("Ventana flotante"),new String[]{autoPip?"Desactivar PiP automático":"Activar PiP automático","Permiso de imagen en imagen"},(d,i)->{if(i==0){autoPip=!autoPip;getPreferences(0).edit().putBoolean("auto_pip",autoPip).apply();refreshPip();}else if(Build.VERSION.SDK_INT>=26){try{startActivity(new android.content.Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS",android.net.Uri.parse("package:"+getPackageName())));}catch(Exception e){Toast.makeText(this,"Busca Imagen en imagen en Ajustes de Android",Toast.LENGTH_LONG).show();}}}).show();}
 void showMaussan(Channel c){
  closeMaussan();cancelRetry();generation++;selected=null;player.stop();player.clearMediaItems();wasPlaying=false;
  try{selected=c;refreshSelected();maussanWeb=new android.webkit.WebView(this);maussanWeb.setBackgroundColor(Color.BLACK);
   android.webkit.WebSettings w=maussanWeb.getSettings();w.setJavaScriptEnabled(true);w.setDomStorageEnabled(true);w.setMediaPlaybackRequiresUserGesture(false);w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);w.setSupportMultipleWindows(false);w.setJavaScriptCanOpenWindowsAutomatically(false);
   maussanWeb.setWebViewClient(new android.webkit.WebViewClient(){@Override public boolean shouldOverrideUrlLoading(android.webkit.WebView v,android.webkit.WebResourceRequest req){return req.isForMainFrame();}});
   maussanWeb.setWebChromeClient(new android.webkit.WebChromeClient());FrameLayout.LayoutParams bounds=new FrameLayout.LayoutParams(-1,-1);bounds.topMargin=dp(46);stage.addView(maussanWeb,1,bounds);video.setVisibility(View.GONE);showSignal("");bar.bringToFront();maussanWeb.loadDataWithBaseURL("https://marceya.github.io/tvmexico/",maussanHtml(),"text/html","UTF-8",null);layoutMode();refreshPip();
  }catch(RuntimeException e){closeMaussan();selected=null;refreshSelected();showSignal("Señal oficial no disponible");}
 }
 String maussanHtml(){return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head><body style='margin:0;background:black'><iframe title='Maussan TV en vivo' style='border:0;width:100vw;height:100vh' src='https://www.youtube.com/embed/live_stream?channel=UCfieQy0P2LhK1Xp-9_hy78g&amp;autoplay=1&amp;playsinline=1' allow='autoplay; encrypted-media; picture-in-picture' allowfullscreen></iframe></body></html>";}
 void closeMaussan(){if(maussanWeb!=null){maussanWeb.stopLoading();maussanWeb.onPause();stage.removeView(maussanWeb);maussanWeb.destroy();maussanWeb=null;}if(video!=null)video.setVisibility(View.VISIBLE);if(pip!=null)pip.setVisibility(supportsPip()?View.VISIBLE:View.GONE);}
 boolean isAudioOnlySelection(){return selected!=null&&(selected.kind.equals("radio")||(player!=null&&player.getPlaybackState()==Player.STATE_READY&&!player.getCurrentTracks().isTypeSupported(C.TRACK_TYPE_VIDEO)));}
 void updatePipAudioOverlay(){if(signalOverlay==null)return;if(inPip()&&isAudioOnlySelection()){signalOverlay.setText("♫\n"+selected.name+"\nRADIO EN VIVO");signalOverlay.setGravity(Gravity.CENTER);signalOverlay.setTextSize(20);signalOverlay.setVisibility(View.VISIBLE);}else signalOverlay.setVisibility(inPip()?View.GONE:signalOverlay.length()>0?View.VISIBLE:View.GONE);}
 void showSignal(String message){if(signalOverlay==null)return;if(inPip()&&isAudioOnlySelection())updatePipAudioOverlay();else{signalOverlay.setText(message);signalOverlay.setVisibility(message.isEmpty()||inPip()?View.GONE:View.VISIBLE);}if(nextSignal!=null)nextSignal.setVisibility(View.GONE);}
 void showUnavailable(String reason,boolean eligible){if(nextTask!=null)catalogHandler.removeCallbacks(nextTask);nextTask=null;boolean live=selected!=null&&selected.kind.equals("live");showSignal("Sin señal temporalmente\n"+reason);if(!live||inPip()||homeVisible)return;nextSignal.setVisibility(View.VISIBLE);nextSignal.bringToFront();if(eligible&&autoNext&&autoSteps<2&&foreground&&!inPip()&&networkPresent()&&findNextChannel()!=null){final int token=generation;signalOverlay.setText("Sin señal temporalmente\n"+reason+"\nSiguiente canal en 4 s");nextTask=()->{nextTask=null;if(token==generation&&!closing&&foreground&&!homeVisible&&!inPip()&&networkPresent())advanceChannel(true);};catalogHandler.postDelayed(nextTask,4000);}}
 Channel findNextChannel(){if(selected==null||!selected.kind.equals("live")||!section.equals("TV en vivo"))return null;List<Channel> list=zapOrder;int n=list.size();if(n<1)return null;int index=-1;final java.text.Collator col=java.text.Collator.getInstance(new Locale("es","MX"));col.setStrength(java.text.Collator.PRIMARY);for(int i=0;i<n;i++){Channel c=list.get(i);if(c.url.equals(selected.url)){index=i;break;}if(col.compare(c.name,selected.name)<=0)index=i;}for(int step=1;step<=n;step++){Channel c=list.get((index+step)%n);if(c.url.equals(selected.url)||!c.kind.equals("live")||recentlyFailed(c))continue;if(Xtream.isRef(c.url)!=(xtActive!=null)||xtActive!=null&&!c.url.startsWith("xtream://"+xtActive.id+"/"))continue;return c;}return null;}
 void advanceChannel(boolean automatic){if(closing||player==null)return;Channel next=findNextChannel();if(next==null){showUnavailable("No hay otro canal en esta lista. Cambia los filtros.",false);return;}if(automatic)autoSteps++;else cancelRetry();advancing=true;try{play(next);}finally{advancing=false;}}
 String normalizeSearchText(String value){String n=java.text.Normalizer.normalize(value==null?"":value,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(new Locale("es","MX"));return n.replaceAll("[^a-z0-9]+"," ").trim().replaceAll("\\s+"," ");}

 void searchDialog(){
  LinearLayout form=vertical();form.setPadding(dp(16),dp(12),dp(16),dp(8));
  TextView title=heading("Buscar en México TV",19);title.setPadding(dp(2),dp(2),dp(2),dp(6));form.addView(title);
  TextView subtitle=text("Canales, películas, series y estaciones de radio",12);subtitle.setTextColor(0xffaebbd0);subtitle.setPadding(dp(2),0,dp(2),dp(12));form.addView(subtitle);  final String originalQuery=search.getText().toString();final boolean[] accepted={false};EditText input=new EditText(this);input.setSingleLine(true);input.setTextSize(16);input.setTextColor(0xfff5f3ff);input.setHintTextColor(0xff9aa7bd);input.setHint("Escribe lo que deseas encontrar");input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);input.setPadding(dp(14),dp(11),dp(14),dp(11));input.setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_search,0,0,0);input.setCompoundDrawablePadding(dp(10));android.graphics.drawable.GradientDrawable inputBg=panel(surface(),bg(),12);inputBg.setStroke(dp(1),accent());input.setBackground(inputBg);input.setText(search.getText());input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence x,int start,int count,int after){}public void onTextChanged(CharSequence x,int start,int before,int count){if(searchUpdateTask!=null)searchHandler.removeCallbacks(searchUpdateTask);final String liveQuery=x.toString().trim();searchUpdateTask=()->{if(!closing){search.setText(liveQuery);limit=60;only=false;refreshCategories();render();}};searchHandler.postDelayed(searchUpdateTask,180);}public void afterTextChanged(Editable e){}});form.addView(input,new LinearLayout.LayoutParams(-1,dp(52)));
  TextView note=text("Los resultados aparecerán en la pantalla principal.",11);note.setTextColor(0xff9aa7bd);note.setPadding(dp(3),dp(10),dp(3),dp(4));form.addView(note);
  AlertDialog dialog=new AlertDialog.Builder(this).setView(form).setNegativeButton("Cancelar",null).setNeutralButton("Limpiar",null).setPositiveButton("Aceptar",null).create();
  dialog.setOnShowListener(ignored->{
   Button clear=dialog.getButton(AlertDialog.BUTTON_NEUTRAL),accept=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
   if(clear!=null){clear.setTextColor(0xffffc76a);clear.setOnClickListener(v->{input.setText("");input.requestFocus();android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(keyboard!=null)keyboard.showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);});}
   if(accept!=null){accept.setTextColor(0xff72d6b0);accept.setOnClickListener(v->{if(searchUpdateTask!=null)searchHandler.removeCallbacks(searchUpdateTask);String query=input.getText().toString().trim();search.setText(query);limit=60;only=false;accepted[0]=true;refreshCategories();render();dialog.dismiss();});}
   input.requestFocus();input.setSelection(input.length());dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
   input.post(()->{android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(keyboard!=null)keyboard.showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);});
  });
  dialog.setOnDismissListener(d->{if(searchUpdateTask!=null)searchHandler.removeCallbacks(searchUpdateTask);if(!accepted[0]){search.setText(originalQuery);refreshCategories();render();}});dialog.show();
 }
 boolean hasVod(String kind){String scope=xtActive==null?"":xtActive.id;return catalogDb().countScopedQuery(kind,scope,"","Todos","Todos","Todos","Todos",false,false,false)>0;}
 void chooseCountry(){if(section.equals("Radio")){ArrayList<String> codes=radioCountryOptions();ArrayList<String> labels=new ArrayList<>();labels.add("Todos los países");for(String code:codes)labels.add(countryLabel(code));String[] options=labels.toArray(new String[0]);int checked=country.equals("Todos")?0:Math.max(0,codes.indexOf(country)+1);sortedChoice(new AlertDialog.Builder(this).setTitle("País de las estaciones"),options,checked,(d,i)->{country=i==0?"Todos":codes.get(i-1);selectedCity="Todos";selectedState="Todos";limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show();return;}ArrayList<String> codes=new ArrayList<>();codes.add("Todos");codes.addAll(catalogDb().distinctValues("live","", "country","Todos","Todos","Todos","Todos"));codes.remove("Todos");codes.sort((a,b)->compareSpanish(countryLabel(a),countryLabel(b)));ArrayList<String> labels=new ArrayList<>();labels.add("Todos los países");for(String code:codes)labels.add(countryLabel(code));int checked=country.equals("Todos")?0:Math.max(0,codes.indexOf(country)+1);sortedChoice(new AlertDialog.Builder(this).setTitle("País"),labels.toArray(new String[0]),checked,(d,i)->{country=i==0?"Todos":codes.get(i-1);limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show();}
 ArrayList<String> radioCountryOptions(){TreeSet<String> codes=new TreeSet<>((a,b)->compareSpanish(countryLabel(a),countryLabel(b)));codes.addAll(catalogDb().distinctValues("radio","", "country","Todos",category,selectedState,selectedCity));return new ArrayList<>(codes);}
 ArrayList<String> radioCityOptions(){TreeSet<String> cities=new TreeSet<>((a,b)->compareSpanish(a,b));cities.addAll(catalogDb().distinctValues("radio","", "city",country,category,selectedState,"Todos"));return new ArrayList<>(cities);}
 ArrayList<String> radioStateOptions(){TreeSet<String> states=new TreeSet<>((a,b)->compareSpanish(a,b));if(!country.equals("Todos")&&!country.equalsIgnoreCase("mx"))return new ArrayList<>(states);states.addAll(catalogDb().distinctValues("radio","", "state","mx",category,"Todos",selectedCity));return new ArrayList<>(states);}
 void chooseState(){ArrayList<String> states=radioStateOptions();ArrayList<String> labels=new ArrayList<>();labels.add("Todos los estados");labels.addAll(states);String[] options=labels.toArray(new String[0]);int checked=Math.max(0,labels.indexOf(selectedState.equals("Todos")?"Todos los estados":selectedState));sortedChoice(new AlertDialog.Builder(this).setTitle("Estado de las estaciones mexicanas"),options,checked,(d,i)->{selectedState=i==0?"Todos":states.get(i-1);selectedCity="Todos";limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show();}
 void chooseCity(){ArrayList<String> cities=radioCityOptions();ArrayList<String> labels=new ArrayList<>();labels.add("Todas las ciudades");labels.addAll(cities);String[] options=labels.toArray(new String[0]);int checked=Math.max(0,labels.indexOf(selectedCity.equals("Todos")?"Todas las ciudades":selectedCity));sortedChoice(new AlertDialog.Builder(this).setTitle("Ciudad / localidad de las estaciones"),options,checked,(d,i)->{selectedCity=i==0?"Todos":cities.get(i-1);limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show();}
 String radioCountryCode(String value){String n=normalizeSearchText(value);switch(n){case "mexico":case "mx":return "mx";case "argentina":return "ar";case "bolivia":return "bo";case "chile":return "cl";case "colombia":return "co";case "costa rica":return "cr";case "cuba":return "cu";case "dominican republic":case "republica dominicana":return "do";case "ecuador":return "ec";case "el salvador":return "sv";case "spain":case "espana":return "es";case "guatemala":return "gt";case "honduras":return "hn";case "nicaragua":return "ni";case "panama":return "pa";case "paraguay":return "py";case "peru":return "pe";case "puerto rico":return "pr";case "uruguay":return "uy";case "venezuela":case "bolivarian republic of venezuela":return "ve";case "united states":case "united states of america":case "the united states of america":case "usa":case "estados unidos":return "us";case "equatorial guinea":case "guinea ecuatorial":return "gq";case "france":case "francia":return "fr";case "germany":case "alemania":return "de";case "italy":case "italia":return "it";case "portugal":return "pt";case "united kingdom":case "uk":return "gb";case "switzerland":case "suiza":return "ch";case "netherlands":case "holland":case "paises bajos":return "nl";case "belgium":case "belgica":return "be";case "austria":return "at";case "canada":return "ca";case "sweden":case "suecia":return "se";case "norway":case "noruega":return "no";case "denmark":case "dinamarca":return "dk";case "finland":case "finlandia":return "fi";case "ireland":case "irlanda":return "ie";case "poland":case "polonia":return "pl";case "greece":case "grecia":return "gr";case "brazil":case "brasil":return "br";case "belize":return "bz";case "haiti":return "ht";case "andorra":return "ad";case "czechia":case "czech republic":case "chequia":return "cz";case "romania":case "rumania":return "ro";case "croatia":case "croacia":return "hr";case "hungary":case "hungria":return "hu";case "slovakia":case "eslovaquia":return "sk";case "slovenia":case "eslovenia":return "si";case "ukraine":case "ucrania":return "ua";case "russia":case "rusia":return "ru";case "turkey":case "turquia":return "tr";default:return radioCountryCodeFromLocale(value);}}
 String radioCountryCodeFromLocale(String value){if(value==null)return "Otros";String raw=value.trim();if(raw.matches("(?i)[a-z]{2}"))return raw.toLowerCase(Locale.ROOT);String normalized=normalizeSearchText(raw);for(String iso:Locale.getISOCountries()){Locale locale=new Locale("",iso);String es=normalizeSearchText(locale.getDisplayCountry(new Locale("es","MX"))),en=normalizeSearchText(locale.getDisplayCountry(Locale.ENGLISH));if(normalized.equals(es)||normalized.equals(en))return iso.toLowerCase(Locale.ROOT);}return "Otros";}
 void chooseCategory(){
  String kind=section.equals("TV en vivo")?"live":section.equals("Radio")?"radio":section.equals("Películas")?"movie":section.equals("Series")?"series":"live";
  String scope=xtActive!=null&&!section.equals("Radio")?xtActive.id:"";
  String countryFilter=section.equals("Radio")||section.equals("TV en vivo")?country:"Todos";
  String stateFilter=section.equals("Radio")?selectedState:"Todos",cityFilter=section.equals("Radio")?selectedCity:"Todos";
  boolean spanish=kind.equals("live")&&scope.isEmpty()&&!allLanguages&&!otherLanguages,other=kind.equals("live")&&scope.isEmpty()&&otherLanguages;
  TreeMap<String,Integer> counts=section.equals("Favoritos")?catalogDb().favoriteCategoryCounts(scope,"",countryFilter,cityFilter,stateFilter):catalogDb().categoryCountsScoped(kind,scope,"",countryFilter,stateFilter,cityFilter,only,spanish,other);
  ArrayList<String> labels=new ArrayList<>();labels.add("Todos");for(String name:counts.keySet())if(name!=null&&!name.trim().isEmpty())labels.add(name);
  String[] options=labels.toArray(new String[0]);int checked=Math.max(0,labels.indexOf(category));
  sortedChoice(new AlertDialog.Builder(this).setTitle("Selecciona una categoría"),options,checked,(dialog,which)->{category=options[which];limit=60;refreshCategories();render();}).setNegativeButton("Cancelar",null).show();
 }
 void updateVodTabs(){if(tabs==null)return;boolean movies=hasVod("movie"),series=hasVod("series");if((section.equals("Películas")&&!movies)||(section.equals("Series")&&!series)){section="TV en vivo";country="Todos";category="Todos";limit=60;only=false;search.setText("");}for(int i=0;i<tabs.getChildCount();i++){View t=tabs.getChildAt(i);String tag=String.valueOf(t.getTag());t.setVisibility((tag.equals("Películas")&&!movies)||(tag.equals("Series")&&!series)?View.GONE:View.VISIBLE);}}
 void refreshCategories(){updateVodTabs();refreshHome();
  languageButton.setText(section.equals("Radio")?(selectedState.equals("Todos")?"Estado":selectedState):xtActive!=null?xtActive.name:allLanguages?"Todos los idiomas":otherLanguages?"Otros idiomas":"Español");countryButton.setText(xtActive!=null&&!section.equals("Radio")?(xtActive.format.equals("m3u")?"M3U":"Xtream"):country.equals("Todos")?"Países":countryLabel(country));boolean countryAvailable=section.equals("TV en vivo")||(section.equals("Radio")&&radioCountryOptions().size()>1);countryButton.setEnabled((xtActive==null||section.equals("Radio"))&&countryAvailable);countryButton.setAlpha(countryButton.isEnabled()?1f:0.45f);
  categoryButton.setText(category.equals("Todos")?"Categorías":category);cityButton.setText(section.equals("Radio")&&!selectedCity.equals("Todos")?selectedCity:"Ciudad");boolean cityAvailable=section.equals("Radio")&&!radioCityOptions().isEmpty();cityButton.setEnabled(cityAvailable);cityButton.setAlpha(cityAvailable?1f:0.45f);fav.setText(only?"★":"☆");
  styleButton(languageButton,section.equals("Radio")?!selectedState.equals("Todos"):!allLanguages);styleButton(countryButton,!country.equals("Todos"));styleButton(categoryButton,!category.equals("Todos"));styleButton(cityButton,!selectedCity.equals("Todos"));styleButton(searchButton,search.length()>0);styleButton(fav,only);
  for(int i=0;i<tabs.getChildCount();i++){Button t=(Button)tabs.getChildAt(i);styleButton(t,section.equals("TV en vivo")?"TV".equals(t.getTag()):section.equals(t.getTag()));}
  refreshSelected();
 }
 void clearPublicCatalogCache(){
  // Reconstrucción segura: forzar todas las fuentes sin borrar primero la última copia válida.
  // Se fuerzan también las marcas por fuente (por ejemplo famelack_tv_updated) mediante forceCatalogRefresh.
  // Si una fuente está caída o no hay conexión, el catálogo anterior permanece disponible.
  country="Todos";category="Todos";selectedCity="Todos";otherLanguages=false;allLanguages=true;getPreferences(0).edit().putBoolean("all_languages",true).putBoolean("other_languages",false).putBoolean("free_catalog_ready_v2",false).commit();catalogDb().putSetting("free_catalog_ready","0");only=false;limit=60;search.setText("");categorySignature="";
  if(languageButton!=null)languageButton.setText("Todos los idiomas");if(countryButton!=null)countryButton.setText("Países");if(categoryButton!=null)categoryButton.setText("Categorías");if(cityButton!=null)cityButton.setText("Ciudad");
  refreshCategories();render();refreshHome();
  updateInfo.setText("Reconstrucción solicitada · consultando fuentes públicas…");
  Toast.makeText(this,"Reconstruyendo catálogos. Se conserva la última copia válida mientras se actualizan las fuentes.",Toast.LENGTH_LONG).show();
  if(xtActive!=null)refreshXtream(true);refreshCatalog(true);refreshRadioCatalog(true);
 }
 void settingsSection(LinearLayout parent,String label){TextView t=heading(label,11);t.setTextColor(0xff9fb1cc);t.setPadding(dp(4),dp(13),dp(4),dp(5));parent.addView(t,new LinearLayout.LayoutParams(-1,-2));}
 void settingsItem(LinearLayout parent,String glyph,String title,String detail,String state,Runnable action){LinearLayout card=new LinearLayout(this);card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(dp(13),dp(8),dp(12),dp(8));card.setBackground(panel(surface(),0xff151d2c,14));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(68));cp.setMargins(0,dp(3),0,dp(3));TextView icon=heading(glyph,22);icon.setGravity(Gravity.CENTER);card.addView(icon,new LinearLayout.LayoutParams(dp(42),-1));LinearLayout copy=vertical();TextView name=heading(title,14);name.setMaxLines(1);copy.addView(name);TextView desc=text(detail,11);desc.setTextColor(0xffaab9d0);desc.setMaxLines(2);copy.addView(desc);card.addView(copy,new LinearLayout.LayoutParams(0,-2,1));TextView value=heading(state==null?"›":state,12);value.setTextColor(0xffc6d5ea);value.setGravity(Gravity.CENTER);card.addView(value,new LinearLayout.LayoutParams(-2,-2));card.setFocusable(true);card.setClickable(true);card.setOnFocusChangeListener((v,focused)->card.setBackground(panel(focused?accent():surface(),focused?0xff27314b:0xff151d2c,14)));card.setOnClickListener(v->action.run());parent.addView(card,cp);}
 void settingsDialog(){ScrollView scrollView=new ScrollView(this);scrollView.setFillViewport(true);LinearLayout body=vertical();body.setPadding(dp(14),dp(6),dp(14),dp(12));TextView intro=text("Personaliza tu experiencia, administra tus catálogos y controla la reproducción.",12);intro.setTextColor(0xffb5c4da);intro.setPadding(dp(3),dp(2),dp(3),dp(8));body.addView(intro);final AlertDialog[] dialogRef=new AlertDialog[1];
  settingsSection(body,"APARIENCIA");settingsItem(body,"◐","Colores básicos","12 combinaciones limpias y clásicas",themeIndex<12?themeNames[themeIndex]:"Elegir",()->{dialogRef[0].dismiss();showThemePicker(false);});settingsItem(body,"✦","Colores premium","8 acabados especiales y combinaciones exclusivas",themeIndex>=12?themeNames[themeIndex]:"Elegir",()->{dialogRef[0].dismiss();showThemePicker(true);});
  settingsSection(body,"CATÁLOGOS");settingsItem(body,"↻","Actualizar señales y catálogo","Consultar fuentes gratuitas y listas disponibles","Actualizar",()->{dialogRef[0].dismiss();if(xtActive!=null)refreshXtream(true);refreshCatalog(true);refreshRadioCatalog(true);Toast.makeText(this,"Reconstruyendo catálogos públicos y actualizando tus listas",Toast.LENGTH_SHORT).show();});settingsItem(body,"⌕","Restablecer filtros","Volver a todos los países, categorías, ciudades e idiomas",null,()->{dialogRef[0].dismiss();country="Todos";category="Todos";selectedCity="Todos";otherLanguages=false;allLanguages=true;getPreferences(0).edit().putBoolean("all_languages",true).putBoolean("other_languages",false).apply();only=false;search.setText("");limit=60;categorySignature="";if(languageButton!=null)languageButton.setText("Todos los idiomas");if(countryButton!=null)countryButton.setText("Países");if(categoryButton!=null)categoryButton.setText("Categorías");refreshCategories();layoutMode();render();Toast.makeText(this,"Filtros restablecidos",Toast.LENGTH_SHORT).show();});settingsItem(body,"▤","Reconstruir caché de catálogos","Borra las copias públicas y vuelve a descargar todas las fuentes; conserva tus cuentas, favoritos y listas personales","Reconstruir",()->{dialogRef[0].dismiss();clearPublicCatalogCache();});
  settingsSection(body,"REPRODUCCIÓN");settingsItem(body,"▣","Ventana flotante automática","Configurar imagen en imagen",autoPip?"Activada":"Desactivada",()->{dialogRef[0].dismiss();pipSettings();});settingsItem(body,"◉","Ahorro de energía","Limita el vídeo a 720p cuando sea posible",energySaver?"Activado":"Desactivado",()->{dialogRef[0].dismiss();energyDialog();});settingsItem(body,"◌","Señales con fallos recientes","Mostrar u ocultar canales con fallos temporales",hideFailed?"Ocultas":"Visibles",()->{hideFailed=!hideFailed;getPreferences(0).edit().putBoolean("hide_failed",hideFailed).apply();dialogRef[0].dismiss();render();settingsDialog();});settingsItem(body,"⇄","Siguiente canal automático","Cambiar tras un fallo de señal (máximo 2 intentos)",autoNext?"Activado":"Desactivado",()->{autoNext=!autoNext;getPreferences(0).edit().putBoolean("auto_next",autoNext).apply();if(!autoNext&&nextTask!=null){catalogHandler.removeCallbacks(nextTask);nextTask=null;}dialogRef[0].dismiss();settingsDialog();});
  settingsSection(body,"CUENTAS Y LISTAS");settingsItem(body,"☷","Mis listas M3U / Xtream","Agregar y administrar tus listas personales",xtActive==null?"Administrar":"Activa: "+xtActive.name,()->{dialogRef[0].dismiss();xtreamMenu();});
  settingsSection(body,"INFORMACIÓN");settingsItem(body,"ⓘ","Acerca de México TV","Versión, información y créditos",null,()->{dialogRef[0].dismiss();aboutDialog();});settingsItem(body,"⏻","Salir completamente","Cerrar la aplicación",null,()->{dialogRef[0].dismiss();closeApp();});
  scrollView.addView(body,new ScrollView.LayoutParams(-1,-2));int maxHeight=Math.min(dp(620),getResources().getDisplayMetrics().heightPixels-dp(150));scrollView.setLayoutParams(new ViewGroup.LayoutParams(-1,maxHeight));dialogRef[0]=new AlertDialog.Builder(this).setTitle("⚙  AJUSTES · MÉXICO TV").setView(scrollView).setNegativeButton("Cerrar",null).create();dialogRef[0].show();if(tvMode()&&body.getChildCount()>2)body.getChildAt(2).requestFocus();
 }
 void showThemePicker(boolean premium){int from=premium?12:0,to=premium?colors.length:12;String[] options=Arrays.copyOfRange(themeNames,from,to);int selectedIndex=themeIndex>=from&&themeIndex<to?themeIndex-from:-1;new AlertDialog.Builder(this).setTitle(premium?"COLORES PREMIUM":"COLORES BÁSICOS").setSingleChoiceItems(options,selectedIndex,(dialog,which)->{themeIndex=from+which;getPreferences(0).edit().putInt("theme",themeIndex).apply();applyTheme();dialog.dismiss();Toast.makeText(this,"Tema aplicado: "+themeNames[themeIndex],Toast.LENGTH_SHORT).show();}).setNegativeButton("Cerrar",null).show();}
 void applyTheme(){shell.setBackground(premiumBackground());retheme(shell);categorySignature="";refreshCategories();render();}
 void aboutDialog(){
  String version="Versión no disponible";int code=0;
  try{android.content.pm.PackageInfo pi=getPackageManager().getPackageInfo(getPackageName(),0);version=pi.versionName==null?"Versión no disponible":pi.versionName;code=Build.VERSION.SDK_INT>=28?(int)pi.getLongVersionCode():pi.versionCode;}catch(Exception ignored){}
  LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER);card.setPadding(dp(22),dp(24),dp(22),dp(24));card.setBackground(panel(accent(),bg(),18));
  ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_mexico_tv);logo.setContentDescription("Logotipo de México TV");card.addView(logo,new LinearLayout.LayoutParams(dp(92),dp(92)));
  TextView brand=text("MÉXICO TV",28);brand.setGravity(Gravity.CENTER);brand.setTypeface(null,android.graphics.Typeface.BOLD);card.addView(brand);
  TextView ver=text(("VERSIÓN "+version+" PREMIUM  •  2026").toUpperCase(Locale.ROOT),14);ver.setGravity(Gravity.CENTER);ver.setTypeface(null,android.graphics.Typeface.BOLD);card.addView(ver);
  TextView build=text("Código de versión: "+code,12);build.setGravity(Gravity.CENTER);card.addView(build);
  TextView line=text("Televisión y entretenimiento sin fronteras",15);line.setGravity(Gravity.CENTER);card.addView(line);
  TextView author=text("Hecho por MARCELLA Software",19);author.setGravity(Gravity.CENTER);author.setTypeface(null,android.graphics.Typeface.BOLD);card.addView(author);
  TextView info=text("Catálogos públicos y contenido autorizado · "+updateInfo.getText(),12);info.setGravity(Gravity.CENTER);card.addView(info);
  TextView source=text("Datos de TV y radio: Famelack · famelack.com. Licencia MIT incluida en la aplicación.",10);source.setGravity(Gravity.CENTER);source.setTextColor(0xffb5c4da);card.addView(source);
  new AlertDialog.Builder(this).setView(card).setPositiveButton("Cerrar",null).show();
 }
String groupName(String raw){
  String g=raw.toLowerCase(Locale.ROOT);if(g.contains("science"))return "Ciencia";
  if(g.contains("movie")||g.contains("cinema"))return "Cine";if(g.contains("series"))return "Series";if(g.contains("sport"))return "Deportes";if(g.contains("news"))return "Noticias";if(g.contains("music"))return "Música";if(g.contains("kids")||g.contains("animation"))return "Infantil";if(g.contains("culture"))return "Cultura";if(g.contains("art"))return "Arte";if(g.contains("documentary"))return "Documentales";if(g.contains("entertainment"))return "Entretenimiento";if(g.contains("education"))return "Educación";if(g.contains("religious"))return "Religión";if(g.contains("general")||g.contains("local"))return "General";return "Otros";
 }
 volatile boolean forceCatalogRefresh=false; boolean loading=false; android.app.Dialog catalogPreparationDialog; android.widget.ProgressBar catalogPreparationBar; android.widget.TextView catalogPreparationTitle,catalogPreparationDetail; int catalogPreparationProgress=0;
 void readXtream(){try{xtProfiles.addAll(Xtream.read(this));String id=getPreferences(0).getString("xtream_active","");for(Xtream.Profile p:xtProfiles)if(p.id.equals(id))xtActive=p;}catch(Exception e){xtStoreError=true;}}
 void xtreamMenu(){
  if(xtStoreError){new AlertDialog.Builder(this).setTitle("Listas Xtream").setMessage("No se pudo descifrar el almacenamiento privado. Para agregar listas nuevamente puedes restablecerlo.").setPositiveButton("Restablecer",(d,i)->{getSharedPreferences("xtream",0).edit().clear().apply();privateDisk.execute(()->PrivateCatalog.clear(this));for(Xtream.Profile p:xtProfiles)signalHealth.removeScope(p.id);saveSignalHealth();xtProfiles.clear();xtStoreError=false;switchXtream(null);xtreamMenu();}).setNegativeButton("Cancelar",null).show();return;}
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(14),dp(8),dp(14),dp(8));
  ScrollView sc=new ScrollView(this);sc.addView(panel);final AlertDialog[] holder=new AlertDialog[1];
  addXtreamMenuHeading(panel,"OPCIONES DEL MENÚ");
  addXtreamMenuButton(panel,"＋ Agregar lista Xtream",()->editXtream(null),holder);
  addXtreamMenuButton(panel,"Catálogo gratuito integrado",()->switchXtream(null),holder);
  addXtreamMenuButton(panel,"＋ Agregar M3U / M3U Plus por URL",()->editPlaylist(null,""),holder);
  addXtreamMenuButton(panel,"Importar archivo M3U",()->pickPlaylist(),holder);
  addXtreamMenuButton(panel,"Importar cuentas privadas (archivo)",()->pickPrivateAccounts(),holder);
  addXtreamMenuButton(panel,"Exportar mis cuentas · sin contraseña",()->backupAccountsDialog(),holder);
  addXtreamMenuButton(panel,"Importar respaldo JSON · sin contraseña",()->pickPlainAccountsBackupImport(),holder);
  ArrayList<Xtream.Profile> list=new ArrayList<>(xtProfiles);list.sort((a,b)->compareSpanish(a.name,b.name));
  addXtreamMenuHeading(panel,"MIS LISTAS DADAS DE ALTA · "+list.size());
  if(list.isEmpty())panel.addView(text("Todavía no hay listas válidas registradas. Las listas que fallen la validación no aparecerán aquí.",12));
  for(Xtream.Profile p:list){String label=(xtActive!=null&&p.id.equals(xtActive.id)?"● ACTIVA  ":"○ LISTA  ")+p.name;addXtreamMenuButton(panel,label,()->switchXtream(p),holder);}
  if(xtActive!=null){
   addXtreamMenuHeading(panel,"ADMINISTRAR LISTA ACTIVA");
   addXtreamMenuButton(panel,"Actualizar catálogo",()->refreshXtream(true),holder);
   addXtreamMenuButton(panel,"Editar lista activa",()->{if(xtActive.format.equals("m3u"))editPlaylist(xtActive,xtActive.server);else editXtream(xtActive);},holder);
   addXtreamMenuButton(panel,"Diagnóstico de importación",()->showImportDiagnostic(),holder);
   addXtreamMenuButton(panel,"Eliminar lista activa",()->removeXtream(),holder);
  }
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Fuentes y listas").setView(sc).setNegativeButton("Cerrar",null).create();holder[0]=dialog;dialog.show();
 }
 void addXtreamMenuHeading(LinearLayout panel,String label){TextView heading=text(label,12);heading.setTextColor(0xffffd36a);heading.setTypeface(null,android.graphics.Typeface.BOLD);heading.setPadding(dp(8),dp(14),dp(8),dp(6));panel.addView(heading,new LinearLayout.LayoutParams(-1,-2));}
 void addXtreamMenuButton(LinearLayout panel,String label,Runnable task,AlertDialog[] holder){Button b=button(label);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(44));lp.setMargins(0,dp(2),0,dp(2));panel.addView(b,lp);b.setOnClickListener(v->{if(holder[0]!=null)holder[0].dismiss();task.run();});}

 EditText xtField(LinearLayout form,String hint,String value,int type){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setInputType(type);e.setText(value);if(Build.VERSION.SDK_INT>=26)e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);form.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;}
 void pickPlaylist(){if(xtProfiles.size()>=20){Toast.makeText(this,"Máximo de 20 listas",Toast.LENGTH_SHORT).show();return;}try{android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);intent.setType("*/*");intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION|android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(intent,PICK_M3U);}catch(Exception e){Toast.makeText(this,"No hay selector de archivos disponible",Toast.LENGTH_SHORT).show();}}
 @Override protected void onActivityResult(int request,int result,android.content.Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null){if(request==PICK_EXPORT_ACCOUNTS&&pendingExportPassword!=null){java.util.Arrays.fill(pendingExportPassword,'\0');pendingExportPassword=null;}return;}android.net.Uri uri=data.getData();if(request==PICK_PRIVATE){importPrivateAccounts(()->getContentResolver().openInputStream(uri),false);return;}if(request==PICK_M3U){try{getContentResolver().takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);editPlaylist(null,uri.toString());}catch(Exception e){Toast.makeText(this,"No se pudo conservar el permiso del archivo",Toast.LENGTH_LONG).show();}return;}if(request==PICK_EXPORT_ACCOUNTS){writeAccountsBackup(uri);return;}if(request==PICK_IMPORT_ACCOUNTS){promptImportAccountsPassword(uri);return;}if(request==PICK_EXPORT_PLAIN){writePlainAccountsBackup(uri);return;}if(request==PICK_IMPORT_PLAIN){importPlainAccountsBackup(uri);return;}}
 void backupAccountsDialog(){
  if(xtProfiles.isEmpty()){new AlertDialog.Builder(this).setTitle("Exportar cuentas").setMessage("Todavía no tienes perfiles Xtream o M3U guardados.").setPositiveButton("Aceptar",null).show();return;}
  new AlertDialog.Builder(this).setTitle("Exportar "+xtProfiles.size()+" cuentas").setMessage("Se creará un archivo JSON sin contraseña. Incluirá direcciones, usuarios y contraseñas de tus perfiles. Cualquier persona que tenga el archivo podrá leer esos datos. ¿Continuar?")
   .setPositiveButton("Continuar",(d,w)->{try{android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);intent.setType("application/json");intent.putExtra(android.content.Intent.EXTRA_TITLE,"MexicoTV-cuentas.json");startActivityForResult(intent,PICK_EXPORT_PLAIN);}catch(Exception e){Toast.makeText(this,"No se pudo abrir el selector de archivos",Toast.LENGTH_LONG).show();}})
   .setNegativeButton("Cancelar",null).show();
 }
 void writePlainAccountsBackup(android.net.Uri uri){
  ArrayList<Xtream.Profile> snapshot=new ArrayList<>(xtProfiles);
  privateDisk.execute(()->{try{byte[] backup=Xtream.exportPlainBackup(snapshot);try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("No se pudo crear el archivo");out.write(backup);out.flush();}java.util.Arrays.fill(backup,(byte)0);runOnUiThread(()->Toast.makeText(this,"Respaldo JSON exportado: "+snapshot.size()+" cuentas. No está protegido por contraseña.",Toast.LENGTH_LONG).show());}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"No se pudo exportar el respaldo de cuentas",Toast.LENGTH_LONG).show());}});
 }
 void pickPlainAccountsBackupImport(){try{android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);intent.setType("application/json");intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);startActivityForResult(intent,PICK_IMPORT_PLAIN);}catch(Exception e){Toast.makeText(this,"No se pudo abrir el selector de archivos",Toast.LENGTH_LONG).show();}}
 void importPlainAccountsBackup(android.net.Uri uri){
  privateValidation.submit(()->{try(InputStream input=getContentResolver().openInputStream(uri)){if(input==null)throw new IOException("Archivo no disponible");ArrayList<Xtream.Profile> incoming=Xtream.importPlainBackup(input);runOnUiThread(()->{if(closing)return;new AlertDialog.Builder(this).setTitle("Importar "+incoming.size()+" cuentas").setMessage("Se combinarán con tus cuentas actuales. Las coincidencias se actualizarán y las demás se conservarán. El archivo no requiere contraseña.")
   .setPositiveButton("Importar",(d,w)->{try{ArrayList<Xtream.Profile> merged=new ArrayList<>(xtProfiles);for(Xtream.Profile restored:incoming){int match=-1;for(int k=0;k<merged.size();k++){Xtream.Profile current=merged.get(k);boolean same=current.id.equals(restored.id)||(current.format.equals("m3u")&&restored.format.equals("m3u")&&current.server.equals(restored.server))||(!current.format.equals("m3u")&&!restored.format.equals("m3u")&&current.server.equals(restored.server)&&current.user.equals(restored.user));if(same){match=k;break;}}if(match>=0)merged.set(match,restored);else merged.add(restored);if(merged.size()>20)throw new IOException("Máximo de 20 listas");}Xtream.save(this,merged);xtProfiles.clear();xtProfiles.addAll(merged);xtStoreError=false;refreshHome();Toast.makeText(this,"Respaldo restaurado: "+incoming.size()+" perfiles procesados.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"No se pudieron guardar las cuentas restauradas.",Toast.LENGTH_LONG).show();}})
   .setNegativeButton("Cancelar",null).show();});}catch(Exception e){runOnUiThread(()->{if(!closing)new AlertDialog.Builder(this).setTitle("Respaldo no válido").setMessage("El JSON no tiene el formato de México TV o contiene perfiles incorrectos. Tus cuentas actuales no se modificaron.").setPositiveButton("Aceptar",null).show();});}});
 }
 void writeAccountsBackup(android.net.Uri uri){
  char[] password=pendingExportPassword;pendingExportPassword=null;if(password==null){Toast.makeText(this,"No quedó disponible la contraseña del respaldo. Intenta exportar nuevamente.",Toast.LENGTH_LONG).show();return;}
  privateDisk.execute(()->{try{byte[] backup=Xtream.exportBackup(new ArrayList<>(xtProfiles),password);try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("No se pudo crear el archivo");out.write(backup);out.flush();}java.util.Arrays.fill(backup,(byte)0);runOnUiThread(()->Toast.makeText(this,"Respaldo cifrado creado. Guárdalo para restaurar tus cuentas en futuras versiones.",Toast.LENGTH_LONG).show());}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"No se pudo crear el respaldo de cuentas",Toast.LENGTH_LONG).show());}finally{java.util.Arrays.fill(password,'\0');}});
 }
 void pickAccountsBackupImport(){try{android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);intent.setType("*/*");intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);startActivityForResult(intent,PICK_IMPORT_ACCOUNTS);}catch(Exception e){Toast.makeText(this,"No se pudo abrir el selector de archivos",Toast.LENGTH_LONG).show();}}
 void promptImportAccountsPassword(android.net.Uri uri){
  LinearLayout form=vertical();form.setPadding(dp(18),dp(8),dp(18),dp(8));EditText pass=xtField(form,"Contraseña del respaldo","",129);form.addView(text("Las cuentas se agregarán o actualizarán sin borrar los perfiles que ya tienes.",12));
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Restaurar cuentas").setView(form).setPositiveButton("Descifrar e importar",null).setNegativeButton("Cancelar",null).create();dialog.show();dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.getButton(-1).setOnClickListener(v->{if(pass.length()<8){Toast.makeText(this,"Contraseña no válida",Toast.LENGTH_SHORT).show();return;}char[] password=pass.getText().toString().toCharArray();dialog.dismiss();restoreAccountsBackup(uri,password);});
 }
 void restoreAccountsBackup(android.net.Uri uri,char[] password){
  privateValidation.submit(()->{try(InputStream input=getContentResolver().openInputStream(uri)){if(input==null)throw new IOException("Archivo no disponible");ArrayList<Xtream.Profile> incoming=Xtream.importBackup(input,password);runOnUiThread(()->{if(closing)return;new AlertDialog.Builder(this).setTitle("Importar "+incoming.size()+" cuentas").setMessage("Se combinarán con tus cuentas actuales. Las coincidencias se actualizarán; las demás se conservarán.").setPositiveButton("Importar",(d,w)->{try{ArrayList<Xtream.Profile> merged=new ArrayList<>(xtProfiles);for(Xtream.Profile restored:incoming){int match=-1;for(int k=0;k<merged.size();k++){Xtream.Profile current=merged.get(k);boolean same=current.id.equals(restored.id)||(current.format.equals("m3u")&&restored.format.equals("m3u")&&current.server.equals(restored.server))||(!current.format.equals("m3u")&&!restored.format.equals("m3u")&&current.server.equals(restored.server)&&current.user.equals(restored.user));if(same){match=k;break;}}if(match>=0)merged.set(match,restored);else merged.add(restored);if(merged.size()>20)throw new IOException("Máximo de 20 listas");}Xtream.save(this,merged);xtProfiles.clear();xtProfiles.addAll(merged);xtStoreError=false;refreshHome();Toast.makeText(this,"Respaldo restaurado: "+incoming.size()+" perfiles procesados.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"No se pudieron guardar las cuentas restauradas.",Toast.LENGTH_LONG).show();}}).setNegativeButton("Cancelar",null).show();});}catch(Exception e){runOnUiThread(()->{if(!closing)new AlertDialog.Builder(this).setTitle("No se pudo abrir el respaldo").setMessage("La contraseña puede ser incorrecta o el archivo estar dañado. Tus cuentas actuales no se modificaron.").setPositiveButton("Aceptar",null).show();});}finally{java.util.Arrays.fill(password,'\0');}});
 }
 void validateAndSave(Xtream.Profile p,AlertDialog dialog){
  if(closing)return;Button save=dialog.getButton(-1);if(save==null||!save.isEnabled())return;save.setEnabled(false);save.setText("Comprobando cuenta…");
  showCatalogPreparation();updateCatalogPreparation(3,"Validando y guardando tu lista","Descargando y guardando el catálogo por bloques…");
  privateValidation.submit(()->{
   try{
    org.json.JSONObject auth=p.format.equals("m3u")?null:Xtream.auth(p);
    if(p.format.equals("m3u")){
     if(!p.server.startsWith("http://")&&!p.server.startsWith("https://")&&!p.server.startsWith("content://"))
      throw new PrivateHttp.Failure("La dirección de la lista no es válida.");
    }
    runOnUiThread(()->{if(!closing&&dialog.isShowing())save.setText("Guardando cuenta…");});
    PrivateCatalogImporter.Outcome imported=PrivateCatalogImporter.run(this,p,auth,(stage,count,kind)->
      runOnUiThread(()->{if(!closing){int pct=Math.min(95,5+(count*90/105000));updateCatalogPreparation(pct,"Organizando tu catálogo",stage);if(dialog.isShowing()){Button current=dialog.getButton(-1);if(current!=null)current.setText(stage);}}}));
    runOnUiThread(()->{
     if(closing||!dialog.isShowing()){finishCatalogPreparation(false);return;}
     finishCatalogPreparation(true);
     ArrayList<Xtream.Profile> next=new ArrayList<>(xtProfiles);
     for(Iterator<Xtream.Profile> it=next.iterator();it.hasNext();)if(it.next().id.equals(p.id))it.remove();
     next.add(p);
     try{
      Xtream.save(this,next);xtProfiles.clear();xtProfiles.addAll(next);dialog.dismiss();
      switchXtream(p);
      Toast.makeText(this,"Lista guardada: "+imported.liveCount+" canales · "+imported.movieCount+" películas · "+imported.seriesCount+" series.",Toast.LENGTH_LONG).show();
     }catch(Exception e){
      save.setEnabled(true);save.setText("Guardar");
      new AlertDialog.Builder(this).setTitle("Error de almacenamiento").setMessage("No se pudo guardar de forma segura. El perfil anterior se conserva.").setPositiveButton("Aceptar",null).show();
     }
    });
   }catch(Exception e){
    String msg=PrivateHttp.safeError(e);
    runOnUiThread(()->{finishCatalogPreparation(false);if(closing||!dialog.isShowing())return;save.setEnabled(true);save.setText("Guardar");
     new AlertDialog.Builder(this).setTitle("No se pudo validar la lista").setMessage(msg+"\nNo se agregó al menú ni se guardaron las credenciales. Revisa los datos e inténtalo nuevamente.").setPositiveButton("Aceptar",null).show();});
   }
  });
 }
 void ensureSuperLatinoProfile(){
  final String id="7f4c2b1e-9d63-4a80-b1c5-2e6f8a0d3c91";
  for(Xtream.Profile p:xtProfiles)if(p.id.equals(id)||p.name.equalsIgnoreCase("Súper Latino"))return;
  try{ArrayList<Xtream.Profile> next=new ArrayList<>(xtProfiles);next.add(new Xtream.Profile(id,"Súper Latino","http://superxlatino.com:8880/get.php?username=NJY6473&password=4gusfBUZnXcG&type=m3u_plus","","","m3u"));Xtream.save(this,next);xtProfiles.clear();xtProfiles.addAll(next);}catch(Exception e){xtImportDiagnostic="No se pudo registrar la lista privada Súper Latino: "+PrivateHttp.safeError(e);}
 }
 void saveProfileMetadataOnly(Xtream.Profile p,AlertDialog dialog){try{ArrayList<Xtream.Profile> next=new ArrayList<>(xtProfiles);boolean found=false;for(int i=0;i<next.size();i++)if(next.get(i).id.equals(p.id)){next.set(i,p);found=true;break;}if(!found)throw new IOException("Cuenta no encontrada");Xtream.save(this,next);xtProfiles.clear();xtProfiles.addAll(next);if(xtActive!=null&&xtActive.id.equals(p.id))xtActive=p;dialog.dismiss();refreshHome();refreshCategories();render();Toast.makeText(this,"Nombre de la cuenta actualizado. El catálogo y la reproducción se conservaron.",Toast.LENGTH_LONG).show();}catch(Exception e){new AlertDialog.Builder(this).setTitle("No se pudo actualizar el nombre").setMessage("La cuenta anterior se conserva. "+PrivateHttp.safeError(e)).setPositiveButton("Aceptar",null).show();}}
 void editPlaylist(Xtream.Profile old,String source){editPlaylist(old,source,"Mi lista M3U");}
 void editPlaylist(Xtream.Profile old,String source,String defaultName){if(old==null&&xtProfiles.size()>=20){Toast.makeText(this,"Máximo de 20 listas",Toast.LENGTH_SHORT).show();return;}boolean local=source.startsWith("content://");LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(18),dp(8),dp(18),dp(8));EditText name=xtField(form,"Nombre de la lista",old==null?defaultName:old.name,1),url=xtField(form,"https://servidor/lista.m3u",source,17);if(local)url.setVisibility(View.GONE);form.addView(text("Usa listas propias o autorizadas. HTTP no protege credenciales ni contenido en tránsito.",12));AlertDialog d=new AlertDialog.Builder(this).setTitle(old==null?"Agregar M3U / M3U Plus":"Editar lista M3U").setView(form).setPositiveButton("Guardar",null).setNegativeButton("Cancelar",null).create();d.show();d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.getButton(-1).setOnClickListener(v->{String n=name.getText().toString().trim(),u=local?source:url.getText().toString().trim();if(n.isEmpty()||(!local&&!Playlist.network(u))){Toast.makeText(this,"Introduce un nombre y URL HTTP o HTTPS válida",Toast.LENGTH_LONG).show();return;}Xtream.Profile p=new Xtream.Profile(old==null?UUID.randomUUID().toString():old.id,n,u,"","","m3u");if(old!=null&&old.name.equals(n)&&old.server.equals(u)){d.dismiss();return;}if(old!=null&&old.server.equals(u)){saveProfileMetadataOnly(p,d);return;}Runnable save=()->validateAndSave(p,d);if(u.startsWith("http://"))new AlertDialog.Builder(this).setTitle("Conexión sin cifrado").setMessage("HTTP puede exponer credenciales. ¿Continuar?").setPositiveButton("Continuar",(a,i)->save.run()).setNegativeButton("Cancelar",null).show();else save.run();});}
 void pasteAccount(EditText name,EditText server,EditText user,EditText pass){try{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cm==null||!cm.hasPrimaryClip())throw new IOException();android.content.ClipData clip=cm.getPrimaryClip();if(clip==null||clip.getItemCount()==0)throw new IOException();String value=String.valueOf(clip.getItemAt(0).coerceToText(this));if(value.length()>16384)throw new IOException();String base="",u="",p="";java.util.regex.Matcher url=java.util.regex.Pattern.compile("(?i)https?://[^\\s<>]+").matcher(value);if(url.find()){String raw=url.group();base=Xtream.normalizeServer(raw);android.net.Uri parsed=android.net.Uri.parse(raw);u=parsed.getQueryParameter("username");p=parsed.getQueryParameter("password");}java.util.regex.Matcher um=java.util.regex.Pattern.compile("(?im)(?:username|usuario)\\s*:\\s*([^\\r\\n]+)").matcher(value),pm=java.util.regex.Pattern.compile("(?im)(?:password|contraseña|contrasena)\\s*:\\s*([^\\r\\n]+)").matcher(value);if(um.find())u=um.group(1).trim();if(pm.find())p=pm.group(1).trim();if(base.isEmpty()||u==null||u.isEmpty()||p==null||p.isEmpty())throw new IOException();if(name.length()==0)name.setText("Mi cuenta Xtream");server.setText(base);user.setText(u);pass.setText(p);Toast.makeText(this,"Datos colocados. Revisa y guarda la cuenta.",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Copia el mensaje con URL, usuario y contraseña, o un enlace Xtream completo.",Toast.LENGTH_LONG).show();}}
 interface AccountInput{InputStream open()throws Exception;}
 void readPrivateSeed(){if(xtStoreError||getPreferences(0).getBoolean("private_seed_applied",false))return;try{String[] assets=getAssets().list("");if(assets!=null&&Arrays.asList(assets).contains(PrivateProvision.ASSET))importPrivateAccounts(()->getAssets().open(PrivateProvision.ASSET),true);}catch(IOException ignored){}}
 void pickPrivateAccounts(){try{android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);intent.setType("*/*");intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);startActivityForResult(intent,PICK_PRIVATE);}catch(Exception e){new AlertDialog.Builder(this).setTitle("Importar cuentas").setMessage("Este dispositivo no tiene selector de archivos. Puedes usar el formulario Xtream o una compilación privada preparada localmente.").setPositiveButton("Cerrar",null).show();}}
 void importPrivateAccounts(AccountInput input,boolean seed){if(closing||xtStoreError)return;privateValidation.submit(()->{try{List<Xtream.Profile> incoming=PrivateProvision.read(input.open());runOnUiThread(()->{if(closing)return;Runnable save=()->{try{ArrayList<Xtream.Profile> next=PrivateProvision.merge(xtProfiles,incoming);Xtream.save(this,next);int added=next.size()-xtProfiles.size();xtProfiles.clear();xtProfiles.addAll(next);if(seed)getPreferences(0).edit().putBoolean("private_seed_applied",true).apply();refreshHome();Toast.makeText(this,added+" cuentas privadas guardadas. Selecciona una en Cuentas.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"No se pudo guardar el archivo de cuentas",Toast.LENGTH_LONG).show();}};if(seed)save.run();else new AlertDialog.Builder(this).setTitle("Importar "+incoming.size()+" cuentas").setMessage("Utiliza únicamente cuentas que estés autorizado a usar. Se guardarán cifradas en este dispositivo. Los servidores HTTP transmiten credenciales sin cifrado.").setPositiveButton("Importar",(d,w)->save.run()).setNegativeButton("Cancelar",null).show();});}catch(Exception e){runOnUiThread(()->{if(!closing)Toast.makeText(this,"Archivo de cuentas inválido o no disponible",Toast.LENGTH_LONG).show();});}});}
 void editXtream(Xtream.Profile old){if(old==null&&xtProfiles.size()>=20){Toast.makeText(this,"Máximo de 20 listas",Toast.LENGTH_SHORT).show();return;}LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(18),dp(8),dp(18),dp(8));EditText name=xtField(form,"Nombre de la lista",old==null?"":old.name,1),server=xtField(form,"https://servidor:puerto",old==null?"":old.server,17),user=xtField(form,"Usuario",old==null?"":old.user,1),pass=xtField(form,"Contraseña",old==null?"":old.password,129);Spinner format=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"HLS (M3U8)","MPEG-TS"});format.setAdapter(adapter);format.setSelection(old!=null&&old.format.equals("ts")?1:0);form.addView(format);Button paste=button("Pegar datos Xtream");form.addView(paste,new LinearLayout.LayoutParams(-1,dp(44)));paste.setOnClickListener(v->pasteAccount(name,server,user,pass));TextView note=text("Usa exclusivamente una cuenta autorizada. HTTPS protege las credenciales durante la conexión; HTTP las transmite sin cifrado.",12);form.addView(note);ScrollView sc=new ScrollView(this);sc.addView(form);AlertDialog dialog=new AlertDialog.Builder(this).setTitle(old==null?"Agregar lista Xtream":"Editar lista Xtream").setView(sc).setPositiveButton("Guardar",null).setNegativeButton("Cancelar",null).create();dialog.show();dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.getButton(-1).setOnClickListener(v->{try{String n=name.getText().toString().trim(),base=Xtream.normalizeServer(server.getText().toString()),u=user.getText().toString(),pw=pass.getText().toString();if(n.isEmpty()||u.isEmpty()||pw.isEmpty())throw new IOException();Xtream.Profile p=new Xtream.Profile(old==null?UUID.randomUUID().toString():old.id,n,base,u,pw,format.getSelectedItemPosition()==1?"ts":"m3u8");if(old!=null&&old.server.equals(p.server)&&old.user.equals(p.user)&&old.password.equals(p.password)&&old.format.equals(p.format)){saveProfileMetadataOnly(p,dialog);return;}Runnable save=()->validateAndSave(p,dialog);if(base.startsWith("http://"))new AlertDialog.Builder(this).setTitle("Conexión sin cifrado").setMessage("HTTP puede exponer usuario y contraseña en la red. Utiliza HTTPS cuando esté disponible. ¿Continuar con este servidor?").setPositiveButton("Continuar",(d,i)->save.run()).setNegativeButton("Cancelar",null).show();else save.run();}catch(Exception e){Toast.makeText(this,e instanceof PrivateHttp.Failure?PrivateHttp.safeError(e):"Completa los datos y una URL HTTP o HTTPS válida",Toast.LENGTH_LONG).show();}});}
 void removeXtream(){Xtream.Profile p=xtActive;if(p==null)return;new AlertDialog.Builder(this).setTitle("Eliminar lista").setMessage("Se eliminarán del dispositivo el perfil y sus credenciales guardadas.").setPositiveButton("Eliminar",(d,i)->{ArrayList<Xtream.Profile> next=new ArrayList<>(xtProfiles);for(Iterator<Xtream.Profile> it=next.iterator();it.hasNext();)if(it.next().id.equals(p.id))it.remove();try{Xtream.save(this,next);if(signalHealth.removeScope(p.id))saveSignalHealth();privateDisk.execute(()->{PrivateCatalog.delete(this,p.id);try{catalogDb().deleteScoped(p.id);}catch(RuntimeException ignored){}});xtProfiles.clear();xtProfiles.addAll(next);for(Iterator<String> it=favorites.iterator();it.hasNext();)if(it.next().startsWith("xtream://"+p.id+"/"))it.remove();getPreferences(0).edit().putStringSet("favorites",new HashSet<>(favorites)).apply();switchXtream(null);}catch(Exception e){Toast.makeText(this,"No se pudo eliminar la lista",Toast.LENGTH_SHORT).show();}}).setNegativeButton("Cancelar",null).show();}
 void switchXtream(Xtream.Profile profile){switchXtream(profile,null);}
 void switchXtream(Xtream.Profile profile,Xtream.Result validated){switchXtream(profile,validated,null,false);}
 void switchXtream(Xtream.Profile profile,Xtream.Result validated,org.json.JSONObject auth,boolean fresh){if(closing)return;zapOrder=Collections.emptyList();autoSteps=0;homeVisible=false;layoutMode();xtGeneration++;if(xtTask!=null)xtTask.cancel(true);xtBusy=false;xtStage="";xtImportDiagnostic="";xtRestored=false;xtLast=0;xtAllowHls=true;xtAllowTs=true;xtActive=profile;xtLive.clear();xtVod.clear();xtPlaylistMedia.clear();xtLiveCount=0;xtMovieCount=0;xtSeriesCount=0;getPreferences(0).edit().putString("xtream_active",profile==null?"":profile.id).apply();closeMaussan();cancelRetry();generation++;selected=null;player.stop();player.clearMediaItems();wasPlaying=false;showSignal("MÉXICO TV\nSelecciona un canal");refreshPip();section="TV en vivo";country="Todos";category="Todos";otherLanguages=false;allLanguages=true;getPreferences(0).edit().putBoolean("all_languages",true).putBoolean("other_languages",false).apply();only=false;limit=60;search.setText("");refreshCategories();render();if(profile!=null){if(validated!=null){xtRestored=true;applyXtreamResult(profile,validated);}else if(fresh){xtRestored=true;refreshXtream(true,auth);}else restorePrivateCatalog();}}
 void showImportDiagnostic(){new AlertDialog.Builder(this).setTitle("Diagnóstico de importación").setMessage("TV: "+xtLiveCount+"\nPelículas: "+xtMovieCount+"\nSeries: "+xtSeriesCount+"\n"+(xtBusy?xtStage+"\n":"")+(xtImportDiagnostic.isEmpty()?"Sin error registrado":xtImportDiagnostic)+"\nNo incluye enlaces privados ni contraseñas.").setPositiveButton("Cerrar",null).show();}
 void mergePrivateRows(ArrayList<Channel> target,List<Channel> incoming,String kind,boolean incomplete){if(!incomplete){for(Iterator<Channel> it=target.iterator();it.hasNext();)if(it.next().kind.equals(kind))it.remove();}HashMap<String,Integer> positions=new HashMap<>();for(int i=0;i<target.size();i++)positions.put(target.get(i).url,i);for(Channel c:incoming){if(!c.kind.equals(kind))continue;Integer at=positions.get(c.url);if(at==null){positions.put(c.url,target.size());target.add(c);}else{Channel old=target.get(at);if((old.poster==null||old.poster.isEmpty())&&c.poster!=null&&!c.poster.isEmpty())target.set(at,c);}}}
 void mergeXtreamResult(Xtream.Profile p,Xtream.Result result){xtAllowHls=result.allowHls;xtAllowTs=result.allowTs;if(result.liveOk)mergePrivateRows(xtLive,result.live,"live",result.incomplete);if(result.movieOk)mergePrivateRows(xtVod,result.vod,"movie",result.incomplete);if(result.seriesOk)mergePrivateRows(xtVod,result.vod,"series",result.incomplete);xtPlaylistMedia.putAll(result.media);HashSet<String> refs=new HashSet<>();for(Channel c:xtLive)refs.add(c.url);for(Channel c:xtVod)refs.add(c.url);xtPlaylistMedia.keySet().retainAll(refs);xtImportDiagnostic=result.diagnostic;refreshCategories();render();}
 void persistPrivateCatalogToSqlite(Xtream.Profile p){
  if(p==null)return;PrivateCatalog.Snapshot snap=new PrivateCatalog.Snapshot();snap.updated=xtLast;snap.result.allowHls=xtAllowHls;snap.result.allowTs=xtAllowTs;snap.result.liveOk=true;snap.result.movieOk=true;snap.result.seriesOk=true;snap.result.live.addAll(xtLive);snap.result.vod.addAll(xtVod);snap.result.media.putAll(xtPlaylistMedia);persistPrivateCatalogToSqlite(p,snap,false);
 }
 void persistPrivateCatalogToSqlite(Xtream.Profile p,PrivateCatalog.Snapshot snap,boolean writeBackup){
  if(p==null||snap==null)return;
  try{privateDisk.execute(()->{try{
   ArrayList<Channel> movies=new ArrayList<>(),series=new ArrayList<>();
   if(snap.result.liveOk){if(snap.result.live.isEmpty())catalogDb().deleteScopedKind("live",p.id,"xtream");else catalogDb().replaceScopedKind("live",p.id,"xtream",snap.result.live);}
   for(Channel c:snap.result.vod)if(c!=null){if("series".equals(c.kind))series.add(c);else if("movie".equals(c.kind))movies.add(c);}
   if(snap.result.movieOk){if(movies.isEmpty())catalogDb().deleteScopedKind("movie",p.id,"xtream");else catalogDb().replaceScopedKind("movie",p.id,"xtream",movies);}
   if(snap.result.seriesOk){if(series.isEmpty())catalogDb().deleteScopedKind("series",p.id,"xtream");else catalogDb().replaceScopedKind("series",p.id,"xtream",series);}
   if(!snap.result.media.isEmpty())catalogDb().replaceScopedMedia(p.id,snap.result.media);
   if(writeBackup)PrivateCatalog.write(this,p,snap);
  }catch(Exception e){if(writeBackup)runOnUiThread(()->{if(!closing&&xtActive!=null&&xtActive.id.equals(p.id))Toast.makeText(this,"No se pudo guardar la copia local de la lista",Toast.LENGTH_LONG).show();});}});}catch(java.util.concurrent.RejectedExecutionException ignored){}
 }
 void applyXtreamResult(Xtream.Profile p,Xtream.Result result){xtLast=System.currentTimeMillis();mergeXtreamResult(p,result);result.live.clear();result.vod.clear();result.media.clear();PrivateCatalog.Snapshot snap=new PrivateCatalog.Snapshot();snap.updated=xtLast;snap.result.allowHls=xtAllowHls;snap.result.allowTs=xtAllowTs;snap.result.liveOk=result.liveOk;snap.result.movieOk=result.movieOk;snap.result.seriesOk=result.seriesOk;snap.result.live.addAll(xtLive);snap.result.vod.addAll(xtVod);snap.result.media.putAll(xtPlaylistMedia);persistPrivateCatalogToSqlite(p,snap,true);}
 void restorePrivateCatalog(){
  if(closing||xtActive==null||xtRestored||xtBusy)return;
  xtRestored=true;xtBusy=true;Xtream.Profile p=xtActive;int token=xtGeneration;render();
  privateDisk.execute(()->{
   int liveCount=0,movieCount=0,seriesCount=0;long lastUpdated=0;boolean allowHls=true,allowTs=true;
   try{
    String stored=catalogDb().getSetting("private_catalog_updated_"+p.id,"0");lastUpdated=Long.parseLong(stored);
    allowHls=Boolean.parseBoolean(catalogDb().getSetting("private_catalog_allow_hls_"+p.id,"true"));
    allowTs=Boolean.parseBoolean(catalogDb().getSetting("private_catalog_allow_ts_"+p.id,"true"));
    liveCount=catalogDb().countScopedQuery("live",p.id,"","Todos","Todos","Todos","Todos",false,false,false);
    movieCount=catalogDb().countScopedQuery("movie",p.id,"","Todos","Todos","Todos","Todos",false,false,false);
    seriesCount=catalogDb().countScopedQuery("series",p.id,"","Todos","Todos","Todos","Todos",false,false,false);
   }catch(RuntimeException ignored){}
   if(liveCount+movieCount+seriesCount==0){
    try{PrivateCatalog.Snapshot legacy=PrivateCatalog.read(this,p);if(legacy!=null&&PrivateCatalogImporter.restoreLegacySnapshot(this,p,legacy)){
     liveCount=catalogDb().countScopedQuery("live",p.id,"","Todos","Todos","Todos","Todos",false,false,false);
     movieCount=catalogDb().countScopedQuery("movie",p.id,"","Todos","Todos","Todos","Todos",false,false,false);
     seriesCount=catalogDb().countScopedQuery("series",p.id,"","Todos","Todos","Todos","Todos",false,false,false);
     allowHls=legacy.result.allowHls;allowTs=legacy.result.allowTs;lastUpdated=legacy.updated;
     catalogDb().putSetting("private_catalog_updated_"+p.id,Long.toString(lastUpdated));
     catalogDb().putSetting("private_catalog_allow_hls_"+p.id,Boolean.toString(allowHls));
     catalogDb().putSetting("private_catalog_allow_ts_"+p.id,Boolean.toString(allowTs));
    }}catch(Exception ignored){}
   }
   final int l=liveCount,m=movieCount,se=seriesCount;final long restoredAt=lastUpdated;
   final boolean restoredHls=allowHls,restoredTs=allowTs;
   runOnUiThread(()->{
    if(closing||token!=xtGeneration)return;
    xtBusy=false;xtLive.clear();xtVod.clear();xtPlaylistMedia.clear();
    xtLiveCount=l;xtMovieCount=m;xtSeriesCount=se;xtLast=l+m+se>0?restoredAt:0;xtAllowHls=restoredHls;xtAllowTs=restoredTs;
    refreshCategories();render();
    if(xtLast==0||System.currentTimeMillis()-xtLast>=REFRESH_MS)refreshXtream(false);
   });
  });
 }
 void refreshXtream(boolean manual){refreshXtream(manual,null);}
 void refreshXtream(boolean manual,org.json.JSONObject auth){
  if(closing||xtActive==null||xtBusy||(!manual&&xtLast!=0&&System.currentTimeMillis()-xtLast<REFRESH_MS))return;
  Xtream.Profile p=xtActive;int token=xtGeneration;xtBusy=true;xtRefreshStarted=System.currentTimeMillis();
  xtStage="Preparando la actualización…";xtImportDiagnostic="";showCatalogPreparation();
  updateCatalogPreparation(3,"Actualizando tu lista","Preparando la conexión y el almacenamiento local…");render();
  xtTask=xtLoader.submit(()->{
   try{
    PrivateCatalogImporter.Outcome result=PrivateCatalogImporter.run(this,p,auth,(label,committed,kind)->{
     int pct=Math.min(95,5+(committed*90/105000));
     runOnUiThread(()->{if(closing||token!=xtGeneration)return;xtStage=label;updateCatalogPreparation(pct,"Organizando tu catálogo",label);});
    });
    int liveCount=catalogDb().countScopedQuery("live",p.id,"","Todos","Todos","Todos","Todos",false,false,false);
    int movieCount=catalogDb().countScopedQuery("movie",p.id,"","Todos","Todos","Todos","Todos",false,false,false);
    int seriesCount=catalogDb().countScopedQuery("series",p.id,"","Todos","Todos","Todos","Todos",false,false,false);
    runOnUiThread(()->{
     if(closing||token!=xtGeneration)return;
     xtBusy=false;xtStage="";xtLast=System.currentTimeMillis();
     xtLive.clear();xtVod.clear();xtPlaylistMedia.clear();
     xtLiveCount=liveCount;xtMovieCount=movieCount;xtSeriesCount=seriesCount;
     xtAllowHls=result.allowHls;xtAllowTs=result.allowTs;xtImportDiagnostic=result.diagnostic;
     finishCatalogPreparation(true);refreshCategories();render();
     if(manual||result.failed>0)Toast.makeText(this,"TV: "+liveCount+" · Películas: "+movieCount+" · Series: "+seriesCount+(result.failed>0?" · Consulta parcial":""),Toast.LENGTH_LONG).show();
    });
   }catch(Exception e){
    runOnUiThread(()->{
     if(closing||token!=xtGeneration)return;
     xtBusy=false;xtStage="";xtImportDiagnostic=PrivateHttp.safeError(e);finishCatalogPreparation(false);refreshCategories();render();
     if(manual||xtLiveCount+xtMovieCount+xtSeriesCount==0)new AlertDialog.Builder(this).setTitle("Error de lista").setMessage(PrivateHttp.safeError(e)).setPositiveButton("Aceptar",null).show();
     else Toast.makeText(this,"No se pudo completar la actualización; se conserva el catálogo anterior.",Toast.LENGTH_LONG).show();
    });
   }
  });
 }
 void showEpisodes(Channel show){Xtream.Profile p=xtActive;if(p==null)return;int token=xtGeneration;Toast.makeText(this,"Consultando episodios",Toast.LENGTH_SHORT).show();xtLoader.submit(()->{try{ArrayList<Channel> eps=Xtream.episodes(p,show);runOnUiThread(()->{if(closing||token!=xtGeneration)return;if(eps.isEmpty()){Toast.makeText(this,"No hay episodios disponibles",Toast.LENGTH_SHORT).show();return;}eps.sort((a,b)->compareSpanish(a.name,b.name));String[] labels=new String[eps.size()];for(int i=0;i<eps.size();i++)labels[i]=eps.get(i).name;new AlertDialog.Builder(this).setTitle(show.name).setItems(labels,(d,i)->play(eps.get(i))).setNegativeButton("Cerrar",null).show();});}catch(Exception e){runOnUiThread(()->{if(!closing&&token==xtGeneration)Toast.makeText(this,"Episodios no disponibles",Toast.LENGTH_SHORT).show();});}});}
 void restoreUnifiedPublicSources(){android.content.SharedPreferences p=getPreferences(0);if(p.getBoolean("unified_catalog_313",false))return;String[] keys={"tv_nexonic","tv_legalfree","tv_nexus","tv_freetv","tv_documentary","tv_news","tv_sports","tv_science","tv_culture","tv_education","tv_entertainment","tv_travel","tv_weather","tv_cooking","tv_business","tv_lifestyle","tv_religious","tv_music","tv_kids","tv_animation","tv_auto","tv_classic","tv_comedy","tv_family","tv_general","tv_interactive","tv_legislative","tv_outdoor","tv_public","tv_relax","tv_shop","tv_tdt","movie_nexonic","movie_legalfree","movie_nexus","movie_publicdomain","movie_iptvorg","series_nexonic","series_legalfree","series_nexus","series_publicdomain","series_iptvorg"};android.content.SharedPreferences.Editor e=p.edit();for(String key:keys)e.putBoolean("free_source_"+key,true);e.putBoolean("unified_catalog_313",true).apply();}
 boolean freeSourceEnabled(String key){return getPreferences(0).getBoolean("free_source_"+key,true);}
 void freeCatalogSourcesDialog(){
  String[] labels={"SUPER LATINO · TV independiente","SUPER LATINO · Películas independiente","SUPER LATINO · Series independiente","TV · Nexonic IPTV","TV · LegalFree IPTV","TV · IPTV Nexus México","TV · Free-TV Global","TV · IPTV-org Documentales","TV · IPTV-org Noticias","TV · IPTV-org Deportes","TV · IPTV-org Ciencia","TV · IPTV-org Cultura","TV · IPTV-org Educación","TV · IPTV-org Entretenimiento","TV · IPTV-org Viajes","TV · IPTV-org Clima","TV · IPTV-org Cocina","TV · IPTV-org Negocios","TV · IPTV-org Estilo de vida","TV · IPTV-org Religión","TV · IPTV-org Música","TV · IPTV-org Infantil","TV · IPTV-org Animación","TV · IPTV-org Automóviles","TV · IPTV-org Clásicos","TV · IPTV-org Comedia","TV · IPTV-org Familiar","TV · IPTV-org General","TV · IPTV-org Interactivo","TV · IPTV-org Institucional","TV · IPTV-org Aire libre","TV · IPTV-org Público","TV · IPTV-org Relax","TV · IPTV-org Tienda","TV · TDTChannels","Películas · Nexonic IPTV","Películas · LegalFree IPTV","Películas · IPTV Nexus","Películas · PublicDomainM3U","Películas · IPTV-org","Series · Nexonic IPTV","Series · LegalFree IPTV","Series · IPTV Nexus","Series · PublicDomainM3U","Series · IPTV-org"};
  String[] keys={"super_latino_tv","super_latino_movies","super_latino_series","tv_nexonic","tv_legalfree","tv_nexus","tv_freetv","tv_documentary","tv_news","tv_sports","tv_science","tv_culture","tv_education","tv_entertainment","tv_travel","tv_weather","tv_cooking","tv_business","tv_lifestyle","tv_religious","tv_music","tv_kids","tv_animation","tv_auto","tv_classic","tv_comedy","tv_family","tv_general","tv_interactive","tv_legislative","tv_outdoor","tv_public","tv_relax","tv_shop","tv_tdt","movie_nexonic","movie_legalfree","movie_nexus","movie_publicdomain","movie_iptvorg","series_nexonic","series_legalfree","series_nexus","series_publicdomain","series_iptvorg"};  boolean[] checked=new boolean[keys.length];for(int i=0;i<keys.length;i++)checked[i]=freeSourceEnabled(keys[i]);
  new AlertDialog.Builder(this).setTitle("Catálogos gratuitos · Fuentes").setMultiChoiceItems(labels,checked,(d,which,isChecked)->checked[which]=isChecked).setPositiveButton("Guardar y actualizar",(d,w)->{android.content.SharedPreferences.Editor edit=getPreferences(0).edit();for(int i=0;i<keys.length;i++)edit.putBoolean("free_source_"+keys[i],checked[i]);edit.remove("open_live_catalog").remove("open_live_updated").remove("open_vod_catalog").remove("open_vod_updated");edit.apply();if(!freeSourceEnabled("super_latino_tv")){openLiveChannels.removeIf(c->c.description!=null&&c.description.startsWith("SUPER LATINO · Catálogo gratuito"));try{catalogDb().deleteScopedKind("live","","SUPER LATINO · Catálogo gratuito");}catch(RuntimeException ignored){}}if(!freeSourceEnabled("super_latino_movies")){vod.removeIf(c->"movie".equals(c.kind)&&c.description!=null&&c.description.startsWith("SUPER LATINO · Catálogo gratuito"));try{catalogDb().deleteScopedKind("movie","","SUPER LATINO · Catálogo gratuito");}catch(RuntimeException ignored){}}if(!freeSourceEnabled("super_latino_series")){vod.removeIf(c->"series".equals(c.kind)&&c.description!=null&&c.description.startsWith("SUPER LATINO · Catálogo gratuito"));try{catalogDb().deleteScopedKind("series","","SUPER LATINO · Catálogo gratuito");}catch(RuntimeException ignored){}}openLiveChannels.removeIf(c->c.description!=null&&c.description.startsWith("VOD gratuito"));for(int i=vod.size()-1;i>=0;i--)if(vod.get(i).description.contains("VOD gratuito"))vod.remove(i);refreshCatalog(true);Toast.makeText(this,"Fuentes guardadas. Actualizando catálogos seleccionados…",Toast.LENGTH_LONG).show();}).setNegativeButton("Cancelar",null).show();
 }
 void pauseCatalogWorkForRadio(){
  java.util.concurrent.Future<?> task=catalogTask;if(task!=null&&!task.isDone())task.cancel(true);
  java.net.HttpURLConnection connection=activeConnection;if(connection!=null)connection.disconnect();
  loading=false;forceCatalogRefresh=false;
 }
 void refreshRadioCatalog(){refreshRadioCatalog(false);}
 void refreshRadioCatalog(boolean force){
  if(closing||destroyed)return;
  if(radioCatalogLoading){if(force)pendingRadioCatalogRefresh=true;return;}
  boolean radioPlaying=getSharedPreferences("radio_playback",MODE_PRIVATE).getBoolean("playing",false);if(radioPlaying&&!force)return;
  if(!foreground&&!force)return;
  forceRadioCatalogRefresh=force;radioCatalogLoading=true;
  try{radioTask=radioLoader.submit(()->{try{loadOpenRadioCatalog();loadCuautlaRadio();loadMexicoRadioCatalog();loadFamelackCatalog("radio");}catch(RuntimeException ignored){}finally{forceRadioCatalogRefresh=false;radioCatalogLoading=false;runOnUiThread(()->{if(!closing&&!destroyed&&foreground){persistRadioCatalog();updateInfo.setText("Radio · "+radioChannels.size()+" estaciones · "+java.text.DateFormat.getTimeInstance().format(new Date()));if(section.equals("Radio")){refreshCategories();render();}refreshHome();}});if(pendingRadioCatalogRefresh&&!closing&&foreground){pendingRadioCatalogRefresh=false;refreshRadioCatalog(true);}}});}
  catch(java.util.concurrent.RejectedExecutionException ignored){forceRadioCatalogRefresh=false;radioCatalogLoading=false;}
 }
 void showCatalogPreparation(){
  if(catalogPreparationDialog!=null&&catalogPreparationDialog.isShowing())return;
  android.app.Dialog dialog=new android.app.Dialog(this);
  LinearLayout panel=vertical();panel.setPadding(dp(22),dp(22),dp(22),dp(20));panel.setGravity(Gravity.CENTER_HORIZONTAL);panel.setBackground(panel(0xff17243a,0xff17243a,22));
  TextView emblem=heading("✦",30);emblem.setTextColor(0xffffd58a);emblem.setGravity(Gravity.CENTER);panel.addView(emblem,new LinearLayout.LayoutParams(-1,dp(38)));
  TextView title=heading("Preparando tu catálogo",19);title.setGravity(Gravity.CENTER);title.setMaxLines(2);title.setTextColor(0xfff5f7fb);panel.addView(title);
  TextView detail=text("Estamos organizando televisión, películas y series para que puedas explorar tu catálogo.",13);detail.setGravity(Gravity.CENTER);detail.setTextColor(0xffc4d0e2);detail.setPadding(0,dp(8),0,dp(15));panel.addView(detail);
  android.widget.ProgressBar progress=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgress(0);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffffc86b));progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff34445d));panel.addView(progress,new LinearLayout.LayoutParams(-1,dp(9)));
  TextView percent=text("0%",13);percent.setGravity(Gravity.CENTER);percent.setTypeface(null,android.graphics.Typeface.BOLD);percent.setTextColor(0xffffd58a);percent.setPadding(0,dp(9),0,dp(2));panel.addView(percent);
  TextView note=text("Esto se realiza al preparar el catálogo. Después, la aplicación consultará la información guardada.",11);note.setGravity(Gravity.CENTER);note.setTextColor(0xff9eacc1);note.setPadding(0,dp(7),0,0);panel.addView(note);
  dialog.setContentView(panel);dialog.setCancelable(false);dialog.setCanceledOnTouchOutside(false);android.view.Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(36),dp(430)),-2);}
  catalogPreparationDialog=dialog;catalogPreparationBar=progress;catalogPreparationTitle=title;catalogPreparationDetail=detail;catalogPreparationPercent=percent;catalogPreparationProgress=0;dialog.show();if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(36),dp(430)),-2);}
 }
 android.widget.TextView catalogPreparationPercent;
 void updateCatalogPreparation(int value,String heading,String message){
  final int p=Math.max(0,Math.min(99,value));runOnUiThread(()->{if(catalogPreparationDialog==null||!catalogPreparationDialog.isShowing())return;catalogPreparationProgress=Math.max(catalogPreparationProgress,p);catalogPreparationBar.setProgress(catalogPreparationProgress);catalogPreparationPercent.setText(catalogPreparationProgress+"%");catalogPreparationTitle.setText(heading);catalogPreparationDetail.setText(message);});
 }
 void finishCatalogPreparation(boolean success){
  runOnUiThread(()->{if(catalogPreparationDialog==null)return;if(success&&catalogPreparationDialog.isShowing()){catalogPreparationBar.setProgress(100);catalogPreparationPercent.setText("100%");catalogPreparationTitle.setText("¡Tu catálogo está listo!");catalogPreparationDetail.setText("Tu catálogo quedó guardado. Ya puedes comenzar a explorar.");catalogHandler.postDelayed(()->{if(catalogPreparationDialog!=null){catalogPreparationDialog.dismiss();catalogPreparationDialog=null;}},850L);}else{catalogPreparationDialog.dismiss();catalogPreparationDialog=null;}});
 }
 void refreshCatalog(){refreshCatalog(false);}
 void refreshCatalog(boolean force){
  if(closing||destroyed)return;
  boolean radioPlaying=getSharedPreferences("radio_playback",MODE_PRIVATE).getBoolean("playing",false);if(radioPlaying&&!force)return;
  if(cacheLoading){if(force)pendingCatalogRefresh=true;return;}
  if(xtActive!=null&&!force){refreshXtream(false);return;}
  android.content.SharedPreferences catalogPrefs=getPreferences(0);
  boolean freeCatalogReady=catalogPrefs.getBoolean("free_catalog_ready_v2",false)
      ||"1".equals(catalogDb().getSetting("free_catalog_ready","0"));
  int freeCatalogSchema=catalogPrefs.getInt("free_catalog_schema_v",0);
  // Schema 4 incorpora todas las categorías públicas disponibles. Las instalaciones previas
  // hacen una actualización única; después la marca persistente evita reconstrucciones.
  if(!force&&freeCatalogReady&&freeCatalogSchema>=4&&catalogDb().countKind("live")>0){
   // La marca persistente evita reconstruir todo. La fuente mundial se reintenta por separado
   // si falló temporalmente, sin volver a descargar TV, VOD ni radio.
   if(!catalogPrefs.getBoolean("free_catalog_ready_v2",false))catalogPrefs.edit().putBoolean("free_catalog_ready_v2",true).commit();
   maybeRefreshInternationalCatalog();
   maybeRefreshOpenLiveCatalog();
   updateInfo.setText("Catálogo guardado · listo para explorar");
   refreshCategories();render();refreshHome();return;
  }
  if(freeCatalogReady&&catalogDb().countKind("live")==0){
   // Marca huérfana: no hay catálogo guardado; permitir la primera construcción.
   catalogPrefs.edit().putBoolean("free_catalog_ready_v2",false).commit();
   catalogDb().putSetting("free_catalog_ready","0");
  }
  if(loading){if(force)pendingCatalogRefresh=true;return;}
  // Forzar una sola actualización integral cuando la instalación aún no tiene el esquema 2.
  forceCatalogRefresh=force||freeCatalogSchema<4;loading=true;freeRefreshStarted=System.currentTimeMillis();updateInfo.setText(force?"Reconstruyendo catálogos desde las fuentes…":"Actualizando catálogo…");
  boolean firstPreparation=!getPreferences(0).getBoolean("free_catalog_ready_v2",false)&&!"1".equals(catalogDb().getSetting("free_catalog_ready","0"));if(firstPreparation)showCatalogPreparation();
  try{catalogTask=loader.submit(()->{
   boolean complete=false;String failure="";
   try{
    updateCatalogPreparation(4,"Conectando con fuentes gratuitas","Verificando las listas públicas disponibles…");
    loadIptvOrgMexico();updateCatalogPreparation(12,"Canales de México","Integrando señales mexicanas…");
    loadFreeTv();updateCatalogPreparation(20,"Televisión gratuita","Añadiendo canales de fuentes abiertas…");
    loadBbCanales();loadUserMexicoCatalog();updateCatalogPreparation(30,"Catálogo mexicano","Organizando canales nacionales y regionales…");
    loadUserPasteCatalog();updateCatalogPreparation(38,"Listas integradas","Procesando las listas adicionales…");
    loadOpenLiveCatalog();updateCatalogPreparation(49,"Televisión internacional","Clasificando canales por país y categoría…");
    loadXtreamFreeCatalog();updateCatalogPreparation(58,"Catálogo complementario","Separando televisión, películas y series…");
    loadFamelackCatalog("tv");loadOfficial();updateCatalogPreparation(66,"Verificando televisión","Guardando y validando las fuentes de TV…");
    runOnUiThread(()->{if(!closing&&!destroyed){saveLiveCache();refreshCategories();render();refreshHome();updateInfo.setText("Televisión disponible · Preparando señales internacionales…");}});
    // La TV internacional se carga ANTES del VOD. Un error de películas o series
    // nunca debe impedir que se incorporen países y canales internacionales.
    boolean internationalComplete=false;
    try{internationalComplete=loadInternational();}catch(Exception internationalError){android.util.Log.w("MexicoTV.Catalog","International TV phase failed",internationalError);}
    updateCatalogPreparation(73,"Televisión internacional","Organizando países y señales disponibles…");
    boolean vodComplete=true;
    try{loadVod();updateCatalogPreparation(80,"Películas y series","Preparando el catálogo VOD…");}
    catch(Exception vodError){vodComplete=false;android.util.Log.w("MexicoTV.Catalog","Official VOD phase failed; continuing",vodError);}
    try{loadOpenVodCatalog();}catch(Exception vodError){vodComplete=false;android.util.Log.w("MexicoTV.Catalog","Public VOD phase failed; continuing",vodError);}
    updateCatalogPreparation(96,"Últimas verificaciones","Conservando las fuentes disponibles…");
    complete=internationalComplete&&vodComplete;
   }
   catch(RuntimeException e){failure=e.getClass().getSimpleName();}
   finally{forceCatalogRefresh=false;}
   final boolean done=complete;final String error=failure;
   runOnUiThread(()->{loading=false;if(!closing&&!destroyed){persistVodCatalog();saveLiveCache(()->{if(closing||destroyed)return;if(done&&foreground)getPreferences(0).edit().putLong("catalog_updated",System.currentTimeMillis()).apply();HashSet<String> uniqueTv=new HashSet<>();for(Channel c:channels)uniqueTv.add(canonicalChannelUrl(c.url));for(Channel c:officialChannels)uniqueTv.add(canonicalChannelUrl(c.url));for(Channel c:freeTvChannels)uniqueTv.add(canonicalChannelUrl(c.url));for(Channel c:bbCanalesChannels)uniqueTv.add(canonicalChannelUrl(c.url));for(Channel c:openLiveChannels)uniqueTv.add(canonicalChannelUrl(c.url));String summary=(done?"Actualización terminada":"Actualización parcial")+" · TV "+uniqueTv.size()+" · Radio "+radioChannels.size()+" · VOD "+vod.size();updateInfo.setText(summary+" · "+java.text.DateFormat.getTimeInstance().format(new Date()));if(!error.isEmpty())Toast.makeText(this,"Actualización parcial; se conserva el catálogo disponible.",Toast.LENGTH_LONG).show();boolean catalogReady=catalogDb().countKind("live")>0;if(catalogReady){catalogDb().putSetting("free_catalog_ready","1");getPreferences(0).edit().putBoolean("free_catalog_ready_v2",true).putInt("free_catalog_schema_v",4).putLong("free_catalog_generated_at",System.currentTimeMillis()).commit();}finishCatalogPreparation(catalogReady);refreshCategories();render();refreshHome();if(pendingCatalogRefresh){pendingCatalogRefresh=false;catalogHandler.post(()->refreshCatalog(true));}});}});
  });}catch(java.util.concurrent.RejectedExecutionException ignored){forceCatalogRefresh=false;loading=false;finishCatalogPreparation(false);}
 }
 static final int MAX_OPEN_LIVE_TOTAL=70000,MAX_OPEN_LIVE_PER_FEED=70000,MAX_OPEN_VOD_TOTAL=35000,MAX_OPEN_VOD_PER_FEED=35000;
 ArrayList<Entry> readPlaylist(String source,int maxEntries)throws Exception{return readPlaylist(source,maxEntries,12000,30000);}
 ArrayList<Entry> readPlaylist(String source,int maxEntries,int connectTimeoutMs,int readTimeoutMs)throws Exception{
  ArrayList<Entry> result=new ArrayList<>();java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(source).openConnection();activeConnection=c;
  boolean validM3u=false;
  try{if(closing)throw new IOException("Cerrado");c.setConnectTimeout(connectTimeoutMs);c.setReadTimeout(readTimeoutMs);c.setRequestProperty("User-Agent","MexicoTV/3.15");c.setUseCaches(true);
   try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){String line,name="",id="",group="";int cap=Math.max(1,Math.min(70000,maxEntries));long totalChars=0L;while(!closing&&!Thread.currentThread().isInterrupted()&&(line=r.readLine())!=null&&result.size()<cap){totalChars+=line.length();if(line.length()>16384||totalChars>32L*1024L*1024L)throw new IOException("Lista M3U excede límites seguros");line=line.trim();if(line.startsWith("\uFEFF"))line=line.substring(1).trim();if(line.equalsIgnoreCase("#EXTM3U")){validM3u=true;continue;}if(line.startsWith("#EXTINF:")){validM3u=true;name=M3uReader.title(line);if(name.isEmpty())name=M3uReader.attr(line,M3uReader.NAME);id=M3uReader.attr(line,M3uReader.ID).split("@",2)[0];group=M3uReader.attr(line,M3uReader.GROUP);}else if(line.regionMatches(true,0,"https://",0,8)||line.regionMatches(true,0,"http://",0,7)){String g=group.toLowerCase(Locale.ROOT),label=name.isEmpty()?fallbackStreamName(line,result.size()+1):name;if(!g.contains("adult")&&!g.contains("xxx")&&directMedia(line))result.add(new Entry(id,label,line,group));name="";}}}
  }finally{c.disconnect();if(activeConnection==c)activeConnection=null;}
  if(!validM3u)throw new IOException("La fuente no devolvió una lista M3U válida");result.trimToSize();return result;
 }
 String attribute(String line,String key){java.util.regex.Matcher m=java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(key)+"=\"([^\"]*)\"").matcher(line);return m.find()?m.group(1):"";}
 static class Entry {String id,name,url,group;Entry(String i,String n,String u,String g){id=i;name=n;url=u;group=g;}}
 ArrayList<Entry> readPlaylist(String source)throws Exception{return readPlaylist(source,70000);}
 String originCode(String id){if(id==null)return "Otros";int dot=id.lastIndexOf('.');if(dot>=0&&id.length()==dot+3){String co=id.substring(dot+1).toLowerCase(Locale.ROOT);if(co.matches("[a-z]{2}"))return co;}return "Otros";}
 HashMap<String,String> categoryMetadata(){
  long now=System.currentTimeMillis();HashMap<String,String> result=new HashMap<>();
  try{long cachedAt=getPreferences(0).getLong("iptv_channel_meta_updated",0L);String cached=getPreferences(0).getString("iptv_channel_meta_cache","");if(cachedAt>0&&now-cachedAt<24L*60L*60L*1000L&&!cached.isEmpty()){org.json.JSONObject data=new org.json.JSONObject(cached);Iterator<String> keys=data.keys();while(keys.hasNext()){String key=keys.next();result.put(key,data.optString(key,""));}if(!result.isEmpty())return result;}}catch(Exception ignored){}
  java.net.HttpURLConnection c=null;boolean complete=false;
  try{c=(java.net.HttpURLConnection)new java.net.URL("https://iptv-org.github.io/api/channels.json").openConnection();activeConnection=c;c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setUseCaches(true);try(android.util.JsonReader r=new android.util.JsonReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){r.beginArray();while(!closing&&!Thread.currentThread().isInterrupted()&&r.hasNext()){String id="",cat="";boolean nsfw=false;r.beginObject();while(r.hasNext()){String key=r.nextName();if(key.equals("id")&&r.peek()==android.util.JsonToken.STRING)id=r.nextString();else if(key.equals("is_nsfw")&&r.peek()==android.util.JsonToken.BOOLEAN)nsfw=r.nextBoolean();else if(key.equals("categories")&&r.peek()==android.util.JsonToken.BEGIN_ARRAY){r.beginArray();while(r.hasNext()){String g=r.nextString();if(cat.isEmpty())cat=g;}r.endArray();}else r.skipValue();}r.endObject();if(!id.isEmpty())result.put(id,nsfw?"!":cat);}r.endArray();complete=true;}}
  catch(Exception ignored){}finally{if(c!=null)c.disconnect();if(activeConnection==c)activeConnection=null;}
  if(complete&&!result.isEmpty())try{org.json.JSONObject cache=new org.json.JSONObject();for(Map.Entry<String,String> entry:result.entrySet())cache.put(entry.getKey(),entry.getValue());getPreferences(0).edit().putString("iptv_channel_meta_cache",cache.toString()).putLong("iptv_channel_meta_updated",System.currentTimeMillis()).apply();}catch(Exception ignored){}
  return result;
 }
 String channelGroup(Entry e,Map<String,String> meta){String cat=meta.get(e.id);return groupName(cat==null||cat.isEmpty()?e.group:cat);}

 String canonicalChannelUrl(String raw){try{android.net.Uri u=android.net.Uri.parse(raw.trim());String scheme=u.getScheme()==null?"":u.getScheme().toLowerCase(Locale.ROOT),host=u.getHost()==null?"":u.getHost().toLowerCase(Locale.ROOT);if(host.isEmpty())return raw.trim();int port=u.getPort();String authority=host+((port>0&&!(scheme.equals("https")&&port==443)&&!(scheme.equals("http")&&port==80))?":"+port:"");String path=u.getEncodedPath()==null?"":u.getEncodedPath();return scheme+"://"+authority+path+(u.getEncodedQuery()==null?"":"?"+u.getEncodedQuery());}catch(Exception e){return raw.trim();}}
 void publishLive(ArrayList<Channel> found,String message,boolean replaceAll,Set<String> updatedCountries){
  ArrayList<Channel> snapshot=new ArrayList<>(found);
  runOnUiThread(()->{if(closing||destroyed)return;LinkedHashMap<String,Channel> merged=new LinkedHashMap<>();for(Channel c:channels)merged.putIfAbsent(canonicalChannelUrl(c.url),c);for(Channel c:snapshot)merged.putIfAbsent(canonicalChannelUrl(c.url),c);reofferSignals(snapshot,freeRefreshStarted);channels.clear();channels.addAll(merged.values());updateInfo.setText(message+" · "+channels.size()+" señales");render();});
 }
 void loadFamelackCatalog(String mediaType){
  if(closing||!Arrays.asList("tv","radio").contains(mediaType))return;
  String updatedKey="famelack_"+mediaType+"_updated";long last=getPreferences(0).getLong(updatedKey,0L);
  boolean force=mediaType.equals("radio")?forceRadioCatalogRefresh:forceCatalogRefresh;
  if(!force&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return;
  String endpoint="https://raw.githubusercontent.com/famelack/famelack-data/main/"+mediaType+"/countries/mx.json";
  String target=mediaType.equals("tv")?"Famelack México · catálogo TV actualizado":"Famelack · fuente pública verificada";
  String stage=target+"#stage:"+java.util.UUID.randomUUID();String kind=mediaType.equals("tv")?"live":"radio";
  java.net.HttpURLConnection connection=null;ArrayList<Channel> batch=new ArrayList<>(250);boolean promoted=false;int saved=0;
  try{
   connection=(java.net.HttpURLConnection)new java.net.URL(endpoint).openConnection();
   if(mediaType.equals("radio"))activeRadioConnection=connection;else activeConnection=connection;
   connection.setConnectTimeout(9000);connection.setReadTimeout(16000);connection.setUseCaches(true);connection.setRequestProperty("User-Agent","MexicoTV/4.0.9");
   if(connection.getResponseCode()<200||connection.getResponseCode()>=300)throw new IOException("Famelack HTTP "+connection.getResponseCode());
   try(android.util.JsonReader reader=new android.util.JsonReader(new InputStreamReader(connection.getInputStream(),"UTF-8"))){
    reader.beginArray();
    while(!closing&&!Thread.currentThread().isInterrupted()&&reader.hasNext()){
     String name="",country="mx",group="General";boolean blocked=false,spanish=false;ArrayList<String> streams=new ArrayList<>(4);
     reader.beginObject();
     while(reader.hasNext()){
      String key=reader.nextName();
      if(key.equals("name")&&reader.peek()==android.util.JsonToken.STRING)name=reader.nextString();
      else if(key.equals("country")&&reader.peek()==android.util.JsonToken.STRING)country=reader.nextString();
      else if(key.equals("isGeoBlocked")&&reader.peek()==android.util.JsonToken.BOOLEAN)blocked=reader.nextBoolean();
      else if(key.equals("languages")&&reader.peek()==android.util.JsonToken.BEGIN_ARRAY){reader.beginArray();while(reader.hasNext()){if(reader.peek()==android.util.JsonToken.STRING){if(reader.nextString().equalsIgnoreCase("spa"))spanish=true;}else reader.skipValue();}reader.endArray();}
      else if((key.equals("category")||key.equals("group"))&&reader.peek()==android.util.JsonToken.STRING)group=reader.nextString();
      else if(key.equals("sources")&&reader.peek()==android.util.JsonToken.BEGIN_OBJECT){
       reader.beginObject();while(reader.hasNext()){String sourceKey=reader.nextName();if(sourceKey.equals("streams")&&reader.peek()==android.util.JsonToken.BEGIN_ARRAY){
        reader.beginArray();while(reader.hasNext()){if(reader.peek()==android.util.JsonToken.STRING){if(streams.size()<100)streams.add(reader.nextString());else reader.skipValue();}else reader.skipValue();}reader.endArray();
       }else reader.skipValue();}reader.endObject();
      }else reader.skipValue();
     }
     reader.endObject();
     if(!blocked&&country.equalsIgnoreCase("mx")&&!name.trim().isEmpty())for(String url:streams){
      boolean valid=mediaType.equals("tv")?directMedia(url):famelackAudioUrl(url);if(!valid)continue;
      batch.add(new Channel(name.trim(),url,group.trim().isEmpty()?"General":group.trim(),"mx",kind,spanish?"es":"other",target,""));saved++;
      if(batch.size()==250){if(!catalogDb().appendImportBatch(kind,"",stage,batch))throw new IOException("No se pudo guardar el bloque Famelack");batch.clear();}
     }
    }
    reader.endArray();
   }
   if(!batch.isEmpty()&&!catalogDb().appendImportBatch(kind,"",stage,batch))throw new IOException("No se pudo guardar el último bloque Famelack");
   if(saved==0)throw new IOException("Famelack no devolvió señales válidas");
   promoted=catalogDb().finishCatalogImports("",new String[]{kind},new String[]{stage},new String[]{target});
   if(!promoted)throw new IOException("No se pudo activar Famelack en SQLite");
   getPreferences(0).edit().remove(mediaType.equals("radio")?"famelack_radio_catalog":"famelack_tv_catalog").putLong(updatedKey,System.currentTimeMillis()).apply();
   final int total=saved;
   runOnUiThread(()->{if(closing||destroyed)return;if(mediaType.equals("radio")){refreshCategories();render();}else{refreshCategories();render();}refreshHome();});
   if(mediaType.equals("tv"))updateCatalogPreparation(64,"Televisión",saved+" señales disponibles");
   else updateCatalogPreparation(90,"Radio",saved+" estaciones disponibles");
  }catch(Exception ignored){if(!promoted)catalogDb().discardCatalogImport("",new String[]{kind},new String[]{stage});}
  finally{batch.clear();if(connection!=null)connection.disconnect();if(mediaType.equals("radio")){if(activeRadioConnection==connection)activeRadioConnection=null;}else if(activeConnection==connection)activeConnection=null;}
 }
 boolean loadIptvOrgMexico(){
  long last=getPreferences(0).getLong("iptv_org_mx_updated",0L);if(!forceCatalogRefresh&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return true;
  try{
   HashMap<String,String> meta=categoryMetadata();
   int saved=streamPublicM3uToSqlite("https://iptv-org.github.io/iptv/countries/mx.m3u","IPTV-org México · Fuente gratuita · Catálogo gratuito",12000,12000,30000,(e,index)->{
    if("!".equals(meta.get(e.id)))return null;
    String group=channelGroup(e,meta);if(group.equals("Otros"))group=groupName(e.group);if(group.equals("Otros"))group="General";
    return new Channel(e.name,e.url,group,"mx","live","es","IPTV-org México · Fuente gratuita · Catálogo gratuito","");
   });
   if(saved<=0)return false;
   getPreferences(0).edit().putLong("iptv_org_mx_updated",System.currentTimeMillis()).apply();
   updateCatalogPreparation(18,"Canales de México",saved+" señales disponibles");
   return true;
  }catch(Exception ignored){return false;}
 }
 boolean loadInternational(){
  HashMap<String,String> meta=categoryMetadata();boolean complete=true;
  // Mantener la lista en español como fuente complementaria.
  try{
   int spanishSaved=streamPublicM3uToSqlite("https://iptv-org.github.io/iptv/languages/spa.m3u","IPTV-org · Canales en español · Catálogo gratuito",70000,12000,30000,(e,index)->{
    if("!".equals(meta.get(e.id)))return null;String co=originCode(e.id);
    return new Channel(e.name,e.url,channelGroup(e,meta),co,"live","es","IPTV-org · Canales en español · Catálogo gratuito","");
   });
   if(spanishSaved<=0)complete=false;
   updateCatalogPreparation(72,"Canales en español",Math.max(0,spanishSaved)+" señales disponibles");
  }catch(Exception error){complete=false;android.util.Log.w("MexicoTV.Catalog","Spanish IPTV source failed",error);}
  // Índice oficial agrupado por país: cubre todos los códigos publicados por IPTV-org,
  // no solamente la lista histórica y limitada de países que tenía la aplicación.
  try{
   int countrySaved=streamPublicM3uToSqlite("https://iptv-org.github.io/iptv/index.country.m3u","IPTV-org · Canales por país · Catálogo gratuito",70000,12000,30000,(e,index)->{
    if("!".equals(meta.get(e.id)))return null;String co=originCode(e.id);
    if(co.equals("Otros"))return null;
    String language=(" mx ar bo cl co cr cu do ec sv es gt hn ni pa py pe pr uy ve gq ").contains(" "+co+" ")?"es":"other";
    return new Channel(e.name,e.url,channelGroup(e,meta),co,"live",language,"IPTV-org · Canales por país · Catálogo gratuito","");
   });
   if(countrySaved<=0)complete=false;
   else getPreferences(0).edit().putLong("iptv_country_index_updated",System.currentTimeMillis()).putInt("iptv_country_index_schema",2).apply();
   updateCatalogPreparation(75,"Canales internacionales",Math.max(0,countrySaved)+" señales organizadas por país");
  }catch(Exception error){complete=false;android.util.Log.w("MexicoTV.Catalog","Country index failed",error);}
  return complete;
 }
 boolean openLiveCatalogLoading=false;
 void maybeRefreshOpenLiveCatalog(){
  if(closing||destroyed||!foreground||openLiveCatalogLoading||loading)return;
  android.content.SharedPreferences p=getPreferences(0);long last=p.getLong("open_live_updated",0L);int schema=p.getInt("open_live_schema",0);
  if(schema>=5&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return;
  openLiveCatalogLoading=true;
  try{loader.submit(()->{
   try{loadOpenLiveCatalog();}
   catch(Exception error){android.util.Log.w("MexicoTV.Catalog","Retry thematic TV categories failed",error);}
   finally{openLiveCatalogLoading=false;runOnUiThread(()->{if(!closing&&!destroyed){refreshCategories();render();refreshHome();}});}
  });}catch(java.util.concurrent.RejectedExecutionException ignored){openLiveCatalogLoading=false;}
 }
 void maybeRefreshInternationalCatalog(){
  if(closing||destroyed||!foreground||internationalCatalogLoading||loading)return;
  android.content.SharedPreferences p=getPreferences(0);long last=p.getLong("iptv_country_index_updated",0L);int schema=p.getInt("iptv_country_index_schema",0);
  if(schema>=2&&last>0&&System.currentTimeMillis()-last<24L*60L*60L*1000L)return;
  internationalCatalogLoading=true;
  try{loader.submit(()->{
   try{loadInternational();}
   catch(Exception error){android.util.Log.w("MexicoTV.Catalog","Retry international catalog failed",error);}
   finally{internationalCatalogLoading=false;runOnUiThread(()->{if(!closing&&!destroyed){refreshCategories();render();refreshHome();}});}
  });}catch(java.util.concurrent.RejectedExecutionException ignored){internationalCatalogLoading=false;}
 }
 final ArrayList<Channel> officialChannels=new ArrayList<>();
 final SignalHealth signalHealth=new SignalHealth(); long freeRefreshStarted=0,xtRefreshStarted=0;
 boolean hideFailed=false;
 static final long REFRESH_MS=6*60*60*1000L, FAILURE_MS=30*60*1000L;
 void trimOversizedCatalogCaches(){
  // Migration 4.0.4: legacy catalog caches are migration sources, not disposable temp files.
  // Keep every SharedPreferences catalog until SQLite migration and integrity checks are
  // verified on-device. Never delete a large catalog merely because it exceeds a byte limit.
 }
 void clearLegacyVoice(){for(String name:new String[]{"whisper-tiny-q5_1.bin","whisper-tiny.part"})new File(getFilesDir(),name).delete();getPreferences(0).edit().remove("cc_mode").remove("cc_enabled").apply();}
 static final String FREE_TV_MX="https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_mexico.m3u8";
 final ArrayList<Channel> freeTvChannels=new ArrayList<>();
 final ArrayList<Channel> bbCanalesChannels=new ArrayList<>();
 final ArrayList<Channel> openLiveChannels=new ArrayList<>();
 static final String BB_CANALES_M3U="https://www.cuautlaweb.mx/canales.m3u";
 // Reviewed names and IDs: free-TV project declares its catalogue free; no credentials or geo bypass.
 String freeTvCategory(String id){switch(id.toLowerCase(Locale.ROOT)){
  case "hipodromodelasamericas.mx":return "Deportes";
  case "mvmnoticias.mx":case "teleformula.mx":case "noticiasnrt.com":case "adnnoticias.mx":return "Noticias";
  case "canalonce.mx":case "mexicotraveltv.mx":return "Cultura";
  case "lasestrellas.tv":case "estrellatv.mx":return "Entretenimiento";
  case "rcgtv3.mx":case "canal6multimedios.mx":case "quierotv.mx":case "tele10nayarit.mx":return "General";
  // La lista ya está limitada a México: no descartar IDs nuevos por no estar en una whitelist.
  default:return "General";
 }}
 
void loadFreeTv(){
  long last=getPreferences(0).getLong("free_tv_updated",0L);int schema=getPreferences(0).getInt("free_tv_schema",0);
  if(!forceCatalogRefresh&&schema>=3&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return;
  try{
   String target="Free-TV · Fuente adicional · Catálogo gratuito";
   int saved=streamPublicM3uToSqlite(FREE_TV_MX,target,12000,12000,30000,(e,index)->{
    String category=freeTvCategory(e.id);if(category==null||category.isEmpty()||!directMedia(e.url))return null;
    String name=e.name.replace("Ⓢ","").trim();if(name.isEmpty())return null;
    return new Channel(name,e.url,category,"mx","live","es",target,"");
   });
   if(saved>0){getPreferences(0).edit().putLong("free_tv_updated",System.currentTimeMillis()).putInt("free_tv_schema",3).apply();
    updateCatalogPreparation(25,"Televisión gratuita",saved+" canales disponibles");
    runOnUiThread(()->{if(!closing&&!destroyed){updateInfo.setText(saved+" señales de televisión disponibles");refreshCategories();render();refreshHome();}});
   }
  }catch(Exception ignored){/* El catálogo anterior permanece activo si la fuente falla. */}
 }
static final String NEXONIC_VERIFIED="https://nexonic-technologies.github.io/nexonic-iptv/playlists/verified.m3u"; static final String LEGALFREE_LIVE="https://biskyt.github.io/legalFreeIPTVplaylist/live.m3u";
 static final String IPTV_NEXUS_MX="https://dearbulut.github.io/iptv/playlists/country/mx.m3u";
 static final String FREE_TV_GLOBAL="https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u";
 static final String[] OPEN_VOD_FEEDS={
  "https://nexonic-technologies.github.io/nexonic-iptv/playlists/vod/movies.m3u|movie|Nexonic IPTV|movie_nexonic",
  "https://nexonic-technologies.github.io/nexonic-iptv/playlists/vod/series.m3u|series|Nexonic IPTV|series_nexonic",
  "https://biskyt.github.io/legalFreeIPTVplaylist/movies.m3u|movie|LegalFree IPTV|movie_legalfree",
  "https://biskyt.github.io/legalFreeIPTVplaylist/series.m3u|series|LegalFree IPTV|series_legalfree",
  "https://dearbulut.github.io/iptv/playlists/vod/movies.m3u|movie|IPTV Nexus|movie_nexus",
  "https://dearbulut.github.io/iptv/playlists/vod/series.m3u|series|IPTV Nexus|series_nexus",
  "https://raw.githubusercontent.com/onlinem3u/publicdomainm3u/main/movies.m3u|movie|PublicDomainM3U|movie_publicdomain",
  "https://raw.githubusercontent.com/onlinem3u/publicdomainm3u/main/series.m3u|series|PublicDomainM3U|series_publicdomain",
  "https://iptv-org.github.io/iptv/categories/movies.m3u|movie|IPTV-org|movie_iptvorg",
  "https://iptv-org.github.io/iptv/categories/series.m3u|series|IPTV-org|series_iptvorg"
 };

 interface CatalogEntryMapper { Channel map(Entry entry,int index); }
 int streamPublicM3uToSqlite(String url,String targetSource,int maxEntries,int connectTimeoutMs,int readTimeoutMs,CatalogEntryMapper mapper)throws Exception{
  final String token=java.util.UUID.randomUUID().toString(),stage=targetSource+"#stage:"+token;
  final ArrayList<Channel> batch=new ArrayList<>(250);final int cap=Math.max(1,Math.min(70000,maxEntries));int accepted=0;boolean promoted=false;java.net.HttpURLConnection connection=null;
  try{
   connection=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();activeConnection=connection;
   connection.setConnectTimeout(connectTimeoutMs);connection.setReadTimeout(readTimeoutMs);connection.setUseCaches(true);connection.setRequestProperty("User-Agent","MexicoTV/4.0.9");
   if(connection.getResponseCode()<200||connection.getResponseCode()>=300)throw new IOException("HTTP "+connection.getResponseCode());
   try(BufferedReader reader=new BufferedReader(new InputStreamReader(connection.getInputStream(),"UTF-8"),32768)){
    String line,name="",id="",group="";boolean valid=false;long chars=0;
    while(!closing&&!Thread.currentThread().isInterrupted()&&(line=reader.readLine())!=null){
     chars+=line.length();if(line.length()>16384||chars>32L*1024L*1024L)throw new IOException("Lista M3U excede límites seguros");
     line=line.trim();if(line.startsWith("\uFEFF"))line=line.substring(1).trim();
     if(line.equalsIgnoreCase("#EXTM3U")){valid=true;continue;}
     if(line.startsWith("#EXTINF:")){valid=true;name=M3uReader.title(line);if(name.isEmpty())name=M3uReader.attr(line,M3uReader.NAME);id=M3uReader.attr(line,M3uReader.ID).split("@",2)[0];group=M3uReader.attr(line,M3uReader.GROUP);}
     else if(line.regionMatches(true,0,"https://",0,8)||line.regionMatches(true,0,"http://",0,7)){
      String lower=group.toLowerCase(Locale.ROOT);String label=name.isEmpty()?fallbackStreamName(line,accepted+1):name;
      if(!lower.contains("adult")&&!lower.contains("xxx")&&directMedia(line)){
       Channel item=mapper.map(new Entry(id,label,line,group),accepted);
       if(item!=null&&item.name!=null&&!item.name.trim().isEmpty()&&directMedia(item.url)){
        if(accepted>=cap)throw new IOException("La fuente supera el límite seguro; se conserva la versión anterior");
        batch.add(item);accepted++;
        if(batch.size()==250){if(!catalogDb().appendImportBatch("live","",stage,batch))throw new IOException("No se pudo guardar un bloque SQLite");batch.clear();}
       }
      }
      name="";id="";group="";
     }
    }
    if(!valid)throw new IOException("Lista M3U inválida");
   if(closing||Thread.currentThread().isInterrupted())throw new java.io.InterruptedIOException("Importación cancelada");
   }
   if(!batch.isEmpty()){if(!catalogDb().appendImportBatch("live","",stage,batch))throw new IOException("No se pudo guardar el último bloque SQLite");batch.clear();}
   if(accepted==0)throw new IOException("La fuente no contiene señales válidas");
   promoted=catalogDb().finishCatalogImports("",new String[]{"live"},new String[]{stage},new String[]{targetSource});
   if(!promoted)throw new IOException("No se pudo activar el catálogo verificado");
   return accepted;
  }catch(Exception error){if(!promoted)catalogDb().discardCatalogImport("",new String[]{"live"},new String[]{stage});throw error;}
  finally{if(connection!=null)connection.disconnect();if(activeConnection==connection)activeConnection=null;batch.clear();}
 }
 void loadOpenLiveCatalog(){
  long now=System.currentTimeMillis();boolean allFeedsSucceeded=true;ArrayList<String> completedFeedKeys=new ArrayList<>();
  String[][] feeds={
   {NEXONIC_VERIFIED,"Nexonic IPTV","other","","","tv_nexonic"},
   {LEGALFREE_LIVE,"LegalFree IPTV","other","","","tv_legalfree"},
   {IPTV_NEXUS_MX,"IPTV Nexus","es","mx","","tv_nexus"},
   {FREE_TV_GLOBAL,"Free-TV","other","","","tv_freetv"},
   {"https://iptv-org.github.io/iptv/categories/documentary.m3u","IPTV-org · Documentales","other","","Documentales","tv_documentary"},
   {"https://iptv-org.github.io/iptv/categories/news.m3u","IPTV-org · Noticias","other","","Noticias","tv_news"},
   {"https://iptv-org.github.io/iptv/categories/sports.m3u","IPTV-org · Deportes","other","","Deportes","tv_sports"},
   {"https://iptv-org.github.io/iptv/categories/science.m3u","IPTV-org · Ciencia","other","","Ciencia","tv_science"},
   {"https://iptv-org.github.io/iptv/categories/culture.m3u","IPTV-org · Cultura","other","","Cultura","tv_culture"},
   {"https://iptv-org.github.io/iptv/categories/education.m3u","IPTV-org · Educación","other","","Educación","tv_education"},
   {"https://iptv-org.github.io/iptv/categories/entertainment.m3u","IPTV-org · Entretenimiento","other","","Entretenimiento","tv_entertainment"},
   {"https://iptv-org.github.io/iptv/categories/travel.m3u","IPTV-org · Viajes","other","","Viajes","tv_travel"},
   {"https://iptv-org.github.io/iptv/categories/weather.m3u","IPTV-org · Clima","other","","Clima","tv_weather"},
   {"https://iptv-org.github.io/iptv/categories/cooking.m3u","IPTV-org · Cocina","other","","Cocina","tv_cooking"},
   {"https://iptv-org.github.io/iptv/categories/business.m3u","IPTV-org · Negocios","other","","Negocios","tv_business"},
   {"https://iptv-org.github.io/iptv/categories/lifestyle.m3u","IPTV-org · Estilo de vida","other","","Estilo de vida","tv_lifestyle"},
   {"https://iptv-org.github.io/iptv/categories/religious.m3u","IPTV-org · Religión","other","","Religión","tv_religious"},
   {"https://iptv-org.github.io/iptv/categories/music.m3u","IPTV-org · Música","other","","Música","tv_music"},
   {"https://iptv-org.github.io/iptv/categories/kids.m3u","IPTV-org · Infantil","other","","Infantil","tv_kids"},
   {"https://iptv-org.github.io/iptv/categories/animation.m3u","IPTV-org · Animación","other","","Animación","tv_animation"},
   {"https://iptv-org.github.io/iptv/categories/auto.m3u","IPTV-org · Automóviles","other","","Automóviles","tv_auto"},
   {"https://iptv-org.github.io/iptv/categories/classic.m3u","IPTV-org · Clásicos","other","","Clásicos","tv_classic"},
   {"https://iptv-org.github.io/iptv/categories/comedy.m3u","IPTV-org · Comedia","other","","Comedia","tv_comedy"},
   {"https://iptv-org.github.io/iptv/categories/family.m3u","IPTV-org · Familiar","other","","Familiar","tv_family"},
   {"https://iptv-org.github.io/iptv/categories/general.m3u","IPTV-org · General","other","","General","tv_general"},
   {"https://iptv-org.github.io/iptv/categories/interactive.m3u","IPTV-org · Interactivo","other","","Interactivo","tv_interactive"},
   {"https://iptv-org.github.io/iptv/categories/legislative.m3u","IPTV-org · Institucional","other","","Institucional","tv_legislative"},
   {"https://iptv-org.github.io/iptv/categories/outdoor.m3u","IPTV-org · Aire libre","other","","Aire libre","tv_outdoor"},
   {"https://iptv-org.github.io/iptv/categories/public.m3u","IPTV-org · Público","other","","Público","tv_public"},
   {"https://iptv-org.github.io/iptv/categories/relax.m3u","IPTV-org · Relax","other","","Relax","tv_relax"},
   {"https://iptv-org.github.io/iptv/categories/shop.m3u","IPTV-org · Tienda","other","","Tienda","tv_shop"},
   {"https://www.tdtchannels.com/lists/tv.m3u8","TDTChannels · TV M3U8","es","","","tv_tdt"},
   {"https://www.tdtchannels.com/lists/tv_mpd.m3u8","TDTChannels · TV M3U8 + MPD","es","","","tv_tdt_mpd"}
  };
  for(int feedIndex=0;feedIndex<feeds.length;feedIndex++){
   String[] feed=feeds[feedIndex];if(closing||Thread.currentThread().isInterrupted())break;
   String feedKey="open_live_feed_updated_"+feed[5];long feedLast=getPreferences(0).getLong(feedKey,0L);
   if(!forceCatalogRefresh&&feedLast>0&&now-feedLast<6L*60L*60L*1000L){completedFeedKeys.add(feedKey);continue;}
   final String target=feed[1]+" · Catálogo gratuito";
   try{
    int saved=streamPublicM3uToSqlite(feed[0],target,MAX_OPEN_LIVE_PER_FEED,12000,20000,(entry,index)->{
     String co=feed[3].isEmpty()?originCode(entry.id):feed[3];String group=feed[4].isEmpty()?groupName(entry.group):feed[4];
     if(group.equals("Otros")||group.equals("General"))group=groupName(entry.name);if(group.equals("Otros"))group="General";if(!feed[4].isEmpty())group=feed[4];
     String lang=co.equals("mx")?"es":feed[2];
     return new Channel(entry.name,entry.url,group,co,"live",lang,target,"");
    });
    if(saved>0)completedFeedKeys.add(feedKey);
   }catch(Exception ignored){allFeedsSucceeded=false;}
   updateCatalogPreparation(40+((feedIndex+1)*22/feeds.length),"Televisión gratuita","Revisando señales · "+(feedIndex+1)+" de "+feeds.length);
  }
  if(!completedFeedKeys.isEmpty()){android.content.SharedPreferences.Editor stamp=getPreferences(0).edit();for(String key:completedFeedKeys)stamp.putLong(key,System.currentTimeMillis());if(allFeedsSucceeded&&completedFeedKeys.size()==feeds.length)stamp.putLong("open_live_updated",System.currentTimeMillis()).putInt("open_live_schema",5);stamp.apply();}
 }
 boolean importLegacyCatalogJson(String raw,String preferenceKey,String targetSource,String defaultKind,int limit){
  if(raw==null||raw.isEmpty()||"1".equals(catalogDb().getSetting("legacy_import_"+preferenceKey,"0")))return true;
  final String token=java.util.UUID.randomUUID().toString();
  final String[] kinds={"live","movie","series"},stages={targetSource+"#stage:"+token+":live",targetSource+"#stage:"+token+":movie",targetSource+"#stage:"+token+":series"};
  ArrayList<Channel> liveBatch=new ArrayList<>(250),movieBatch=new ArrayList<>(200),seriesBatch=new ArrayList<>(200);
  int[] counts={0,0,0};boolean promoted=false;
  try(android.util.JsonReader reader=new android.util.JsonReader(new StringReader(raw))){
   reader.beginArray();int read=0;
   while(reader.hasNext()&&read<limit&&!closing){
    String name="",url="",category="",country="Otros",language="other",description=targetSource,subtitle="",state="",city="",poster="",kind=defaultKind;
    reader.beginObject();
    while(reader.hasNext()){
     String key=reader.nextName();if(reader.peek()==android.util.JsonToken.NULL){reader.nextNull();continue;}if(reader.peek()!=android.util.JsonToken.STRING){reader.skipValue();continue;}
     String value=reader.nextString();
     switch(key){
      case "name":case "title":name=value;break;case "url":case "stream_url":case "direct_source":url=value;break;
      case "category":case "genre":case "group":category=value;break;case "country":country=value;break;case "language":language=value;break;
      case "description":description=value;break;case "source":if(description.equals(targetSource))description=value;break;case "subtitle":subtitle=value;break;
      case "state":state=value;break;case "city":city=value;break;case "poster":case "stream_icon":case "cover_big":poster=value;break;case "kind":kind=value;break;
     }
    }
    reader.endObject();read++;
    if(name.trim().isEmpty()||!directMedia(url)||description.startsWith("SUPER LATINO"))continue;
    if(!kind.equals("live")&&!kind.equals("movie")&&!kind.equals("series"))continue;
    int index=kind.equals("live")?0:kind.equals("movie")?1:2,cap=index==0?70000:35000;
    if(counts[index]>=Math.min(cap,limit))continue;
    Channel item=new Channel(name.trim(),url,category,country,kind,language,description,subtitle,state,city,poster);
    ArrayList<Channel> batch=index==0?liveBatch:index==1?movieBatch:seriesBatch;batch.add(item);counts[index]++;
    int batchLimit=index==0?250:200;
    if(batch.size()>=batchLimit){if(!catalogDb().appendImportBatch(kind,"",stages[index],batch))throw new IOException("No se pudo migrar caché antigua");batch.clear();}
   }
   reader.endArray();
   if(!liveBatch.isEmpty()&&!catalogDb().appendImportBatch("live","",stages[0],liveBatch))throw new IOException("Error al guardar caché TV");
   if(!movieBatch.isEmpty()&&!catalogDb().appendImportBatch("movie","",stages[1],movieBatch))throw new IOException("Error al guardar caché de películas");
   if(!seriesBatch.isEmpty()&&!catalogDb().appendImportBatch("series","",stages[2],seriesBatch))throw new IOException("Error al guardar caché de series");
   liveBatch.clear();movieBatch.clear();seriesBatch.clear();
   if(counts[0]+counts[1]+counts[2]>0){promoted=catalogDb().finishCatalogImports("",kinds,stages,new String[]{targetSource,targetSource,targetSource});if(!promoted)throw new IOException("No se pudo verificar la migración de caché");}
   catalogDb().putSetting("legacy_import_"+preferenceKey,"1");return true;
  }catch(Exception error){if(!promoted)catalogDb().discardCatalogImport("",kinds,stages);return false;}
  finally{liveBatch.clear();movieBatch.clear();seriesBatch.clear();}
 }
 void readOpenLiveCache(){try{String raw=getPreferences(0).getString("open_live_catalog","[]");importLegacyCatalogJson(raw,"open_live_catalog","Legacy · TV pública","live",70000);}catch(Exception ignored){}}
 String playlistMeta(String line,String key){java.util.regex.Matcher x=java.util.regex.Pattern.compile("(?:^|\\s)"+java.util.regex.Pattern.quote(key)+"\\s*=\\s*\"([^\"]*)\"",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(line);return x.find()?x.group(1):"";}
 void loadOpenRadioCatalog(){
  long last=getPreferences(0).getLong("tdt_radio_updated",0L);if(!forceRadioCatalogRefresh&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return;
  ArrayList<Channel> found=new ArrayList<>();HashSet<String> seen=new HashSet<>();java.net.HttpURLConnection conn=null;
  try{conn=(java.net.HttpURLConnection)new java.net.URL("https://www.tdtchannels.com/lists/radio.m3u8").openConnection();activeRadioConnection=conn;conn.setConnectTimeout(8000);conn.setReadTimeout(12000);conn.setUseCaches(true);conn.setRequestProperty("User-Agent","MexicoTV/2.9.15");try(BufferedReader r=new BufferedReader(new InputStreamReader(conn.getInputStream(),"UTF-8"))){String line,title="";int count=0;while(!closing&&!Thread.currentThread().isInterrupted()&&(line=r.readLine())!=null&&count<500){line=line.trim();if(line.startsWith("#EXTINF:")){int comma=line.indexOf(',');title=comma>=0?line.substring(comma+1).trim():playlistMeta(line,"tvg-name");}else if(!title.isEmpty()&&(line.startsWith("https://")||line.startsWith("http://"))&&directAudio(line)){if(seen.add(canonicalChannelUrl(line))){found.add(new Channel(title,line,"Radio","mx","radio","es","TDTChannels · Radio gratuita",""));count++;}title="";}}}
  }catch(Exception ignored){}finally{if(conn!=null)conn.disconnect();if(activeRadioConnection==conn)activeRadioConnection=null;}
  if(found.isEmpty())return;runOnUiThread(()->{if(closing||destroyed)return;LinkedHashMap<String,Channel> merged=new LinkedHashMap<>();for(Channel x:radioChannels)merged.putIfAbsent(canonicalChannelUrl(x.url),x);for(Channel x:found)merged.putIfAbsent(canonicalChannelUrl(x.url),x);radioChannels.clear();radioChannels.addAll(merged.values());try{org.json.JSONArray a=new org.json.JSONArray();for(Channel x:found){org.json.JSONObject o=new org.json.JSONObject();o.put("name",x.name);o.put("url",x.url);o.put("category",x.category);o.put("country",x.country);o.put("language",x.language);o.put("description",x.description);a.put(o);}getPreferences(0).edit().putString("tdt_radio_catalog",a.toString()).putLong("tdt_radio_updated",System.currentTimeMillis()).apply();}catch(Exception ignored){}if(section.equals("Radio")||section.equals("Favoritos")){refreshCategories();render();}refreshHome();});
 }
 void readRadioCache(){
  try{
   org.json.JSONArray a=new org.json.JSONArray(getPreferences(0).getString("tdt_radio_catalog","[]"));
   HashSet<String> seen=new HashSet<>();for(Channel x:radioChannels)seen.add(canonicalChannelUrl(x.url));
   for(int i=0;i<a.length()&&i<5000;i++){
    org.json.JSONObject o=a.getJSONObject(i);String n=o.optString("name"),u=o.optString("url");
    String group=o.optString("category","Radio"),co=o.optString("country","mx"),lang=o.optString("language","es"),description=o.optString("description","TDTChannels · Radio gratuita");
    if(!n.isEmpty()&&(directAudio(u)||famelackAudioUrl(u))&&seen.add(canonicalChannelUrl(u)))radioChannels.add(new Channel(n,u,group,co,"radio",lang,description,"",o.optString("city","")));
   }
  }catch(Exception ignored){}
 }
 void readFamelackRadioCache(){
  try{
   org.json.JSONArray a=new org.json.JSONArray(getPreferences(0).getString("famelack_radio_catalog","[]"));
   HashSet<String> seen=new HashSet<>();for(Channel x:radioChannels)seen.add(canonicalChannelUrl(x.url));
   for(int i=0;i<a.length()&&i<12000;i++){
    org.json.JSONObject o=a.getJSONObject(i);String n=o.optString("name"),u=o.optString("url");
    if(!n.isEmpty()&&famelackAudioUrl(u)&&seen.add(canonicalChannelUrl(u)))radioChannels.add(new Channel(n,u,o.optString("category","General"),o.optString("country","mx"),"radio",o.optString("language","other"),o.optString("description","Famelack · fuente pública verificada"),"",o.optString("city","")));
   }
  }catch(Exception ignored){}
 }
 void readMexicoRadioCache(){
  try{
   org.json.JSONArray a=new org.json.JSONArray(getPreferences(0).getString("mexico_radio_catalog","[]"));
   HashMap<String,Integer> positions=new HashMap<>();for(int i=0;i<radioChannels.size();i++)positions.put(canonicalChannelUrl(radioChannels.get(i).url),i);
   for(int i=0;i<a.length()&&i<6000;i++){
    org.json.JSONObject o=a.getJSONObject(i);String n=o.optString("name"),u=o.optString("url"),g=o.optString("category","Música Variada"),co=o.optString("country","Otros"),lang=o.optString("language","es"),state=o.optString("state",""),city=o.optString("city","");
    if(n.isEmpty()||!u.startsWith("http"))continue;String key=canonicalChannelUrl(u);Integer at=positions.get(key);Channel item=new Channel(n,u,g,co,"radio",lang,"México TV · Catálogo gratuito de radio verificado","",state,city,"");
    if(at==null){positions.put(key,radioChannels.size());radioChannels.add(item);}else if((radioChannels.get(at).state.isEmpty()&&!state.isEmpty())||(radioChannels.get(at).city.isEmpty()&&!city.isEmpty()))radioChannels.set(at,item);
   }
  }catch(Exception ignored){}
 }
 void loadMexicoRadioCatalog(){
  long last=getPreferences(0).getLong("mexico_radio_updated",0L);boolean stateSchema=getPreferences(0).getBoolean("mexico_radio_state_schema",false);int radioCatalogSchema=getPreferences(0).getInt("mexico_radio_catalog_schema",0);
  if(!forceRadioCatalogRefresh&&stateSchema&&radioCatalogSchema>=2&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return;
  final String target="México · Radio nacional verificada",stage=target+"#stage:"+java.util.UUID.randomUUID();
  ArrayList<Channel> batch=new ArrayList<>(250);java.net.HttpURLConnection conn=null;boolean promoted=false;int saved=0;
  try{
   String source="https://raw.githubusercontent.com/marceya/tvmexico/work/4.0.11-catalog-recovery/radio-mexico.m3u";
   conn=(java.net.HttpURLConnection)new java.net.URL(source).openConnection();activeRadioConnection=conn;conn.setConnectTimeout(10000);conn.setReadTimeout(18000);conn.setUseCaches(false);conn.setRequestProperty("User-Agent","MexicoTV-Premium/4.0");
   if(conn.getResponseCode()<200||conn.getResponseCode()>=300)throw new IOException("HTTP "+conn.getResponseCode());
   try(BufferedReader r=new BufferedReader(new InputStreamReader(conn.getInputStream(),"UTF-8"),32768)){
    String line,title="",group="",countryName="",stateName="",cityName="";boolean valid=false;long chars=0;
    while(!closing&&!Thread.currentThread().isInterrupted()&&(line=r.readLine())!=null&&saved<6000){
     chars+=line.length();if(line.length()>1024*1024||chars>12L*1024L*1024L)throw new IOException("Radio M3U excede límites seguros");
     line=line.trim();if(line.equalsIgnoreCase("#EXTM3U")){valid=true;continue;}
     if(line.startsWith("#EXTINF:")){valid=true;int comma=line.lastIndexOf(',');title=comma>=0?line.substring(comma+1).trim():playlistMeta(line,"tvg-name");group=playlistMeta(line,"group-title");countryName=playlistMeta(line,"tvg-country");stateName=playlistMeta(line,"tvg-state");cityName=playlistMeta(line,"tvg-city");}
     else if(!title.isEmpty()&&(line.startsWith("https://")||line.startsWith("http://"))){
      android.net.Uri uri=android.net.Uri.parse(line);
      if(uri.getHost()!=null&&uri.getUserInfo()==null){
       String[] groupParts=group.split("\\|",-1);String genre=groupParts.length>0?groupParts[0].trim():group.trim();if(genre.isEmpty())genre="Música Variada";
       String state=stateName,city=cityName;
       // group-title uses: género | país | ciudad[, estado], or género | país | estado | ciudad.
       if(groupParts.length>=4){if(state.trim().isEmpty())state=groupParts[2].trim();if(city.trim().isEmpty())city=groupParts[3].trim();}
       else if(groupParts.length>=3&&city.trim().isEmpty())city=groupParts[2].trim();
       if(state.trim().isEmpty()&&!city.trim().isEmpty()){String[] loc=city.split("\\s*,\\s*");if(loc.length>1){state=loc[loc.length-1].trim();city=String.join(", ",Arrays.copyOf(loc,loc.length-1));}}
       String code=radioCountryCode(countryName);if(countryName.trim().isEmpty()&&genre.equals("Regional Mexicano"))code="mx";
       if(code.equals("mx")){
        if(state.trim().isEmpty()&&!city.trim().isEmpty())state=inferMexicanState(city);
        if(!state.trim().isEmpty())state=canonicalMexicanState(state);
        if(isMexicanStateName(city)){if(state.trim().isEmpty())state=canonicalMexicanState(city);city=normalizeSearchText(city).equals("mexico city")||normalizeSearchText(city).equals("distrito federal")||normalizeSearchText(city).equals("cdmx")||normalizeSearchText(city).equals("ciudad de mexico")?"Ciudad de México":"Ubicación no especificada";}else if(normalizeSearchText(city).equals("mexico"))city="Ubicación no especificada";
        if(city.trim().isEmpty())city="Ubicación no especificada";
       }
       String lang=(code.equals("mx")||genre.equals("Cumbia")||genre.equals("Regional Mexicano"))?"es":"other";
       batch.add(new Channel(title,line,genre,code,"radio",lang,"México TV · Catálogo gratuito de radio verificado","",state,city,""));saved++;
       if(batch.size()==250){if(!catalogDb().appendImportBatch("radio","",stage,batch))throw new IOException("No se pudo guardar el bloque de radio");batch.clear();}
      }
      title="";group="";countryName="";stateName="";cityName="";
     }
    }
    if(!valid)throw new IOException("La lista de radio no es válida");
   }
   if(!batch.isEmpty()&&!catalogDb().appendImportBatch("radio","",stage,batch))throw new IOException("No se pudo guardar el último bloque de radio");
   if(saved==0)throw new IOException("La fuente no contiene estaciones válidas");
   promoted=catalogDb().finishCatalogImports("",new String[]{"radio"},new String[]{stage},new String[]{target});
   if(!promoted)throw new IOException("No se pudo activar la radio verificada");
   getPreferences(0).edit().remove("mexico_radio_catalog").putLong("mexico_radio_updated",System.currentTimeMillis()).putBoolean("mexico_radio_state_schema",true).putInt("mexico_radio_catalog_schema",2).apply();
   updateCatalogPreparation(89,"Radio",saved+" estaciones disponibles");
   runOnUiThread(()->{if(closing||destroyed)return;refreshCategories();render();refreshHome();});
  }catch(Exception ignored){if(!promoted)catalogDb().discardCatalogImport("",new String[]{"radio"},new String[]{stage});}
  finally{batch.clear();if(conn!=null)conn.disconnect();if(activeRadioConnection==conn)activeRadioConnection=null;}
 }
 String inferMexicanState(String city){
  if(city==null||city.trim().isEmpty())return "";
  String value=normalizeSearchText(city);
  int comma=value.lastIndexOf(',');
  if(comma>=0){String suffix=value.substring(comma+1).trim();if(isMexicanStateName(suffix))return canonicalMexicanState(suffix);}
  String[][] map={
   {"aguascalientes","Aguascalientes"},{"calvillo","Aguascalientes"},
   {"mexico city","Ciudad de México"},{"ciudad de mexico","Ciudad de México"},{"distrito federal","Ciudad de México"},{"cdmx","Ciudad de México"},
   {"mexicali","Baja California"},{"tijuana","Baja California"},{"ensenada","Baja California"},{"san quintin","Baja California"},{"la paz","Baja California Sur"},{"los cabos","Baja California Sur"},
   {"campeche","Campeche"},{"ciudad del carmen","Campeche"},
   {"tuxtla gutierrez","Chiapas"},{"tapachula","Chiapas"},{"comitan","Chiapas"},{"san cristobal de las casas","Chiapas"},{"cintalapa","Chiapas"},
   {"chihuahua","Chihuahua"},{"ciudad juarez","Chihuahua"},{"delicias","Chihuahua"},{"parral","Chihuahua"},{"nuevo casas grandes","Chihuahua"},
   {"saltillo","Coahuila"},{"torreon","Coahuila"},{"monclova","Coahuila"},{"piedras negras","Coahuila"},{"ciudad acuna","Coahuila"},
   {"colima","Colima"},{"manzanillo","Colima"},
   {"durango","Durango"},
   {"toluca","Estado de México"},{"naucalpan","Estado de México"},{"chalco","Estado de México"},{"coacalco","Estado de México"},{"atlacomulco","Estado de México"},{"amatepec","Estado de México"},
   {"leon","Guanajuato"},{"irapuato","Guanajuato"},{"celaya","Guanajuato"},{"acambaro","Guanajuato"},{"dolores hidalgo","Guanajuato"},
   {"acapulco","Guerrero"},{"chilpancingo","Guerrero"},{"ciudad altamirano","Guerrero"},{"zihuatanejo","Guerrero"},
   {"pachuca","Hidalgo"},{"huauchinango","Puebla"},
   {"guadalajara","Jalisco"},{"puerto vallarta","Jalisco"},{"ciudad guzman","Jalisco"},{"sayula","Jalisco"},{"arandas","Jalisco"},{"ameca","Jalisco"},{"autlan","Jalisco"},{"jamay","Jalisco"},
   {"morelia","Michoacán"},{"uruapan","Michoacán"},{"apatzingan","Michoacán"},{"tacambaro","Michoacán"},{"la piedad","Michoacán"},{"zamora","Michoacán"},{"zitacuaro","Michoacán"},
   {"cuernavaca","Morelos"},{"cuautla","Morelos"},{"jojutla","Morelos"},
   {"tepic","Nayarit"},
   {"monterrey","Nuevo León"},{"nuevo leon","Nuevo León"},
   {"oaxaca","Oaxaca"},{"salina cruz","Oaxaca"},{"huajuapan de leon","Oaxaca"},{"puerto angel","Oaxaca"},
   {"puebla","Puebla"},{"atlixco","Puebla"},{"izucar de matamoros","Puebla"},{"tehuacan","Puebla"},
   {"queretaro","Querétaro"},{"san juan del rio","Querétaro"},{"tequisquiapan","Querétaro"},
   {"cancun","Quintana Roo"},{"chetumal","Quintana Roo"},
   {"san luis potosi","San Luis Potosí"},{"ciudad valles","San Luis Potosí"},{"rio verde","San Luis Potosí"},
   {"culiacan","Sinaloa"},{"mazatlan","Sinaloa"},{"los mochis","Sinaloa"},{"guamuchil","Sinaloa"},{"guaymas","Sonora"},{"hermosillo","Sonora"},{"nogales","Sonora"},{"agua prieta","Sonora"},{"cananea","Sonora"},
   {"villahermosa","Tabasco"},{"tampico","Tamaulipas"},{"reynosa","Tamaulipas"},{"matamoros","Tamaulipas"},{"nuevo laredo","Tamaulipas"},{"ciudad victoria","Tamaulipas"},
   {"tlaxcala","Tlaxcala"},{"calpulalpan","Tlaxcala"},
   {"veracruz","Veracruz"},{"xalapa","Veracruz"},{"coatzacoalcos","Veracruz"},{"cordoba","Veracruz"},{"poza rica","Veracruz"},{"tuxpan","Veracruz"},{"boca del rio","Veracruz"},{"san andres tuxtla","Veracruz"},{"ac ayucan","Veracruz"},{"tantoyuca","Veracruz"},
   {"merida","Yucatán"},{"valladolid","Yucatán"},{"temax","Yucatán"},
   {"zacatecas","Zacatecas"},{"fresnillo","Zacatecas"}
  };
  for(String[] item:map)if(value.equals(item[0]))return item[1];
  return "";
 }
 boolean isMexicanStateName(String value){
  String v=normalizeSearchText(value);
  for(String s:new String[]{"Aguascalientes","Baja California","Baja California Sur","Campeche","Chiapas","Chihuahua","Coahuila","Colima","Durango","Guanajuato","Guerrero","Hidalgo","Jalisco","Estado de México","Michoacán","Morelos","Nayarit","Nuevo León","Oaxaca","Puebla","Querétaro","Quintana Roo","San Luis Potosí","Sinaloa","Sonora","Tabasco","Tamaulipas","Tlaxcala","Veracruz","Yucatán","Zacatecas","Ciudad de México"})if(v.equals(normalizeSearchText(s)))return true;
  if(Arrays.asList("mexico city","distrito federal","cdmx","yucatan","queretaro","s l p","veracruz de ignacio de la llave","michoacan de ocampo").contains(v))return true;
  return false;
 }
 String canonicalMexicanState(String value){
  String v=normalizeSearchText(value);
  for(String s:new String[]{"Aguascalientes","Baja California","Baja California Sur","Campeche","Chiapas","Chihuahua","Coahuila","Colima","Durango","Guanajuato","Guerrero","Hidalgo","Jalisco","Estado de México","Michoacán","Morelos","Nayarit","Nuevo León","Oaxaca","Puebla","Querétaro","Quintana Roo","San Luis Potosí","Sinaloa","Sonora","Tabasco","Tamaulipas","Tlaxcala","Veracruz","Yucatán","Zacatecas","Ciudad de México"})if(v.equals(normalizeSearchText(s)))return s;
  if(v.equals("mexico city")||v.equals("distrito federal")||v.equals("cdmx"))return "Ciudad de México";
  if(v.equals("yucatan"))return "Yucatán";if(v.equals("queretaro"))return "Querétaro";if(v.equals("s l p"))return "San Luis Potosí";if(v.equals("veracruz de ignacio de la llave"))return "Veracruz";if(v.equals("michoacan de ocampo"))return "Michoacán";
  return value.trim();
 }
 static final String XTREAM_FREE_M3U="http://superxlatino.com:8880/get.php?username=NJY6473&password=4gusfBUZnXcG&type=m3u_plus";
 static final int MAX_SUPER_LATINO_ENTRIES=16000,MAX_SUPER_LATINO_LIVE=10000,MAX_SUPER_LATINO_VOD=6000;
 void loadXtreamFreeCatalog(){
  final boolean tvEnabled=freeSourceEnabled("super_latino_tv"),moviesEnabled=freeSourceEnabled("super_latino_movies"),seriesEnabled=freeSourceEnabled("super_latino_series");
  if(!tvEnabled&&!moviesEnabled&&!seriesEnabled)return;
  long last=getPreferences(0).getLong("xtream_free_catalog_updated",0L);
  if(!forceCatalogRefresh&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return;
  final String token=java.util.UUID.randomUUID().toString();
  final String target="SUPER LATINO · Catálogo gratuito";
  final String[] kinds={"live","movie","series"};
  final String[] stages={target+"#stage:"+token+":tv",target+"#stage:"+token+":movies",target+"#stage:"+token+":series"};
  final ArrayList<Channel> tvBatch=new ArrayList<>(250),movieBatch=new ArrayList<>(250),seriesBatch=new ArrayList<>(250);
  final int[] counts={0,0,0};final boolean[] failed={false};
  try(PrivateHttp.Stream response=PrivateHttp.open(XTREAM_FREE_M3U,PrivateHttp.CATALOG_MAX,"audio/x-mpegurl,application/x-mpegURL,*/*")){
   int parsed=M3uReader.read(response.input,response.finalUrl,"SUPER LATINO",MAX_SUPER_LATINO_ENTRIES,(name,group,url,hls,logo)->{
    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    if(!directMedia(url))return;
    String g=group==null?"":group.trim(),lower=g.toLowerCase(Locale.ROOT),path=android.net.Uri.parse(url).getPath();
    String lowerPath=path==null?"":path.toLowerCase(Locale.ROOT);
    boolean isSeries=lower.contains("series")||lower.contains("serie")||lower.contains("episod")||lower.contains("temporada")||lowerPath.contains("/series/");
    boolean isMovie=!isSeries&&(lower.contains("movie")||lower.contains("pel")||lower.contains("cine")||lower.contains("film")||lowerPath.contains("/movie/")||lowerPath.matches(".*\\.(mp4|mkv|webm|mov|avi|m4v)$"));
    String kind=isSeries?"series":isMovie?"movie":"live";
    if((kind.equals("live")&&!tvEnabled)||(kind.equals("movie")&&!moviesEnabled)||(kind.equals("series")&&!seriesEnabled))return;
    int index=kind.equals("live")?0:kind.equals("movie")?1:2;
    int cap=kind.equals("live")?MAX_SUPER_LATINO_LIVE:MAX_SUPER_LATINO_VOD;
    if(counts[index]>=cap)return;
    String groupName=g.replaceAll("\\s+"," ").trim();
    String fallback=kind.equals("series")?"Series":kind.equals("movie")?"Películas":"Canales";
    if(groupName.isEmpty()||groupName.equalsIgnoreCase("general")||groupName.equalsIgnoreCase("otros"))groupName=fallback;
    String label=name==null||name.trim().isEmpty()?fallbackStreamName(url,counts[0]+counts[1]+counts[2]+1):name.trim();
    String category="SUPER LATINO / "+groupName;
    String poster=M3uReader.resolve(response.finalUrl,logo);
    String co=inferPlaylistCountry(g,label,"");
    String lang=inferPlaylistLanguage("SUPER LATINO "+g,label,"",co);if("other".equals(lang))lang="es";
    Channel item=new Channel(label,url,category,co,kind,lang,"SUPER LATINO · Catálogo gratuito","","","",poster);
    ArrayList<Channel> batch=index==0?tvBatch:index==1?movieBatch:seriesBatch;
    batch.add(item);counts[index]++;
    if(batch.size()>=250){
      if(!catalogDb().appendImportBatch(kind,"",stages[index],batch))throw new IOException("No se pudo guardar un lote de "+kind+" en SQLite");
      batch.clear();
    }
   });
   if(parsed>=MAX_SUPER_LATINO_ENTRIES)throw new IOException("La fuente superó el límite seguro; se conserva el catálogo anterior");
   if(!tvBatch.isEmpty()&&!catalogDb().appendImportBatch("live","",stages[0],tvBatch))throw new IOException("No se pudo guardar TV");
   if(!movieBatch.isEmpty()&&!catalogDb().appendImportBatch("movie","",stages[1],movieBatch))throw new IOException("No se pudo guardar películas");
   if(!seriesBatch.isEmpty()&&!catalogDb().appendImportBatch("series","",stages[2],seriesBatch))throw new IOException("No se pudo guardar series");
   if(!catalogDb().finishCatalogImports("",kinds,stages,new String[]{target,target,target}))throw new IOException("No se pudo confirmar la importación completa");
  }catch(Exception error){
   try{catalogDb().discardCatalogImport("",kinds,stages);}catch(RuntimeException ignored){}
   runOnUiThread(()->{if(!closing&&!destroyed)updateInfo.setText("Super Latino: importación incompleta; se conservó el catálogo anterior.");});
   return;
  }
  runOnUiThread(()->{
   if(closing||destroyed)return;
   // SQLite es la fuente completa; la interfaz conserva solo sus ventanas paginadas.
   openLiveChannels.removeIf(c->c!=null&&"SUPER LATINO · Catálogo gratuito".equals(c.description));
   vod.removeIf(c->c!=null&&"SUPER LATINO · Catálogo gratuito".equals(c.description));
   ArrayList<Channel> livePreview=catalogDb().readKind("live",1000);
   ArrayList<Channel> moviePreview=catalogDb().readKind("movie",500);
   ArrayList<Channel> seriesPreview=catalogDb().readKind("series",500);
   for(Channel c:livePreview)if("SUPER LATINO · Catálogo gratuito".equals(c.description)&&freeSourceEnabled("super_latino_tv"))openLiveChannels.add(c);
   for(Channel c:moviePreview)if("SUPER LATINO · Catálogo gratuito".equals(c.description)&&freeSourceEnabled("super_latino_movies"))vod.add(c);
   for(Channel c:seriesPreview)if("SUPER LATINO · Catálogo gratuito".equals(c.description)&&freeSourceEnabled("super_latino_series"))vod.add(c);
   getPreferences(0).edit().putLong("xtream_free_catalog_updated",System.currentTimeMillis()).apply();
   updateInfo.setText("Contenido complementario · TV "+counts[0]+" · Películas "+counts[1]+" · Series "+counts[2]);
   if(section.equals("TV en vivo")||section.equals("Películas")||section.equals("Series")){refreshCategories();render();}
   refreshHome();
  });
 }
 void publishXtreamFreeBatch(List<Channel> live,List<Channel> vodItems){
  if(closing||destroyed)return;
  // La fuente M3U ya llega deduplicada; la consulta SQL agrupa por URL entre fuentes.
  // Evita construir dos HashSet gigantes adicionales en memoria en cada carga.
  for(Channel x:live)if(openLiveChannels.size()<MAX_OPEN_LIVE_TOTAL)openLiveChannels.add(x);
  for(Channel x:vodItems)if(vod.size()<MAX_OPEN_VOD_TOTAL+5000)vod.add(x);
  if(section.equals("TV en vivo")||section.equals("Películas")||section.equals("Series")){refreshCategories();render();}
  refreshHome();
 }
 void readXtreamFreeCatalogCache(){
  try{String raw=getPreferences(0).getString("xtream_free_live_catalog","[]");importLegacyCatalogJson(raw,"xtream_free_live_catalog","Legacy · Xtream gratuito TV","live",70000);}catch(Exception ignored){}
  try{String raw=getPreferences(0).getString("xtream_free_vod_catalog","[]");importLegacyCatalogJson(raw,"xtream_free_vod_catalog","Legacy · Xtream gratuito VOD","auto",35000);}catch(Exception ignored){}
 }
 void loadCuautlaRadio(){
  final Channel station=new Channel("Radio Cuautla Web","https://stream9.mexiserver.com/8332/stream","Radio","mx","radio","es","México TV · Catálogo gratuito de radio verificado","","Morelos","Cuautla","");
  runOnUiThread(()->{
   if(closing||destroyed)return;
   for(Channel c:radioChannels)if(canonicalChannelUrl(c.url).equals(canonicalChannelUrl(station.url)))return;
   radioChannels.add(station);
   try{org.json.JSONArray a=new org.json.JSONArray();org.json.JSONObject o=new org.json.JSONObject();o.put("name",station.name);o.put("url",station.url);o.put("category",station.category);o.put("country",station.country);o.put("language",station.language);o.put("state",station.state);o.put("city",station.city);o.put("description",station.description);a.put(o);getPreferences(0).edit().putString("cuautla_radio_catalog",a.toString()).apply();}catch(Exception ignored){}
   if(section.equals("Radio")||section.equals("Favoritos")){refreshCategories();render();}refreshHome();
  });
 }
 void readCuautlaRadioCache(){
  try{org.json.JSONArray a=new org.json.JSONArray(getPreferences(0).getString("cuautla_radio_catalog","[]"));for(int i=0;i<a.length();i++){org.json.JSONObject o=a.getJSONObject(i);String u=o.optString("url");boolean exists=false;for(Channel x:radioChannels)if(canonicalChannelUrl(x.url).equals(canonicalChannelUrl(u))){exists=true;break;}if(!exists)radioChannels.add(new Channel(o.optString("name","Radio Cuautla Web"),u,o.optString("category","Radio"),o.optString("country","mx"),"radio",o.optString("language","es"),o.optString("description","México TV · Catálogo gratuito de radio verificado"),"",o.optString("state","Morelos"),o.optString("city","Cuautla"),""));}}catch(Exception ignored){}
 }

 void loadOpenVodCatalog(){
  long now=System.currentTimeMillis();ArrayList<String> completedFeedKeys=new ArrayList<>();boolean allFeedsSucceeded=true;int feedIndex=0;
  for(String spec:OPEN_VOD_FEEDS){
   if(closing||Thread.currentThread().isInterrupted())break;
   String[] parts=spec.split("\\|",4);if(parts.length!=4)continue;
   String url=parts[0],forced=parts[1],source=parts[2],feedKey="open_vod_feed_updated_"+parts[3];
   long feedLast=getPreferences(0).getLong(feedKey,0L);if(!forceCatalogRefresh&&feedLast>0&&now-feedLast<6L*60L*60L*1000L){feedIndex++;continue;}
   String token=java.util.UUID.randomUUID().toString();
   String movieTarget=source+" · VOD gratuito",seriesTarget=source+" · VOD gratuito";
   String movieStage=movieTarget+"#stage:"+token+":movie",seriesStage=seriesTarget+"#stage:"+token+":series";
   ArrayList<Channel> movieBatch=new ArrayList<>(200),seriesBatch=new ArrayList<>(200);
   int[] counts={0,0};java.net.HttpURLConnection connection=null;boolean promoted=false;
   try{
    connection=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();activeConnection=connection;
    connection.setConnectTimeout(12000);connection.setReadTimeout(20000);connection.setUseCaches(false);connection.setRequestProperty("User-Agent","MexicoTV/4.0.9");
    if(connection.getResponseCode()<200||connection.getResponseCode()>=300)throw new IOException("HTTP "+connection.getResponseCode());
    try(BufferedReader reader=new BufferedReader(new InputStreamReader(connection.getInputStream(),"UTF-8"),32768)){
     String line,title="",group="",kind=forced,language="other",poster="";boolean validHeader=false;long chars=0;int total=0;
     while(!closing&&!Thread.currentThread().isInterrupted()&&(line=reader.readLine())!=null){
      chars+=line.length();if(line.length()>16384||chars>32L*1024L*1024L)throw new IOException("Lista VOD excede límites seguros");
      line=line.trim();if(line.startsWith("\uFEFF"))line=line.substring(1).trim();
      if(line.equalsIgnoreCase("#EXTM3U")){validHeader=true;continue;}
      if(line.startsWith("#EXTINF:")){
       validHeader=true;title=M3uReader.title(line);if(title.isEmpty())title=M3uReader.attr(line,M3uReader.NAME);
       String explicit=M3uReader.attr(line,M3uReader.TYPE).toLowerCase(Locale.ROOT);group=M3uReader.attr(line,M3uReader.GROUP);poster=M3uReader.attr(line,M3uReader.LOGO);
       String groupKey=group.toLowerCase(Locale.ROOT);
       kind=explicit.equals("movie")||explicit.equals("series")?explicit:groupKey.contains("series")||groupKey.contains("serie")||groupKey.contains("episod")||groupKey.contains("temporada")?"series":groupKey.contains("movie")||groupKey.contains("pel")||groupKey.contains("cine")||groupKey.contains("film")?"movie":forced;
       String lang=M3uReader.attr(line,M3uReader.LANGUAGE).toLowerCase(Locale.ROOT);language=lang.contains("spanish")||lang.equals("es")||lang.contains("español")?"es":"other";
      }else if(line.regionMatches(true,0,"https://",0,8)||line.regionMatches(true,0,"http://",0,7)){
       if(title.isEmpty())title=fallbackStreamName(line,total+1);
       if((kind.equals("movie")||kind.equals("series"))&&directMedia(line)&&!group.toLowerCase(Locale.ROOT).matches(".*(adult|xxx|porn).*")){
        String clean=group.replaceFirst("(?i)^(movies?|series)\\s*:\\s*","").trim();String category=groupName(clean);if(category.equals("Otros"))category=kind.equals("series")?"Series":"Cine";
        String artwork=M3uReader.resolve(connection.getURL().toString(),poster);
        Channel item=new Channel(title,line,category,"Otros",kind,language,source+" · VOD gratuito","","","",artwork);
        ArrayList<Channel> batch=kind.equals("series")?seriesBatch:movieBatch;int index=kind.equals("series")?1:0;
        if(counts[index]>=MAX_OPEN_VOD_TOTAL||total>=MAX_OPEN_VOD_PER_FEED)throw new IOException("La fuente VOD supera los límites seguros; se conserva la versión anterior");
        batch.add(item);counts[index]++;total++;
         if(batch.size()==200){String stage=kind.equals("series")?seriesStage:movieStage;if(!catalogDb().appendImportBatch(kind,"",stage,batch))throw new IOException("No se pudo guardar bloque VOD en SQLite");batch.clear();}
        }
       }
       title="";poster="";
      }
     if(!validHeader)throw new IOException("La fuente VOD no devolvió una lista válida");
    if(closing||Thread.currentThread().isInterrupted())throw new java.io.InterruptedIOException("Importación cancelada");
    }
    if(!movieBatch.isEmpty()&&!catalogDb().appendImportBatch("movie","",movieStage,movieBatch))throw new IOException("Error al guardar películas");
    if(!seriesBatch.isEmpty()&&!catalogDb().appendImportBatch("series","",seriesStage,seriesBatch))throw new IOException("Error al guardar series");
    movieBatch.clear();seriesBatch.clear();
    if(counts[0]+counts[1]==0)throw new IOException("La fuente VOD no contiene registros válidos");
    promoted=catalogDb().finishCatalogImports("",new String[]{"movie","series"},new String[]{movieStage,seriesStage},new String[]{movieTarget,seriesTarget});
    if(!promoted)throw new IOException("No se pudo activar el catálogo VOD");
    completedFeedKeys.add(feedKey);
   }catch(Exception error){allFeedsSucceeded=false;android.util.Log.w("MexicoTV.Catalog","VOD feed "+feedIndex+" failed: "+PrivateHttp.safeError(error));if(!promoted)catalogDb().discardCatalogImport("",new String[]{"movie","series"},new String[]{movieStage,seriesStage});}
   finally{movieBatch.clear();seriesBatch.clear();if(connection!=null)connection.disconnect();if(activeConnection==connection)activeConnection=null;}
   feedIndex++;updateCatalogPreparation(76+(int)(12.0*feedIndex/Math.max(1,OPEN_VOD_FEEDS.length)),"Películas y series","Preparando contenido · "+feedIndex+" de "+OPEN_VOD_FEEDS.length);
  }
  if(!completedFeedKeys.isEmpty()){android.content.SharedPreferences.Editor stamp=getPreferences(0).edit();for(String key:completedFeedKeys)stamp.putLong(key,System.currentTimeMillis());if(allFeedsSucceeded&&completedFeedKeys.size()==OPEN_VOD_FEEDS.length)stamp.putLong("open_vod_updated",System.currentTimeMillis());stamp.apply();}
 }
 void readOpenVodCache(){try{String raw=getPreferences(0).getString("open_vod_catalog","[]");importLegacyCatalogJson(raw,"open_vod_catalog","Legacy · VOD público","auto",35000);}catch(Exception ignored){}}
 void readFreeTvCache(){try{String raw=getPreferences(0).getString("free_tv_mx","[]");importLegacyCatalogJson(raw,"free_tv_mx","Legacy · Free-TV México","live",12000);}catch(Exception ignored){}}
 void readBbCanalesCache(){try{String raw=getPreferences(0).getString("bb_canales_catalog","[]");importLegacyCatalogJson(raw,"bb_canales_catalog","Legacy · CuautlaWeb","live",70000);}catch(Exception ignored){}}
 void loadBbCanales(){
  long last=getPreferences(0).getLong("cuautlaweb_catalog_updated",0L);int schema=getPreferences(0).getInt("cuautlaweb_schema",0);
  if(!forceCatalogRefresh&&schema>=3&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return;
  try{
   String target="CuautlaWeb · Catálogo gratuito";
   int saved=streamPublicM3uToSqlite(BB_CANALES_M3U,target,70000,12000,30000,(e,index)->{
    if(!directMedia(e.url))return null;
    String group=groupName(e.group);if(group.equals("Otros")||group.equals("General")){String fromName=groupName(e.name);group=fromName.equals("Otros")?"General":fromName;}
    String name=e.name.trim();if(name.isEmpty())return null;
    return new Channel(name,e.url,group,"mx","live","es",target,"");
   });
   if(saved>0){getPreferences(0).edit().putLong("cuautlaweb_catalog_updated",System.currentTimeMillis()).putInt("cuautlaweb_schema",3).apply();
    updateCatalogPreparation(34,"Canales adicionales",saved+" señales disponibles");
    runOnUiThread(()->{if(!closing&&!destroyed){refreshCategories();render();refreshHome();}});
   }
  }catch(Exception ignored){/* No se borra la última versión válida. */}
 }
int streamBundledLiveAssetToSqlite(String assetName,String targetSource,String defaultCountry)throws Exception{
  final String token=java.util.UUID.randomUUID().toString(),stage=targetSource+"#stage:"+token;
  ArrayList<Channel> batch=new ArrayList<>(200);int accepted=0;boolean promoted=false;
  try(BufferedReader reader=new BufferedReader(new InputStreamReader(getAssets().open(assetName),"UTF-8"),16384)){
   String line,name="",group="",country=defaultCountry;long chars=0;
   while(!closing&&!Thread.currentThread().isInterrupted()&&(line=reader.readLine())!=null){
    chars+=line.length();if(line.length()>16384||chars>8L*1024L*1024L)throw new IOException("Lista local excede límites seguros");
    line=line.trim();if(line.startsWith("\uFEFF"))line=line.substring(1).trim();
    if(line.regionMatches(true,0,"#EXTINF:",0,8)){name=M3uReader.title(line).trim();group=attribute(line,"group-title");country=attribute(line,"tvg-country");if(country.isEmpty())country=defaultCountry;}
    else if((line.startsWith("http://")||line.startsWith("https://"))&&!name.isEmpty()&&directMedia(line)){
     String code=Arrays.asList(countryCodes).contains(country.toLowerCase(Locale.ROOT))?country.toLowerCase(Locale.ROOT):defaultCountry;
     String category=group.isEmpty()?groupName(name):groupName(group);if(category.equals("Otros"))category="General";
     batch.add(new Channel(name,line,category,code,"live",inferPlaylistLanguage(group,name,"",code),targetSource,""));accepted++;name="";
     if(batch.size()==200){if(!catalogDb().appendImportBatch("live","",stage,batch))throw new IOException("No se pudo guardar el lote local");batch.clear();}
    }
   }
   if(!batch.isEmpty()){if(!catalogDb().appendImportBatch("live","",stage,batch))throw new IOException("No se pudo guardar el último lote local");batch.clear();}
   if(accepted==0)throw new IOException("La lista local no contiene señales válidas");
   promoted=catalogDb().finishCatalogImports("",new String[]{"live"},new String[]{stage},new String[]{targetSource});
   if(!promoted)throw new IOException("No se pudo activar la lista local");
   return accepted;
  }catch(Exception error){if(!promoted)catalogDb().discardCatalogImport("",new String[]{"live"},new String[]{stage});throw error;}
  finally{batch.clear();}
 }
 void loadUserMexicoCatalog(){
  try{String target="Lista México · Catálogo integrado";int saved=streamBundledLiveAssetToSqlite("mexico-user-channels.m3u",target,"mx");updateCatalogPreparation(30,"Lista de México",saved+" canales disponibles");}
  catch(Exception ignored){/* Se conserva la última copia válida. */}
 }
String inferPlaylistCountry(String group,String name,String explicit){
  String code=explicit==null?"":explicit.trim().toLowerCase(Locale.ROOT);
  if(Arrays.asList(countryCodes).contains(code)&&!code.equals("Todos"))return code;
  String text=normalizeSearchText((group==null?"":group)+" "+(name==null?"":name));
  String[][] labels={{"mexico","mx"},{"el salvador","sv"},{"costa rica","cr"},{"honduras","hn"},{"republica dominicana","do"},{"argentina","ar"},{"nicaragua","ni"},{"guatemala","gt"},{"puerto rico","pr"},{"panama","pa"},{"cuba","cu"},{"chile","cl"},{"colombia","co"},{"peru","pe"},{"venezuela","ve"},{"ecuador","ec"},{"brasil","br"},{"brazil","br"},{"espana","es"},{"spain","es"},{"usa latino","us"},{"estados unidos","us"}};
  for(String[] item:labels)if(text.contains(item[0]))return item[1];
  java.util.regex.Matcher suffix=java.util.regex.Pattern.compile("(?:^|\\s)(MX|MEX|ARG|HN|SV|CR|RD|NIC|GUA|PR|PAN|CUB|CHI|COL|PER|VEN|ECU|BRA)(?:\\s|$)",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(name==null?"":name);
  if(suffix.find()){String v=suffix.group(1).toUpperCase(Locale.ROOT);String[][] codes={{"MX","mx"},{"MEX","mx"},{"ARG","ar"},{"HN","hn"},{"SV","sv"},{"CR","cr"},{"RD","do"},{"NIC","ni"},{"GUA","gt"},{"PR","pr"},{"PAN","pa"},{"CUB","cu"},{"CHI","cl"},{"COL","co"},{"PER","pe"},{"VEN","ve"},{"ECU","ec"},{"BRA","br"}};for(String[] item:codes)if(item[0].equals(v))return item[1];}
  return "Otros";
 }
 String inferPlaylistLanguage(String group,String name,String explicit,String countryCode){
  String value=explicit==null?"":explicit.trim().toLowerCase(Locale.ROOT);
  if(!value.isEmpty())return value.equals("es")||value.startsWith("es-")||value.contains("spanish")||value.contains("espanol")?"es":"other";
  String text=normalizeSearchText((group==null?"":group)+" "+(name==null?"":name));
  if(text.contains("latino")||text.contains("espanol")||text.contains("castellano")||text.matches(".*\\b(mx|mex|arg|hn|sv|cr|rd|nic|gua|pr|pan|cub|chi|col|per|ven|ecu|bra)\\b.*"))return "es";
  if(Arrays.asList("mx","ar","bo","cl","co","cr","cu","do","ec","sv","es","gt","hn","ni","pa","py","pe","pr","uy","ve","gq").contains(countryCode))return "es";
  return "other";
 }
 void loadUserPasteCatalog(){
  final String target="Lista del usuario · paste.txt",token=java.util.UUID.randomUUID().toString();
  final String[] kinds={"live","movie","series"},stages={target+"#stage:"+token+":live",target+"#stage:"+token+":movie",target+"#stage:"+token+":series"};
  ArrayList<Channel> liveBatch=new ArrayList<>(200),movieBatch=new ArrayList<>(200),seriesBatch=new ArrayList<>(200);
  int[] counts={0,0,0};boolean promoted=false;
  try(BufferedReader reader=new BufferedReader(new InputStreamReader(getAssets().open("paste.txt"),"UTF-8"),16384)){
   String line,name="",group="",logo="",explicitCountry="",explicitLanguage="",type="";long chars=0;
   while(!closing&&!Thread.currentThread().isInterrupted()&&(line=reader.readLine())!=null){
    chars+=line.length();if(line.length()>16384||chars>12L*1024L*1024L)throw new IOException("paste.txt excede límites seguros");
    line=line.trim();if(line.startsWith("\uFEFF"))line=line.substring(1).trim();
    if(line.regionMatches(true,0,"#EXTINF:",0,8)){name=M3uReader.title(line).trim();group=attribute(line,"group-title");logo=attribute(line,"tvg-logo");explicitCountry=attribute(line,"tvg-country");explicitLanguage=attribute(line,"tvg-language");type=attribute(line,"tvg-type");}
    else if((line.startsWith("http://")||line.startsWith("https://"))&&!name.isEmpty()&&directMedia(line)){
     String g=group.isEmpty()?"PASTE · General":group.trim(),normalizedType=type.toLowerCase(Locale.ROOT);
     String kind=normalizedType.contains("series")?"series":normalizedType.contains("movie")?"movie":"live";
     String countryCode=inferPlaylistCountry(g,name,explicitCountry),language=inferPlaylistLanguage(g,name,explicitLanguage,countryCode),poster=Playlist.network(logo)?logo:"";
     Channel item=new Channel(name,line,g,countryCode,kind,language,target,"","","",poster);
     ArrayList<Channel> batch;int index;if(kind.equals("series")){batch=seriesBatch;index=2;}else if(kind.equals("movie")){batch=movieBatch;index=1;}else{batch=liveBatch;index=0;}
     batch.add(item);counts[index]++;
     if(batch.size()==200){if(!catalogDb().appendImportBatch(kind,"",stages[index],batch))throw new IOException("No se pudo guardar un lote de paste.txt");batch.clear();}
     name="";group="";logo="";explicitCountry="";explicitLanguage="";type="";
    }
   }
   if(!liveBatch.isEmpty()&&!catalogDb().appendImportBatch("live","",stages[0],liveBatch))throw new IOException("Error al guardar TV de paste.txt");
   if(!movieBatch.isEmpty()&&!catalogDb().appendImportBatch("movie","",stages[1],movieBatch))throw new IOException("Error al guardar películas de paste.txt");
   if(!seriesBatch.isEmpty()&&!catalogDb().appendImportBatch("series","",stages[2],seriesBatch))throw new IOException("Error al guardar series de paste.txt");
   liveBatch.clear();movieBatch.clear();seriesBatch.clear();
   if(counts[0]+counts[1]+counts[2]==0)return;
   promoted=catalogDb().finishCatalogImports("",kinds,stages,new String[]{target,target,target});
   if(!promoted)throw new IOException("No se pudo verificar paste.txt en SQLite");
   updateCatalogPreparation(42,"Listas adicionales",counts[0]+" TV · "+counts[1]+" películas · "+counts[2]+" series");
   runOnUiThread(()->{if(!closing&&!destroyed){refreshCategories();render();refreshHome();}});
  }catch(Exception ignored){if(!promoted)catalogDb().discardCatalogImport("",kinds,stages);}
  finally{liveBatch.clear();movieBatch.clear();seriesBatch.clear();}
 }
void addOfficialChannels(ArrayList<Channel> list){HashSet<String> existing=new HashSet<>();for(Channel c:list)existing.add(canonicalChannelUrl(c.url));for(Channel c:officialChannels)if(existing.add(canonicalChannelUrl(c.url)))list.add(c);for(Channel c:freeTvChannels)if(existing.add(canonicalChannelUrl(c.url)))list.add(c);for(Channel c:openLiveChannels)if(existing.add(canonicalChannelUrl(c.url)))list.add(c);for(Channel c:bbCanalesChannels)if(existing.add(canonicalChannelUrl(c.url)))list.add(c);Channel maussan=new Channel("Maussan Televisión",MAUSSAN_URL,"Ciencia","mx","live","es","Señal oficial web","");if(existing.add(canonicalChannelUrl(maussan.url)))list.add(maussan);}
 
void applyOfficial(String json)throws Exception{
 org.json.JSONObject root=new org.json.JSONObject(json);if(root.optInt("schema")!=1)throw new IOException("Formato inválido");String newVideoId=root.optString("maussanVideoId");
 ArrayList<Channel> next=new ArrayList<>();HashSet<String> seen=new HashSet<>();for(Channel x:officialChannels)seen.add(canonicalChannelUrl(x.url));
 for(String sectionKey:new String[]{"items","internationalItems"}){org.json.JSONArray items=root.optJSONArray(sectionKey);if(items==null)continue;for(int i=0;i<items.length()&&next.size()<1000;i++){org.json.JSONObject o=items.optJSONObject(i);if(o==null)continue;String name=o.optString("name").trim(),url=o.optString("url"),kind=o.optString("kind"),group=o.optString("category","General"),co=o.optString("country","mx").toLowerCase(Locale.ROOT),lang=o.optString("language","es");if(!Arrays.asList(countryCodes).contains(co)||co.equals("Todos"))co="Otros";if(name.isEmpty()||!safeUrl(url)||!o.optBoolean("authorized")||!kind.equals("live")||!directMedia(url)||!seen.add(canonicalChannelUrl(url)))continue;next.add(new Channel(name,url,group,co,kind,lang,o.optString("description"),""));}}
 for(Channel x:next)if(officialChannels.size()<1500)officialChannels.add(x);if(newVideoId.matches("[A-Za-z0-9_-]{11}"))maussanVideoId=newVideoId;
}
void readOfficialCache(){try{String cached=getPreferences(0).getString("official_catalog","");if(!cached.isEmpty()){applyOfficial(cached);return;}}catch(Exception ignored){}try(BufferedReader in=new BufferedReader(new InputStreamReader(getAssets().open("live-official.json"),"UTF-8"))){StringBuilder data=new StringBuilder();String line;while((line=in.readLine())!=null)data.append(line);applyOfficial(data.toString());}catch(Exception ignored){}}
 void loadOfficial(){if(closing)return;long last=getPreferences(0).getLong("official_catalog_updated",0L);if(!forceCatalogRefresh&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return;java.net.HttpURLConnection c=null;try{c=(java.net.HttpURLConnection)new java.net.URL("https://raw.githubusercontent.com/marceya/tvmexico/main/catalog/live-official.json").openConnection();activeConnection=c;c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setUseCaches(false);StringBuilder data=new StringBuilder();try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){String line;while(!closing&&(line=in.readLine())!=null){data.append(line);if(data.length()>500000)throw new IOException("Catálogo oficial demasiado grande");}}String json=data.toString();runOnUiThread(()->{if(closing||destroyed)return;try{applyOfficial(json);reofferSignals(officialChannels,freeRefreshStarted);getPreferences(0).edit().putString("official_catalog",json).putLong("official_catalog_updated",System.currentTimeMillis()).apply();render();}catch(Exception ignored){}});}catch(Exception ignored){}finally{if(c!=null)c.disconnect();activeConnection=null;}}
 void readSignalHealth(){try{org.json.JSONObject data=new org.json.JSONObject(getPreferences(0).getString("signal_health","{}"));Iterator<String> keys=data.keys();while(keys.hasNext()&&signalHealth.failures.size()<SignalHealth.MAX){String k=keys.next();if(k.matches("(free|[a-fA-F0-9-]{36}):[a-f0-9]{64}"))signalHealth.failures.put(k,data.optLong(k,0));}signalHealth.prune(System.currentTimeMillis());}catch(Exception ignored){}}
 void saveSignalHealth(){signalHealth.prune(System.currentTimeMillis());getPreferences(0).edit().putString("signal_health",new org.json.JSONObject(signalHealth.failures).toString()).apply();}
 boolean recentlyFailed(Channel c){return !signalHealth.failures.isEmpty()&&signalHealth.hidden(c.url,System.currentTimeMillis());}
 boolean networkPresent(){try{android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);return cm!=null&&cm.getActiveNetwork()!=null;}catch(Exception e){return false;}}
 void markSignalFailed(){if(selected==null||!selected.kind.equals("live")||!networkPresent())return;signalHealth.record(selected.url,System.currentTimeMillis());saveSignalHealth();render();}
 void reofferSignals(Collection<Channel> list,long started){ArrayList<String> urls=new ArrayList<>();for(Channel c:list)if(c.kind.equals("live"))urls.add(c.url);if(signalHealth.reoffer(urls,started))saveSignalHealth();}


 boolean isRemovedCatalogEntry(Channel c){String n=normalizeSearchText(c.name),g=normalizeSearchText(c.category);return "pa".equalsIgnoreCase(c.country)||n.contains("espn")||n.contains("fox one")||n.contains("panama")||n.contains("concacaf")||g.contains("panama")||g.contains("concacaf");}
 void render(){
  if(rows==null||closing)return;refreshHome();if(homeVisible||fullscreen||inPip())return;
  final int token=++viewGeneration;String nextArtworkSignature=section+"|"+category+"|"+country+"|"+selectedCity+"|"+selectedState+"|"+(xtActive==null?"":xtActive.id);if(!nextArtworkSignature.equals(artworkSectionSignature)){artworkSectionSignature=nextArtworkSignature;artworkLoader.getQueue().clear();artworkTargets.clear();PRIVATE_ART_CACHE.trimToSize(3*1024*1024);}if(viewTask!=null)viewTask.cancel(true);if(databasePageTask!=null)databasePageTask.cancel(true);databasePageLoading=false;
  final String q=normalizeSearchText(search.getText().toString().trim()),selectedCountry=country,selectedCategory=category,selectedCityFilter=selectedCity,selectedStateFilter=selectedState;final boolean live=section.equals("TV en vivo"),radio=section.equals("Radio"),favoriteSection=section.equals("Favoritos"),privateList=xtActive!=null,other=otherLanguages,favoriteOnly=only||favoriteSection,hide=hideFailed;final String kind=section.equals("Películas")?"movie":section.equals("Series")?"series":"radio";final long now=System.currentTimeMillis();
  if(favoriteSection){renderFavoritesDatabasePage(token,q,selectedCountry,selectedCategory,selectedCityFilter,selectedStateFilter,privateList?xtActive.id:"");return;}
  renderDatabasePage(token,q,live,radio,kind,selectedCountry,selectedCategory,selectedCityFilter,selectedStateFilter,favoriteOnly,other,privateList&& !radio?xtActive.id:"");return;
 }
 void renderPage(List<Channel> matches,int total,Map<String,Integer> counts,int allCount,int favCount,boolean live,boolean favoriteSection){
  int oldY=scroll.getScrollY();View focus=getCurrentFocus();Object oldTag=focus==null?null:focus.getTag();rows.removeAllViews();tiles.clear();cardRow=null;cardCount=0;pageLoadingHint=null;nextCatalogWindowButton=null;databaseWindowRendered=0;pendingDisplayMatches.clear();pendingDisplayMatches.addAll(matches);displayedCount=0;pendingBatchSize=section.equals("TV en vivo")?250:(section.equals("Películas")||section.equals("Series")?200:200);
  if(xtActive!=null){TextView status=text("TV: "+xtLiveCount+" · Películas y series: "+(xtMovieCount+xtSeriesCount)+(xtBusy?" · "+xtStage:""),12);rows.addView(status,0);if(!xtBusy&&!xtImportDiagnostic.isEmpty()){Button diagnose=button("Ver diagnóstico de importación");rows.addView(diagnose,1);diagnose.setOnClickListener(v->showImportDiagnostic());}}
  if(total==0)rows.addView(text((xtActive!=null?xtBusy:loading||cacheLoading)?"Actualizando catálogo…":"No hay contenido para estos filtros.",14));if(listTitle!=null)listTitle.setText(section+" · "+total);if(presentationMode==1)updateCategoryPanel(counts,allCount,favCount);appendNextPage();
  scroll.post(()->{if(closing||homeVisible)return;scroll.scrollTo(0,oldY);loadVisibleArtwork();rows.post(()->{if(!closing&&!homeVisible)loadVisibleArtwork();});if(focusAfterRender){focusAfterRender=false;focusChannels();return;}if(oldTag instanceof String&&((String)oldTag).startsWith("item:")){View target=rows.findViewWithTag(oldTag);if(target!=null)target.requestFocus();}if(rows.getHeight()<=scroll.getHeight()+dp(480))appendNextPage();});
 }
 void renderFavoritesDatabasePage(int token,String q,String selectedCountry,String selectedCategory,String cityFilter,String stateFilter,String scope){
  databasePaging=true;databaseFavoritesSection=true;databaseScope=scope==null?"":scope;databasePageLoading=false;databaseOffset=0;databaseKind="";databaseQuery=q;databaseCountry=selectedCountry;databaseCategory=selectedCategory;databaseCity=cityFilter;databaseState=stateFilter;databaseFavorites=true;databaseSpanish=false;databaseOther=false;pendingDisplayMatches.clear();displayedCount=0;pendingBatchSize=200;
  viewTask=viewLoader.submit(()->{try{int total=catalogDb().countFavorites(databaseScope,q,selectedCountry,selectedCategory,cityFilter,stateFilter);TreeMap<String,Integer> groups=catalogDb().favoriteCategoryCounts(databaseScope,q,selectedCountry,cityFilter,stateFilter);ArrayList<Channel> first=catalogDb().queryFavoritesPage(databaseScope,q,selectedCountry,selectedCategory,cityFilter,stateFilter,200,0);
   runOnUiThread(()->{if(closing||token!=viewGeneration||homeVisible||fullscreen||inPip())return;databaseTotal=total;databaseOffset=first.size();renderPage(first,total,groups,total,total,false,true);});
  }catch(RuntimeException e){runOnUiThread(()->{if(!closing&&token==viewGeneration)Toast.makeText(this,"No se pudieron consultar los favoritos. Se conserva la información local.",Toast.LENGTH_LONG).show();});}});
 }
 void renderDatabasePage(int token,String q,boolean live,boolean radio,String kind,String selectedCountry,String selectedCategory,String selectedCityFilter,String selectedStateFilter,boolean favoriteOnly,boolean other,String scope){
  databasePaging=true;databaseFavoritesSection=false;databaseScope=scope==null?"":scope;databasePageLoading=false;databaseOffset=0;databaseKind=live?"live":kind;databaseQuery=q;databaseCountry=live||radio?selectedCountry:"Todos";databaseCategory=selectedCategory;databaseState=radio?selectedStateFilter:"Todos";databaseCity=radio?selectedCityFilter:"Todos";databaseFavorites=favoriteOnly;databaseSpanish=live&&databaseScope.isEmpty()&&!allLanguages&&!other;databaseOther=live&&databaseScope.isEmpty()&&other;pendingDisplayMatches.clear();displayedCount=0;
  final int batch=live?250:200;pendingBatchSize=batch;
  viewTask=viewLoader.submit(()->{try{
   int total=catalogDb().countScopedQuery(databaseKind,databaseScope,databaseQuery,databaseCountry,databaseCategory,databaseState,databaseCity,databaseFavorites,databaseSpanish,databaseOther);
   TreeMap<String,Integer> groups=catalogDb().categoryCountsScoped(databaseKind,databaseScope,databaseQuery,databaseCountry,databaseState,databaseCity,databaseFavorites,databaseSpanish,databaseOther);
   ArrayList<Channel> first=catalogDb().queryScopedPage(databaseKind,databaseScope,databaseQuery,databaseCountry,databaseCategory,databaseState,databaseCity,databaseFavorites,databaseSpanish,databaseOther,batch,0);
   runOnUiThread(()->{if(closing||token!=viewGeneration||homeVisible||fullscreen||inPip())return;databaseTotal=total;databaseOffset=first.size();renderPage(first,total,groups,total,0,live,false);});
  }catch(RuntimeException e){runOnUiThread(()->{if(!closing&&token==viewGeneration)Toast.makeText(this,"No se pudo consultar el catálogo. Se conserva la copia local anterior.",Toast.LENGTH_LONG).show();});}});
 }
 void appendNextPage(){
  if(rows==null||closing)return;
  if(databasePaging&&displayedCount>=pendingDisplayMatches.size()){
   if(databaseWindowRendered>=MAX_RENDERED_CATALOG_ITEMS){
    if(nextCatalogWindowButton==null&&databaseOffset<databaseTotal){nextCatalogWindowButton=button("Cargar siguientes resultados · "+databaseOffset+" de "+databaseTotal);nextCatalogWindowButton.setOnClickListener(v->loadNextCatalogWindow());rows.addView(nextCatalogWindowButton,new LinearLayout.LayoutParams(-1,dp(48)));}
    return;
   }
   if(databasePageLoading||databaseOffset>=databaseTotal)return;
   databasePageLoading=true;final int offset=databaseOffset,token=viewGeneration,batch=pendingBatchSize;
   databasePageTask=viewLoader.submit(()->{try{ArrayList<Channel> next=databaseFavoritesSection?catalogDb().queryFavoritesPage(databaseScope,databaseQuery,databaseCountry,databaseCategory,databaseCity,databaseState,batch,offset):catalogDb().queryScopedPage(databaseKind,databaseScope,databaseQuery,databaseCountry,databaseCategory,databaseState,databaseCity,databaseFavorites,databaseSpanish,databaseOther,batch,offset);runOnUiThread(()->{if(closing||token!=viewGeneration)return;databasePageLoading=false;if(next.isEmpty()){databaseOffset=databaseTotal;return;}databaseOffset+=next.size();pendingDisplayMatches.clear();pendingDisplayMatches.addAll(next);displayedCount=0;appendNextPage();});}catch(RuntimeException e){runOnUiThread(()->{if(token==viewGeneration)databasePageLoading=false;});}});
   return;
  }
  if(pendingDisplayMatches.isEmpty()||displayedCount>=pendingDisplayMatches.size())return;
  if(pageLoadingHint!=null){rows.removeView(pageLoadingHint);pageLoadingHint=null;}
  int end=Math.min(pendingDisplayMatches.size(),displayedCount+pendingBatchSize);
  for(int i=displayedCount;i<end;i++){Channel c=pendingDisplayMatches.get(i);addRow(c,section.equals("Favoritos")?!(c.kind.equals("live")||c.kind.equals("maussan")||c.kind.equals("radio")):!section.equals("TV en vivo")&&!section.equals("Radio"));}
  int added=end-displayedCount;displayedCount=end;databaseWindowRendered+=added;loadVisibleArtwork();
  if(displayedCount<pendingDisplayMatches.size()){pageLoadingHint=text("Desplaza para cargar más · "+displayedCount+" de "+pendingDisplayMatches.size(),11);pageLoadingHint.setGravity(Gravity.CENTER);pageLoadingHint.setTextColor(0xffa5bddb);rows.addView(pageLoadingHint,new LinearLayout.LayoutParams(-1,dp(44)));}rows.post(()->{if(!closing&&!homeVisible)loadVisibleArtwork();});
 }
 void loadNextCatalogWindow(){
  if(closing||databasePageLoading||databaseOffset>=databaseTotal)return;
  databaseWindowRendered=0;pendingDisplayMatches.clear();displayedCount=0;pageLoadingHint=null;nextCatalogWindowButton=null;tiles.clear();cardRow=null;cardCount=0;rows.removeAllViews();
  if(xtActive!=null){TextView status=text("TV: "+xtLiveCount+" · Películas y series: "+(xtMovieCount+xtSeriesCount)+(xtBusy?" · "+xtStage:""),12);rows.addView(status);if(!xtBusy&&!xtImportDiagnostic.isEmpty()){Button diagnose=button("Ver diagnóstico de importación");rows.addView(diagnose);diagnose.setOnClickListener(v->showImportDiagnostic());}}
  scroll.scrollTo(0,0);appendNextPage();
 }

 android.graphics.drawable.GradientDrawable panel(int a,int b,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
 void addRow(Channel c,boolean movie){
  if(c.kind.equals("movie")||c.kind.equals("series")){addVodRow(c);return;}
  if(presentationMode==1){addListRow(c,movie);return;}int cols=wide()?Math.max(3,Math.min(6,getResources().getConfiguration().screenWidthDp/190)):2;
  if(cardRow==null||cardCount%cols==0){cardRow=new LinearLayout(this);cardRow.setWeightSum(cols);rows.addView(cardRow,new LinearLayout.LayoutParams(-1,-2));}
  LinearLayout tile=new LinearLayout(this);tile.setOrientation(LinearLayout.VERTICAL);tile.setPadding(dp(5),dp(4),dp(5),dp(4));tile.setBackground(panel(surface(),bg(),12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(wide()?106:94),1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));cardRow.addView(tile,lp);cardCount++;
  LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);tile.addView(top,new LinearLayout.LayoutParams(-1,dp(wide()?62:54)));
  TextView artwork=text(c.kind.equals("radio")?"♫":"▣",22);artwork.setPadding(0,0,0,0);artwork.setGravity(Gravity.CENTER);artwork.setBackground(panel(accent(),surface(),8));top.addView(artwork,new LinearLayout.LayoutParams(dp(wide()?45:34),dp(wide()?45:34)));
  TextView title=text(c.name,13);title.setPadding(dp(5),0,dp(2),0);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);title.setTypeface(null,android.graphics.Typeface.BOLD);top.addView(title,new LinearLayout.LayoutParams(0,-1,1));title.setGravity(Gravity.CENTER_VERTICAL);
  LinearLayout bottom=new LinearLayout(this);bottom.setGravity(Gravity.CENTER_VERTICAL);tile.addView(bottom,new LinearLayout.LayoutParams(-1,0,1));
  TextView meta=text(recentlyFailed(c)?"Sin señal reciente":Xtream.isRef(c.url)?c.category:c.kind.equals("maussan")?"Reproductor integrado":countryLabel(c.country)+" · "+c.category,10);meta.setPadding(dp(2),0,0,0);meta.setMaxLines(1);meta.setEllipsize(TextUtils.TruncateAt.END);meta.setTextColor(0xffa5bddb);bottom.addView(meta,new LinearLayout.LayoutParams(0,-2,1));
  Button star=button(isFavorite(c)?"★":"☆");star.setContentDescription("Favorito "+c.name);bottom.addView(star,new LinearLayout.LayoutParams(dp(36),dp(30)));star.setFocusable(true);star.setOnFocusChangeListener((v,focused)->styleButton(star,focused));star.setOnClickListener(v->toggleFavorite(c));
  tiles.put(c.url,tile);tile.setTag("item:"+c.url);title.setTag("title");artwork.setTag("art");artwork.setContentDescription(c.kind.equals("radio")?"Radio":"Televisión");styleChannel(tile,c.url,tile.hasFocus());star.setTag("item:star:"+c.url);tile.setFocusable(true);tile.setClickable(true);tile.setOnFocusChangeListener((v,focus)->styleChannel(tile,c.url,focus));tile.setOnClickListener(v->play(c));tile.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);tile.setOnLongClickListener(v->{toggleFavorite(c);return true;});
 }
 boolean hasPrivateArtwork(Channel c){return c!=null&&(c.kind.equals("movie")||c.kind.equals("series"))&&c.poster!=null&&!c.poster.isEmpty()&&Playlist.network(c.poster);}
 void loadVisibleArtwork(){
  if(closing||destroyed||scroll==null||rows==null||scroll.getHeight()<=0)return;
  int viewportTop=scroll.getScrollY()-dp(420),viewportBottom=scroll.getScrollY()+scroll.getHeight()+dp(420);
  for(int i=0;i<rows.getChildCount();i++){
   View row=rows.getChildAt(i);if(!(row instanceof LinearLayout))continue;
   LinearLayout group=(LinearLayout)row;
   if(group.getTag() instanceof String&&((String)group.getTag()).startsWith("item:")){scheduleArtworkForTile(group,row.getTop(),viewportTop,viewportBottom);continue;}
   for(int j=0;j<group.getChildCount();j++){View tile=group.getChildAt(j);if(tile instanceof LinearLayout)scheduleArtworkForTile((LinearLayout)tile,row.getTop()+tile.getTop(),viewportTop,viewportBottom);}
  }
 }
 void scheduleArtworkForTile(LinearLayout tile,int itemTop,int viewportTop,int viewportBottom){
  if(itemTop>viewportBottom||itemTop+dp(210)<viewportTop)return;
  View found=tile.findViewWithTag("vod-poster");
  if(found instanceof ImageView){Object value=found.getTag(android.R.id.icon);if(value instanceof Channel){Channel channel=(Channel)value;if(hasPrivateArtwork(channel))loadPrivateArtwork((ImageView)found,channel);else loadMissingXtreamArtwork((ImageView)found,channel);}}
 }
 void loadMissingXtreamArtwork(ImageView target,Channel channel){
  if(target==null||channel==null||(!"movie".equals(channel.kind)&&!"series".equals(channel.kind))||channel.poster!=null&&!channel.poster.isEmpty()||!Xtream.isRef(channel.url)||!artworkMetadataAttempts.add(channel.url))return;
  android.net.Uri ref=android.net.Uri.parse(channel.url);java.util.List<String> parts=ref.getPathSegments();if(parts.size()!=2||!parts.get(1).matches("[0-9]+\\.[a-z0-9]+"))return;
  String id=parts.get(1).substring(0,parts.get(1).lastIndexOf('.'));Xtream.Profile profile=null;for(Xtream.Profile candidate:xtProfiles)if(candidate.id.equals(ref.getHost())){profile=candidate;break;}if(profile==null)return;
  final Xtream.Profile account=profile;final String action=channel.kind.equals("series")?"get_series_info":"get_vod_info";final String argument=channel.kind.equals("series")?"&series_id=":"&vod_id=";
  try{artworkLoader.execute(()->{try{
   Object raw=Xtream.request(account,action,argument+id);if(!(raw instanceof org.json.JSONObject))return;org.json.JSONObject root=(org.json.JSONObject)raw;org.json.JSONObject info=root.optJSONObject("info");if(info==null)info=root.optJSONObject("movie_data");if(info==null)info=root;
   String poster=info.optString("movie_image",info.optString("cover_big",info.optString("cover",info.optString("stream_icon",""))));
   if(poster==null||poster.trim().isEmpty()||poster.length()>2048||!Playlist.network(poster))return;
   Channel updated=new Channel(channel.name,channel.url,channel.category,channel.country,channel.kind,channel.language,channel.description,channel.subtitle,channel.state,channel.city,poster);
   try{privateDisk.execute(()->catalogDb().updateScopedPoster(channel.kind,account.id,channel.url,poster));}catch(java.util.concurrent.RejectedExecutionException ignored){}
   runOnUiThread(()->{if(closing||destroyed||!"vod-poster".equals(target.getTag()))return;Object current=target.getTag(android.R.id.icon);if(!(current instanceof Channel)||!((Channel)current).url.equals(channel.url))return;target.setTag(android.R.id.icon,updated);loadPrivateArtwork(target,updated);});
  }catch(Exception ignored){} });}catch(java.util.concurrent.RejectedExecutionException ignored){}
 }
 File artworkDiskFile(String url){
  try{byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(url.getBytes(java.nio.charset.StandardCharsets.UTF_8));StringBuilder key=new StringBuilder();for(byte b:digest)key.append(String.format(Locale.ROOT,"%02x",b&255));File dir=new File(getCacheDir(),"vod-artwork");if(!dir.exists()&&!dir.mkdirs())return null;return new File(dir,key+".img");}catch(Exception e){return null;}
 }
 android.graphics.Bitmap decodeArtworkBytes(byte[] bytes){
  if(bytes==null||bytes.length==0)return null;
  android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
  if(bounds.outWidth<=0||bounds.outHeight<=0||bounds.outWidth>12000||bounds.outHeight>12000||(long)bounds.outWidth*bounds.outHeight>80000000L)return null;
  android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inSampleSize=Math.max(1,(int)Math.ceil(Math.max(bounds.outWidth,bounds.outHeight)/384.0));options.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;return android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
 }
 android.graphics.Bitmap decodeArtworkFile(File file){
  if(file==null||!file.isFile()||file.length()<=0||file.length()>2L*1024*1024)return null;
  android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeFile(file.getAbsolutePath(),bounds);
  if(bounds.outWidth<=0||bounds.outHeight<=0||bounds.outWidth>12000||bounds.outHeight>12000||(long)bounds.outWidth*bounds.outHeight>80000000L)return null;
  android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inSampleSize=Math.max(1,(int)Math.ceil(Math.max(bounds.outWidth,bounds.outHeight)/384.0));options.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;file.setLastModified(System.currentTimeMillis());return android.graphics.BitmapFactory.decodeFile(file.getAbsolutePath(),options);
 }
 synchronized void saveArtworkDisk(String url,byte[] bytes){
  if(bytes==null||bytes.length==0||bytes.length>2*1024*1024)return;File target=artworkDiskFile(url);if(target==null)return;File temp=new File(target.getParentFile(),target.getName()+".tmp");
  try(java.io.FileOutputStream out=new java.io.FileOutputStream(temp)){out.write(bytes);out.flush();if(!temp.renameTo(target)){if(target.exists())target.delete();temp.renameTo(target);}trimArtworkDiskCache(target.getParentFile());}catch(Exception ignored){temp.delete();}
 }
 void trimArtworkDiskCache(File dir){
  if(dir==null||!dir.isDirectory())return;File[] files=dir.listFiles();if(files==null)return;long total=0;ArrayList<File> cache=new ArrayList<>();for(File file:files)if(file.isFile()&&!file.getName().endsWith(".tmp")){total+=file.length();cache.add(file);}
  if(total<=64L*1024L*1024L)return;Collections.sort(cache,(a,b)->Long.compare(a.lastModified(),b.lastModified()));for(File file:cache){if(total<=64L*1024L*1024L)break;long size=file.length();if(file.delete())total-=size;}
 }
 void loadPrivateArtwork(ImageView target,Channel channel){
  if(target==null||!hasPrivateArtwork(channel)||channel.poster.length()>2048)return;final String url=channel.poster;target.setTag(android.R.id.custom,url);
  android.graphics.Bitmap cached=PRIVATE_ART_CACHE.get(url);if(cached!=null){target.setImageBitmap(cached);return;}
  java.util.concurrent.CopyOnWriteArrayList<java.lang.ref.WeakReference<ImageView>> targets=artworkTargets.get(url);boolean startLoad=false;if(targets==null){java.util.concurrent.CopyOnWriteArrayList<java.lang.ref.WeakReference<ImageView>> created=new java.util.concurrent.CopyOnWriteArrayList<>();java.util.concurrent.CopyOnWriteArrayList<java.lang.ref.WeakReference<ImageView>> existing=artworkTargets.putIfAbsent(url,created);targets=existing==null?created:existing;startLoad=existing==null;}boolean alreadyRegistered=false;for(java.lang.ref.WeakReference<ImageView> ref:targets)if(ref.get()==target){alreadyRegistered=true;break;}if(!alreadyRegistered)targets.add(new java.lang.ref.WeakReference<>(target));if(!startLoad)return;final java.util.concurrent.CopyOnWriteArrayList<java.lang.ref.WeakReference<ImageView>> targetList=targets;
  try{artworkLoader.execute(()->{java.net.HttpURLConnection conn=null;try{
    File diskFile=artworkDiskFile(url);android.graphics.Bitmap diskBitmap=decodeArtworkFile(diskFile);if(diskBitmap!=null){PRIVATE_ART_CACHE.put(url,diskBitmap);final android.graphics.Bitmap ready=diskBitmap;final ArrayList<java.lang.ref.WeakReference<ImageView>> targetSnapshot=new ArrayList<>(targetList);runOnUiThread(()->{if(destroyed)return;for(java.lang.ref.WeakReference<ImageView> ref:targetSnapshot){ImageView view=ref.get();if(view!=null&&url.equals(view.getTag(android.R.id.custom)))view.setImageBitmap(ready);}});return;}if(diskFile!=null&&diskFile.exists())diskFile.delete();
    java.net.URL parsed=new java.net.URL(url);if(!("http".equalsIgnoreCase(parsed.getProtocol())||"https".equalsIgnoreCase(parsed.getProtocol()))||parsed.getUserInfo()!=null)return;
    conn=(java.net.HttpURLConnection)parsed.openConnection();activeArtworkConnections.add(conn);conn.setConnectTimeout(8000);conn.setReadTimeout(10000);conn.setInstanceFollowRedirects(true);conn.setUseCaches(true);conn.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");conn.setRequestProperty("Accept","image/avif,image/webp,image/apng,image/*,*/*;q=0.8");
    int code=conn.getResponseCode();if(code!=200)return;String type=conn.getContentType();if(type!=null&&!type.toLowerCase(Locale.ROOT).startsWith("image/")&&!type.toLowerCase(Locale.ROOT).contains("octet-stream"))return;
    int length=conn.getContentLength();if(length>2*1024*1024)return;java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();try(java.io.InputStream in=conn.getInputStream()){byte[] buffer=new byte[8192];int n,total=0;while((n=in.read(buffer))!=-1){total+=n;if(total>2*1024*1024)return;out.write(buffer,0,n);}}
    byte[] bytes=out.toByteArray();android.graphics.Bitmap bitmap=decodeArtworkBytes(bytes);if(bitmap==null)return;saveArtworkDisk(url,bytes);
    PRIVATE_ART_CACHE.put(url,bitmap);final ArrayList<java.lang.ref.WeakReference<ImageView>> targetSnapshot=new ArrayList<>(targetList);runOnUiThread(()->{if(destroyed)return;for(java.lang.ref.WeakReference<ImageView> ref:targetSnapshot){ImageView view=ref.get();if(view!=null&&url.equals(view.getTag(android.R.id.custom)))view.setImageBitmap(bitmap);}});
   }catch(Exception ignored){}finally{if(conn!=null){activeArtworkConnections.remove(conn);conn.disconnect();}artworkTargets.remove(url);}});
  }catch(java.util.concurrent.RejectedExecutionException ignored){artworkTargets.remove(url,targets);}
 }
 void addVodRow(Channel c){
  if(presentationMode==1){
   LinearLayout tile=new LinearLayout(this);tile.setGravity(Gravity.CENTER_VERTICAL);tile.setPadding(dp(8),dp(5),dp(6),dp(5));tile.setFocusable(true);tile.setClickable(true);tile.setTag("item:"+c.url);tile.setDescendantFocusability(tvMode()?ViewGroup.FOCUS_BLOCK_DESCENDANTS:ViewGroup.FOCUS_AFTER_DESCENDANTS);
   ImageView image=new ImageView(this);image.setTag("vod-poster");image.setTag(android.R.id.icon,c);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setImageResource(android.R.drawable.ic_menu_gallery);image.setBackground(panel(accent(),surface(),8));image.setContentDescription("Carátula de "+c.name);tile.addView(image,new LinearLayout.LayoutParams(dp(54),dp(76)));
   TextView title=text(c.name,14);title.setTag("title");title.setPadding(dp(9),0,dp(4),0);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);tile.addView(title,new LinearLayout.LayoutParams(0,-2,1));
   Button star=button(isFavorite(c)?"★":"☆");star.setTag("item:star:"+c.url);star.setContentDescription(favoriteLabel(c)+" · "+c.name);star.setFocusable(true);star.setOnFocusChangeListener((v,focused)->styleButton(star,focused));star.setOnClickListener(v->toggleFavorite(c));tile.addView(star,new LinearLayout.LayoutParams(dp(34),dp(32)));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(88));lp.setMargins(0,dp(2),0,dp(2));rows.addView(tile,lp);tiles.put(c.url,tile);styleChannel(tile,c.url,false);tile.setOnFocusChangeListener((v,focus)->styleChannel(tile,c.url,focus));tile.setOnClickListener(v->play(c));tile.setOnLongClickListener(v->{toggleFavorite(c);return true;});return;
  }
  int cols=wide()?Math.max(3,Math.min(6,getResources().getConfiguration().screenWidthDp/180)):2;
  if(cardRow==null||cardCount%cols==0){cardRow=new LinearLayout(this);cardRow.setWeightSum(cols);rows.addView(cardRow,new LinearLayout.LayoutParams(-1,-2));}
  LinearLayout tile=new LinearLayout(this);tile.setOrientation(LinearLayout.VERTICAL);tile.setGravity(Gravity.TOP);tile.setPadding(dp(6),dp(6),dp(6),dp(6));tile.setBackground(panel(surface(),bg(),12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));cardRow.addView(tile,lp);cardCount++;
  ImageView image=new ImageView(this);image.setTag("vod-poster");image.setTag(android.R.id.icon,c);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setImageResource(android.R.drawable.ic_menu_gallery);image.setBackground(panel(accent(),surface(),8));image.setContentDescription("Carátula de "+c.name);tile.addView(image,new LinearLayout.LayoutParams(-1,dp(wide()?190:150)));
  TextView title=text(c.name,13);title.setTag("title");title.setPadding(dp(2),dp(7),dp(2),dp(3));title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);title.setTypeface(null,android.graphics.Typeface.BOLD);tile.addView(title,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout bottom=new LinearLayout(this);bottom.setGravity(Gravity.CENTER_VERTICAL);tile.addView(bottom,new LinearLayout.LayoutParams(-1,dp(34)));View spacer=new View(this);bottom.addView(spacer,new LinearLayout.LayoutParams(0,1,1));Button star=button(isFavorite(c)?"★":"☆");star.setTag("item:star:"+c.url);star.setContentDescription(favoriteLabel(c)+" · "+c.name);star.setFocusable(true);star.setOnFocusChangeListener((v,focused)->styleButton(star,focused));star.setOnClickListener(v->toggleFavorite(c));bottom.addView(star,new LinearLayout.LayoutParams(dp(34),dp(30)));
  tiles.put(c.url,tile);tile.setTag("item:"+c.url);styleChannel(tile,c.url,tile.hasFocus());tile.setFocusable(true);tile.setClickable(true);tile.setOnFocusChangeListener((v,focus)->styleChannel(tile,c.url,focus));tile.setOnClickListener(v->play(c));tile.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);tile.setOnLongClickListener(v->{toggleFavorite(c);return true;});
 }
 void styleChannel(View tile,String url,boolean focus){boolean active=selected!=null&&selected.url.equals(url);android.graphics.drawable.GradientDrawable d=panel(active||focus?accent():surface(),active||focus?surface():bg(),12);d.setStroke(dp(focus?3:1),focus?0xfff0dcff:active?accent():0x445e6580);tile.setBackground(d);TextView title=tile.findViewWithTag("title"),art=tile.findViewWithTag("art");if(title!=null)title.setTextColor(active?0xff58dba2:0xffe1e9f5);if(art!=null){art.setText(active||"Película o serie".contentEquals(art.getContentDescription())?"▶":"▣");art.setTextColor(active?0xff58dba2:0xffe1e9f5);}}
 void showChannelTitle(){if(playingTitleOverlay==null||selected==null||homeVisible||inPip()||maussanWeb!=null)return;if(titleHideTask!=null)catalogHandler.removeCallbacks(titleHideTask);playingTitleOverlay.setText(selected.name);playingTitleOverlay.setVisibility(View.VISIBLE);titleHideTask=()->{if(playingTitleOverlay!=null)playingTitleOverlay.setVisibility(View.GONE);};catalogHandler.postDelayed(titleHideTask,3000);}
 void refreshSelected(){for(Map.Entry<String,View> e:tiles.entrySet())styleChannel(e.getValue(),e.getKey(),e.getValue().hasFocus());if(radioStopButton!=null)radioStopButton.setVisibility(selected!=null&&selected.kind.equals("radio")&&getSharedPreferences("radio_playback",MODE_PRIVATE).getBoolean("playing",false)&&!homeVisible&&!inPip()?View.VISIBLE:View.GONE);if(playingTitleOverlay!=null){playingTitleOverlay.setText(selected==null?"":selected.name);if(selected==null||homeVisible||inPip()){if(titleHideTask!=null)catalogHandler.removeCallbacks(titleHideTask);playingTitleOverlay.setVisibility(View.GONE);}}if(barFavorite!=null){barFavorite.setText(isFavorite(selected)?"★":"☆");barFavorite.setEnabled(selected!=null);}if(previewTitle!=null){previewTitle.setText(selected==null?"Selecciona un canal":selected.name);previewInfo.setText(selected==null?"Elige una señal de tu catálogo.":selected.category+" · "+(Xtream.isRef(selected.url)?"Lista privada":countryLabel(selected.country))+(selected.description.isEmpty()?"":"\n"+selected.description));previewFavorite.setText(selected==null?"☆ Favorito":favoriteLabel(selected));previewFavorite.setEnabled(selected!=null);}}
 String countryLabel(String code){for(int i=0;i<countryCodes.length;i++)if(countryCodes[i].equalsIgnoreCase(code))return countryLabels[i];try{String name=new Locale("",code.toUpperCase(Locale.ROOT)).getDisplayCountry(new Locale("es","MX"));if(name!=null&&!name.trim().isEmpty())return name;}catch(Exception ignored){}return code.toUpperCase(Locale.ROOT);}
 boolean directAudio(String url){try{android.net.Uri u=android.net.Uri.parse(url);String p=u.getPath()==null?"":u.getPath().toLowerCase(Locale.ROOT);return ("http".equals(u.getScheme())||"https".equals(u.getScheme()))&&u.getHost()!=null&&u.getUserInfo()==null&&(p.endsWith(".mp3")||p.endsWith(".aac")||p.endsWith(".aacp")||p.endsWith(".m4a")||p.endsWith(".ogg")||p.endsWith(".opus")||p.endsWith(".flac")||p.endsWith(".wav")||p.endsWith(".aif")||p.endsWith(".aiff")||p.endsWith(".m3u8")||p.endsWith(".m3u")||p.endsWith(".pls")||p.endsWith(".mpd"));}catch(Exception e){return false;}}
 boolean famelackAudioUrl(String url){try{android.net.Uri u=android.net.Uri.parse(url);String scheme=u.getScheme(),host=u.getHost(),path=u.getPath()==null?"":u.getPath().toLowerCase(Locale.ROOT);return ("https".equals(scheme)||"http".equals(scheme))&&host!=null&&u.getUserInfo()==null&&!host.toLowerCase(Locale.ROOT).contains("youtube")&&!path.matches(".*\\.(jpg|jpeg|png|gif|svg|html|htm|pdf|txt|xml|json)$");}catch(Exception e){return false;}}
 boolean isPlayableAudio(Channel c){return c!=null&&(directAudio(c.url)||(c.description.startsWith("Famelack ·")||c.description.startsWith("México TV · Catálogo gratuito de radio"))&&famelackAudioUrl(c.url));}
  String fallbackStreamName(String raw,int index){try{android.net.Uri u=android.net.Uri.parse(raw);String name=u.getLastPathSegment();if(name==null||name.trim().isEmpty())name=u.getHost();if(name==null||name.trim().isEmpty())name="Señal "+index;name=name.replace('_',' ').replace('-',' ').trim();return name.length()>80?name.substring(0,80):name;}catch(Exception e){return "Señal "+index;}}
 boolean directMedia(String url){try{android.net.Uri u=android.net.Uri.parse(url);String scheme=u.getScheme();return ("https".equalsIgnoreCase(scheme)||"http".equalsIgnoreCase(scheme))&&u.getHost()!=null&&u.getUserInfo()==null&&!url.contains("XXXXXXXXXXXXX")&&Playlist.media(url);}catch(Exception e){return false;}}
 boolean safeUrl(String url){return url.startsWith("https://")&&android.net.Uri.parse(url).getHost()!=null;}

 void applyVod(String json)throws Exception{
  org.json.JSONObject rootJson=new org.json.JSONObject(json);if(rootJson.getInt("schema")!=1)throw new IOException("Formato incompatible");
  ArrayList<Channel> next=new ArrayList<>();HashSet<String> seen=new HashSet<>();org.json.JSONArray items=rootJson.getJSONArray("items");  for(int i=0;i<items.length()&&i<5000;i++){org.json.JSONObject x=items.getJSONObject(i);String k=x.optString("kind"),u=x.optString("url"),lang=x.optString("language"),sub=x.optString("subtitle"),title=x.optString("title").trim();if(!k.equals("movie")&&!k.equals("series"))continue;if(title.equals("Buscando lugar (2010)")||title.startsWith("Hubblecast · Episodio 66")||title.startsWith("Hubblecast · Episodio 67"))continue;if(!safeUrl(u)||title.isEmpty()||!seen.add(canonicalChannelUrl(u))||!x.optBoolean("authorized")||lang.isEmpty()||(lang.equals("sub-es")&&!safeUrl(sub)))continue;next.add(new Channel(title,u,x.optString("genre"),"",k,lang,x.optString("description"),sub,"","",x.optString("poster","")));}
  LinkedHashMap<String,Channel> merged=new LinkedHashMap<>();for(Channel old:vod)merged.putIfAbsent(canonicalChannelUrl(old.url),old);for(Channel item:next){String key=canonicalChannelUrl(item.url);Channel old=merged.get(key);if(old==null)merged.put(key,item);else if((old.poster==null||old.poster.isEmpty())&&item.poster!=null&&!item.poster.isEmpty())merged.put(key,item);}vod.clear();vod.addAll(merged.values());persistVodCatalog();if(tabs!=null)refreshCategories();
 }
 void loadVod(){
  if(closing)return;
  long last=getPreferences(0).getLong("vod_catalog_updated",0L);
  if(!forceCatalogRefresh&&last>0&&System.currentTimeMillis()-last<6L*60L*60L*1000L)return;
  final String movieTarget="Catálogo oficial VOD · Películas",seriesTarget="Catálogo oficial VOD · Series";
  final String token=java.util.UUID.randomUUID().toString(),movieStage=movieTarget+"#stage:"+token,seriesStage=seriesTarget+"#stage:"+token;
  ArrayList<Channel> movieBatch=new ArrayList<>(200),seriesBatch=new ArrayList<>(200);
  HashSet<String> movieSeen=new HashSet<>(),seriesSeen=new HashSet<>();
  java.net.HttpURLConnection connection=null;boolean promoted=false;int[] counts={0,0};
  try{
   connection=(java.net.HttpURLConnection)new java.net.URL("https://raw.githubusercontent.com/marceya/tvmexico/main/catalog/vod.json").openConnection();activeConnection=connection;
   connection.setConnectTimeout(15000);connection.setReadTimeout(20000);connection.setUseCaches(false);connection.setRequestProperty("User-Agent","MexicoTV/4.0.9");
   if(connection.getResponseCode()<200||connection.getResponseCode()>=300)throw new IOException("HTTP "+connection.getResponseCode());
   try(android.util.JsonReader reader=new android.util.JsonReader(new InputStreamReader(connection.getInputStream(),"UTF-8"))){
    reader.beginObject();int schema=-1;
    while(reader.hasNext()&&!closing){
     String key=reader.nextName();
     if(key.equals("schema"))schema=reader.nextInt();
     else if(key.equals("items")&&reader.peek()==android.util.JsonToken.BEGIN_ARRAY){
      reader.beginArray();int total=0;
      while(reader.hasNext()&&!closing&&!Thread.currentThread().isInterrupted()&&total<5000){
       String kind="",url="",language="",subtitle="",title="",genre="",description="",poster="";boolean authorized=false;
       reader.beginObject();
       while(reader.hasNext()){
        String field=reader.nextName();
        switch(field){
         case "kind":kind=reader.nextString();break;
         case "url":url=reader.nextString();break;
         case "language":language=reader.nextString();break;
         case "subtitle":subtitle=reader.nextString();break;
         case "title":title=reader.nextString();break;
         case "genre":genre=reader.nextString();break;
         case "description":description=reader.nextString();break;
         case "poster":poster=reader.nextString();break;
         case "authorized":authorized=reader.peek()==android.util.JsonToken.BOOLEAN&&reader.nextBoolean();break;
         default:reader.skipValue();break;
        }
       }
       reader.endObject();
       title=title.trim();
       if((kind.equals("movie")||kind.equals("series"))&&authorized&&!title.isEmpty()&&safeUrl(url)&&!language.isEmpty()&&(!language.equals("sub-es")||safeUrl(subtitle))&&!(title.equals("Buscando lugar (2010)")||title.startsWith("Hubblecast · Episodio 66")||title.startsWith("Hubblecast · Episodio 67"))){
        HashSet<String> seen=kind.equals("series")?seriesSeen:movieSeen;ArrayList<Channel> batch=kind.equals("series")?seriesBatch:movieBatch;String stage=kind.equals("series")?seriesStage:movieStage;int index=kind.equals("series")?1:0;
        if(seen.add(canonicalChannelUrl(url))){batch.add(new Channel(title,url,genre,"",kind,language,description,subtitle,"","",poster));counts[index]++;total++;
         if(batch.size()==200){if(!catalogDb().appendImportBatch(kind,"",stage,batch))throw new IOException("No se pudo guardar el lote VOD en SQLite");batch.clear();seen.clear();}
        }
       }
      }
      reader.endArray();
     }else reader.skipValue();
    }
    reader.endObject();if(schema!=1)throw new IOException("Formato VOD incompatible");
   }
   if(!movieBatch.isEmpty()&&!catalogDb().appendImportBatch("movie","",movieStage,movieBatch))throw new IOException("No se pudieron guardar películas");
   if(!seriesBatch.isEmpty()&&!catalogDb().appendImportBatch("series","",seriesStage,seriesBatch))throw new IOException("No se pudieron guardar series");
   movieBatch.clear();seriesBatch.clear();
   if(counts[0]+counts[1]==0)throw new IOException("El catálogo oficial no contiene registros válidos");
   promoted=catalogDb().finishCatalogImports("",new String[]{"movie","series"},new String[]{movieStage,seriesStage},new String[]{movieTarget,seriesTarget});
   if(!promoted)throw new IOException("No se pudo verificar el catálogo oficial en SQLite");
   getPreferences(0).edit().putLong("vod_catalog_updated",System.currentTimeMillis()).apply();
   updateCatalogPreparation(94,"Catálogo VOD oficial",counts[0]+" películas y "+counts[1]+" series disponibles");
   runOnUiThread(()->{if(!closing&&!destroyed){refreshCategories();render();refreshHome();}});
  }catch(Exception error){
   android.util.Log.w("MexicoTV.Catalog","Official VOD refresh failed: "+PrivateHttp.safeError(error));
   if(!promoted)catalogDb().discardCatalogImport("",new String[]{"movie","series"},new String[]{movieStage,seriesStage});
   runOnUiThread(()->{if(!closing&&!destroyed)Toast.makeText(this,"No se pudo actualizar el VOD; se conserva la copia anterior.",Toast.LENGTH_SHORT).show();});
  }finally{
   movieBatch.clear();seriesBatch.clear();movieSeen.clear();seriesSeen.clear();
   if(connection!=null)connection.disconnect();if(activeConnection==connection)activeConnection=null;
  }
 }
 String radioServiceToken(){android.content.SharedPreferences prefs=getSharedPreferences("radio_playback",MODE_PRIVATE);String token=prefs.getString("service_token","");if(token.isEmpty()){byte[] bytes=new byte[32];new java.security.SecureRandom().nextBytes(bytes);token=android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP|android.util.Base64.URL_SAFE);prefs.edit().putString("service_token",token).apply();}return token;}
 void updateKeepScreenOn(){if(video==null)return;boolean keep=player!=null&&player.getPlayWhenReady()&&selected!=null&&!selected.kind.equals("radio")&&!homeVisible&&(foreground||inPip());video.setKeepScreenOn(keep);}
 CatalogDatabase catalogDatabase; CatalogDatabase catalogDb(){if(catalogDatabase==null)catalogDatabase=new CatalogDatabase(getApplicationContext());return catalogDatabase;}
 void persistRadioCatalog(){final ArrayList<Channel> snapshot=new ArrayList<>(radioChannels);try{privateDisk.execute(()->{if(!snapshot.isEmpty())try{catalogDb().mergeKind("radio",snapshot);}catch(RuntimeException ignored){}});}catch(java.util.concurrent.RejectedExecutionException ignored){}}
   void persistPublicCatalogSources(){
   if(closing||destroyed)return;
   final ArrayList<Channel> liveSnapshot=new ArrayList<>(),vodSnapshot=new ArrayList<>();
   for(Channel c:openLiveChannels)if(c!=null&&c.description!=null&&c.description.contains("Catálogo gratuito")&&!c.description.startsWith("SUPER LATINO"))liveSnapshot.add(c);
   for(Channel c:vod)if(c!=null&&c.description!=null&&!c.description.startsWith("SUPER LATINO")&&(c.description.contains("Catálogo gratuito")||c.description.contains("VOD gratuito")))vodSnapshot.add(c);
   try{privateDisk.execute(()->{try{
    HashMap<String,ArrayList<Channel>> liveBySource=new HashMap<>(),movieBySource=new HashMap<>(),seriesBySource=new HashMap<>();
    for(Channel c:liveSnapshot)liveBySource.computeIfAbsent(c.description,k->new ArrayList<>()).add(c);
    for(Channel c:vodSnapshot){HashMap<String,ArrayList<Channel>> target="series".equals(c.kind)?seriesBySource:movieBySource;target.computeIfAbsent(c.description,k->new ArrayList<>()).add(c);}
    for(Map.Entry<String,ArrayList<Channel>> e:liveBySource.entrySet())catalogDb().replaceScopedKind("live","",e.getKey(),e.getValue());
    for(Map.Entry<String,ArrayList<Channel>> e:movieBySource.entrySet())catalogDb().replaceScopedKind("movie","",e.getKey(),e.getValue());
    for(Map.Entry<String,ArrayList<Channel>> e:seriesBySource.entrySet())catalogDb().replaceScopedKind("series","",e.getKey(),e.getValue());
   }catch(RuntimeException ignored){}});}catch(java.util.concurrent.RejectedExecutionException ignored){}
  }
  void persistSuperLatinoCatalogToSqlite(List<Channel> liveItems,List<Channel> vodItems){
   if(closing||destroyed)return;
   final ArrayList<Channel> live=new ArrayList<>(liveItems),movies=new ArrayList<>(),series=new ArrayList<>();
   for(Channel c:vodItems)if(c!=null){if("series".equals(c.kind))series.add(c);else if("movie".equals(c.kind))movies.add(c);}
   try{privateDisk.execute(()->{try{
    if(!live.isEmpty())catalogDb().replaceScopedKind("live","","SUPER LATINO · Catálogo gratuito",live);
    if(!movies.isEmpty())catalogDb().replaceScopedKind("movie","","SUPER LATINO · Catálogo gratuito",movies);
    if(!series.isEmpty())catalogDb().replaceScopedKind("series","","SUPER LATINO · Catálogo gratuito",series);
   }catch(RuntimeException ignored){}});}catch(java.util.concurrent.RejectedExecutionException ignored){}
  }
  void clearDirectoryContents(File directory){if(directory==null||!directory.exists())return;File[] children=directory.listFiles();if(children==null)return;for(File child:children){if(child.isDirectory())clearDirectoryContents(child);try{child.delete();}catch(RuntimeException ignored){}}}
  void clearPlaybackTemporaryCache(){clearDirectoryContents(getCacheDir());try{clearDirectoryContents(getExternalCacheDir());}catch(RuntimeException ignored){}}
  void persistVodCatalog(){final ArrayList<Channel> movies=new ArrayList<>(),series=new ArrayList<>();for(Channel c:vod){if(c.kind.equals("movie"))movies.add(c);else if(c.kind.equals("series"))series.add(c);}try{privateDisk.execute(()->{try{catalogDb().mergeKind("movie",movies);catalogDb().mergeKind("series",series);}catch(RuntimeException ignored){}});}catch(java.util.concurrent.RejectedExecutionException ignored){}}
 void saveLiveCache(){saveLiveCache(null);}
 void saveLiveCache(Runnable onSaved){final ArrayList<Channel> snapshot=new ArrayList<>(channels);addOfficialChannels(snapshot);for(int i=snapshot.size()-1;i>=0;i--)if(!"live".equals(snapshot.get(i).kind))snapshot.remove(i);LinkedHashMap<String,Channel> uniqueSnapshot=new LinkedHashMap<>();for(Channel c:snapshot)uniqueSnapshot.putIfAbsent(canonicalChannelUrl(c.url),c);snapshot.clear();snapshot.addAll(uniqueSnapshot.values());try{privateDisk.execute(()->{boolean saved=false;try{saved=catalogDb().mergeKind("live",snapshot);if(saved)getPreferences(0).edit().remove("live_catalog_v21").putBoolean("live_catalog_v21_migrated",true).commit();}catch(Exception ignored){}if(saved&&onSaved!=null)runOnUiThread(onSaved);});}catch(java.util.concurrent.RejectedExecutionException ignored){}}
 void savePlaybackForResume(Channel c){if(c==null||c.kind.equals("maussan")||MAUSSAN_URL.equals(c.url)||Xtream.isRef(c.url)){getPreferences(0).edit().putBoolean("resume_playback",false).apply();return;}getPreferences(0).edit().putBoolean("resume_playback",true).putString("resume_url",c.url).putString("resume_name",c.name).putString("resume_category",c.category).putString("resume_country",c.country).putString("resume_kind",c.kind).putString("resume_language",c.language).putString("resume_description",c.description).putString("resume_subtitle",c.subtitle).putString("resume_city",c.city).apply();}
 void restoreSavedPlayback(){android.content.SharedPreferences p=getPreferences(0);if(!p.getBoolean("resume_playback",false)||selected!=null||player==null)return;String kind=p.getString("resume_kind","live");if(kind.equals("radio")&&!getSharedPreferences("radio_playback",MODE_PRIVATE).getBoolean("playing",false))return;String url=p.getString("resume_url","");if(url.isEmpty())return;if(!kind.equals("live")&&!kind.equals("radio")&&!kind.equals("movie")&&!kind.equals("series"))return;Channel c=new Channel(p.getString("resume_name","Canal"),url,p.getString("resume_category","General"),p.getString("resume_country","Otros"),kind,p.getString("resume_language","other"),p.getString("resume_description",""),p.getString("resume_subtitle",""),p.getString("resume_city",""));boolean valid=kind.equals("radio")?isPlayableAudio(c):directMedia(url);if(!valid)return;catalogHandler.postDelayed(()->{if(!closing&&!destroyed&&selected==null&&player!=null){homeVisible=false;if(kind.equals("radio")){selected=c;refreshSelected();showChannelTitle();showSignal("♫ "+c.name+"\nRadio activa en segundo plano · Bluetooth disponible");resumeRadioServiceIfNeeded();refreshPip();}else play(c);}},350);}
 void readCachedCatalog(){cacheLoading=true;privateDisk.execute(()->{ArrayList<Channel> list=new ArrayList<>();ArrayList<Channel> dbMovies=new ArrayList<>(),dbSeries=new ArrayList<>(),dbRadio=new ArrayList<>();try{Channel maussan=new Channel("Maussan Televisión",MAUSSAN_URL,"Ciencia","mx","live","es","Señal oficial web","");ArrayList<Channel> pinned=new ArrayList<>();pinned.add(maussan);catalogDb().mergeKind("live",pinned);Channel cuautla=new Channel("Radio Cuautla Web","https://stream9.mexiserver.com/8332/stream","Música Variada","mx","radio","es","México TV · Catálogo gratuito de radio verificado","","Morelos","Cuautla","");ArrayList<Channel> radioPinned=new ArrayList<>();radioPinned.add(cuautla);catalogDb().mergeKind("radio",radioPinned);list.addAll(catalogDb().readKind("live",1000));dbMovies.addAll(catalogDb().readKind("movie",500));dbSeries.addAll(catalogDb().readKind("series",500));dbRadio.addAll(catalogDb().readKind("radio",500));}catch(Exception ignored){}if(!"1".equals(catalogDb().getSetting("legacy_live_migrated","0"))){
   final String legacyStage="Migración local · live_catalog_v21#stage:"+java.util.UUID.randomUUID();ArrayList<Channel> legacyBatch=new ArrayList<>(250);boolean imported=false;
   try{
    String raw=getPreferences(0).getString("live_catalog_v21","[]");
    try(android.util.JsonReader reader=new android.util.JsonReader(new StringReader(raw))){
     reader.beginArray();int read=0;
     while(reader.hasNext()&&read<70000&&!Thread.currentThread().isInterrupted()){
      String n="",u="",g="General",co="Otros",l="other";reader.beginObject();
      while(reader.hasNext()){String k=reader.nextName();if(reader.peek()!=android.util.JsonToken.STRING){reader.skipValue();continue;}String v=reader.nextString();switch(k){case "name":n=v;break;case "url":u=v;break;case "category":g=v;break;case "country":co=v;break;case "language":l=v;break;}}
      reader.endObject();read++;
      if(!n.isEmpty()&&!u.isEmpty()&&safeUrl(u)){legacyBatch.add(new Channel(n,u,g,co,"live",l,"Migración local",""));}
      if(legacyBatch.size()==250){if(!catalogDb().appendImportBatch("live","",legacyStage,legacyBatch))throw new IOException("No se pudo migrar un bloque local");legacyBatch.clear();}
     }
     reader.endArray();
    }
    if(!legacyBatch.isEmpty()&&!catalogDb().appendImportBatch("live","",legacyStage,legacyBatch))throw new IOException("No se pudo migrar el último bloque local");
    if(catalogDb().finishCatalogImports("",new String[]{"live"},new String[]{legacyStage},new String[]{"Migración local"})){catalogDb().putSetting("legacy_live_migrated","1");imported=true;}
   }catch(Exception ignored){if(!imported)catalogDb().discardCatalogImport("",new String[]{"live"},new String[]{legacyStage});}
   finally{legacyBatch.clear();}
  }
  // Leer catálogos persistidos en segundo plano para que Inicio no se congele.
  try{readFreeTvCache();readBbCanalesCache();readOpenLiveCache();readXtreamFreeCatalogCache();readCuautlaRadioCache();readOpenVodCache();readRadioCache();readFamelackRadioCache();readMexicoRadioCache();}catch(RuntimeException ignored){}
  runOnUiThread(()->{if(closing)return;cacheLoading=false;if(!list.isEmpty()){channels.clear();channels.addAll(list);}if(!dbRadio.isEmpty()){LinkedHashMap<String,Channel> mergedRadio=new LinkedHashMap<>();for(Channel c:dbRadio)mergedRadio.putIfAbsent(canonicalChannelUrl(c.url),c);for(Channel c:radioChannels)mergedRadio.putIfAbsent(canonicalChannelUrl(c.url),c);radioChannels.clear();radioChannels.addAll(mergedRadio.values());}if(!dbMovies.isEmpty()||!dbSeries.isEmpty()){ArrayList<Channel> legacyVod=new ArrayList<>(vod);LinkedHashMap<String,Channel> mergedVod=new LinkedHashMap<>();for(Channel c:dbMovies)mergedVod.putIfAbsent(canonicalChannelUrl(c.url),c);for(Channel c:dbSeries)mergedVod.putIfAbsent(canonicalChannelUrl(c.url),c);for(Channel c:legacyVod)mergedVod.putIfAbsent(canonicalChannelUrl(c.url),c);vod.clear();vod.addAll(mergedVod.values());}try{applyVod(getPreferences(0).getString("vod_catalog","{\"schema\":1,\"items\":[]}"));}catch(Exception ignored){}persistRadioCatalog();restoreSavedPlayback();persistPublicCatalogSources();ArrayList<Channel> favoriteItems=new ArrayList<>(channels);addOfficialChannels(favoriteItems);favoriteItems.addAll(openLiveChannels);favoriteItems.addAll(vod);upgradeFavoriteKeys(favoriteItems);refreshCategories();render();if(pendingCatalogRefresh){pendingCatalogRefresh=false;refreshCatalog(true);}else if(foreground&&xtActive==null){firstRefresh=false;boolean ready=getPreferences(0).getBoolean("free_catalog_ready_v2",false)||"1".equals(catalogDb().getSetting("free_catalog_ready","0"));if(!ready||catalogDb().countKind("live")==0){refreshCatalog();}refreshRadioCatalog(false);}});
 });}
 void cancelRetry(){if(nextTask!=null)catalogHandler.removeCallbacks(nextTask);nextTask=null;if(retryTask!=null)catalogHandler.removeCallbacks(retryTask);if(timeoutTask!=null)catalogHandler.removeCallbacks(timeoutTask);retryTask=null;timeoutTask=null;}
 void armTimeout(){if(timeoutTask!=null)catalogHandler.removeCallbacks(timeoutTask);final int token=generation;timeoutTask=()->{if(token==generation&&!closing&&player!=null&&player.getPlaybackState()==Player.STATE_BUFFERING){player.stop();if(selected!=null&&Xtream.isRef(selected.url)&&xtAlternative())return;signalLost();}};catalogHandler.postDelayed(timeoutTask,45000);}
 int xtHttpStatus(PlaybackException error){for(Throwable t=error;t!=null;t=t.getCause())if(t instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)return ((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)t).responseCode;return 0;}
 boolean xtAlternative(){if(selected==null||xtActive==null||xtActive.format.equals("m3u")||selected.url.contains("/playlist/")||!Xtream.isRef(selected.url)||!selected.kind.equals("live")||xtTriedAlternative||xtPlayingFormat.isEmpty())return false;String next=xtPlayingFormat.equals("ts")?"m3u8":"ts";if((next.equals("ts")&&!xtAllowTs)||(next.equals("m3u8")&&!xtAllowHls))return false;try{String url=Xtream.streamUrl(xtActive,selected.url,next);xtTriedAlternative=true;xtPlayingFormat=next;cancelRetry();generation++;retries=0;showSignal("Probando "+(next.equals("ts")?"MPEG-TS":"HLS")+"…");MediaItem.Builder item=new MediaItem.Builder().setUri(url);if(next.equals("m3u8"))item.setMimeType(MimeTypes.APPLICATION_M3U8);player.setMediaItem(item.build());applyVideoLimit();player.prepare();player.play();return true;}catch(Exception ignored){return false;}}
 void xtPlaybackError(PlaybackException error){int code=xtHttpStatus(error);String detail=code==0?error.getErrorCodeName():"HTTP "+code;xtDiagnostic=detail;cancelRetry();
  if(code==401||code==403){showUnavailable(detail+" · Acceso rechazado",false);return;}if(code==429||code==456||code==458||code==459){signalLost();return;}
  if(code==0||code==400||code==404||code==405||code==415||code==422||code>=500){if(code!=0||error.errorCode!=PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED&&error.errorCode!=PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT){if(xtAlternative())return;}}
  boolean networkError=code==0&&(error.errorCode==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED||error.errorCode==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT||error.errorCode==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED);if(networkError){signalLost();return;}
  boolean eligible=SignalHealth.channelHttpFailure(code);if(eligible&&retries>=3)markSignalFailed();signalLost();
 }
 void signalLost(){
  if(closing||selected==null||player==null)return;
  if(retryTask!=null)return;
  if(Xtream.isRef(selected.url)&&xtAlternative())return;
  if(retries>=12){showUnavailable("Señal inestable · se mantiene la reconexión automática",false);}
  int attempt=Math.min(12,++retries);long delay=Math.min(60000L,4000L*(1L<<Math.min(4,attempt-1)));showUnavailable("Señal inestable · reconexión automática "+attempt+"/12…",false);final int token=generation;
  retryTask=()->{retryTask=null;if(token==generation&&!closing&&player!=null){showSignal("Reconectando señal…");try{player.seekToDefaultPosition();player.prepare();player.play();}catch(RuntimeException e){signalLost();}}};catalogHandler.postDelayed(retryTask,delay);
 }
 void stopRadioServiceOnly(){
   boolean radioActive=getSharedPreferences("radio_playback",MODE_PRIVATE).getBoolean("playing",false)||(selected!=null&&selected.kind.equals("radio"));
   if(!radioActive){if(radioStopButton!=null)radioStopButton.setVisibility(View.GONE);return;}
   android.content.Intent stop=new android.content.Intent(this,RadioPlaybackService.class).setAction(RadioPlaybackService.ACTION_STOP).putExtra(RadioPlaybackService.EXTRA_AUTH_TOKEN,radioServiceToken());
   try{startService(stop);}catch(Exception ignored){stopService(new android.content.Intent(this,RadioPlaybackService.class));}
   getSharedPreferences("radio_playback",MODE_PRIVATE).edit().putBoolean("playing",false).remove("url").remove("title").remove("resolved_url").apply();
   getPreferences(0).edit().putBoolean("resume_playback",false).apply();
   if(radioStopButton!=null)radioStopButton.setVisibility(View.GONE);
   if(selected!=null&&selected.kind.equals("radio")){selected=null;if(playingTitleOverlay!=null)playingTitleOverlay.setVisibility(View.GONE);}
   refreshSelected();refreshPip();
  }
  void stopRadioFromControls(){
  android.content.Intent stop=new android.content.Intent(this,RadioPlaybackService.class).setAction(RadioPlaybackService.ACTION_STOP).putExtra(RadioPlaybackService.EXTRA_AUTH_TOKEN,radioServiceToken());
  try{startService(stop);}catch(Exception ignored){stopService(new android.content.Intent(this,RadioPlaybackService.class));}
  getSharedPreferences("radio_playback",MODE_PRIVATE).edit().putBoolean("playing",false).remove("resume_playback").apply();
  if(selected!=null&&selected.kind.equals("radio"))selected=null;
  if(radioStopButton!=null)radioStopButton.setVisibility(View.GONE);
  if(playingTitleOverlay!=null)playingTitleOverlay.setVisibility(View.GONE);
  if(selected==null)showSignal("MÉXICO TV\\nSelecciona una estación de radio");
  refreshSelected();refreshPip();
 }

 void play(Channel c){
  if(closing||player==null)return;
  if(!"radio".equals(c.kind))stopRadioServiceOnly();
  if(!advancing)autoSteps=0;if(homeVisible){homeVisible=false;layoutMode();}if(selected!=null&&selected.url.equals(c.url)&&player.getPlaybackState()==Player.STATE_READY&&maussanWeb==null&&!c.kind.equals("radio")){player.play();return;}if(c.kind.equals("maussan")||MAUSSAN_URL.equals(c.url)){showMaussan(c);return;}if(Xtream.isRef(c.url)&&c.kind.equals("series")&&!c.url.contains("/playlist/")){showEpisodes(c);return;}String mediaUrl=c.url;if(Xtream.isRef(c.url)){try{if(xtActive==null)throw new IOException();mediaUrl=xtPlaylistMedia.containsKey(c.url)?xtPlaylistMedia.get(c.url):(c.url.contains("/playlist/")?catalogDb().readScopedMediaUrl(xtActive.id,c.url):Xtream.streamUrl(xtActive,c.url));if(mediaUrl==null)throw new IOException();}catch(Exception e){Toast.makeText(this,"Selecciona la lista Xtream correspondiente",Toast.LENGTH_SHORT).show();return;}}closeMaussan();if((c.kind.equals("live")&&!c.url.contains("/playlist/")&&!directMedia(mediaUrl))||(c.kind.equals("radio")&&!isPlayableAudio(c))){Toast.makeText(this,"La señal no tiene URL multimedia directa",Toast.LENGTH_SHORT).show();return;}
  cancelRetry();if(stablePlaybackReset!=null){catalogHandler.removeCallbacks(stablePlaybackReset);stablePlaybackReset=null;}generation++;retries=0;xtTriedAlternative=false;xtDiagnostic="";xtPlayingFormat=Xtream.isRef(c.url)&&xtActive!=null&&!xtActive.format.equals("m3u")&&!c.url.contains("/playlist/")&&c.kind.equals("live")?(c.url.endsWith(".ts")?"ts":"m3u8"):"";selected=c;savePlaybackForResume(c);refreshSelected();showChannelTitle();showSignal("Conectando…");
  if(c.kind.equals("radio")){
   pauseCatalogWorkForRadio();
   // Release video decoders and buffers before the dedicated radio player starts.
   try{player.stop();player.clearMediaItems();}catch(RuntimeException ignored){}
   video.setKeepScreenOn(false);
   android.content.Intent radioIntent=new android.content.Intent(this,RadioPlaybackService.class).setAction(RadioPlaybackService.ACTION_PLAY).putExtra(RadioPlaybackService.EXTRA_URL,mediaUrl).putExtra(RadioPlaybackService.EXTRA_TITLE,c.name).putExtra(RadioPlaybackService.EXTRA_AUTH_TOKEN,radioServiceToken());
   try{if(Build.VERSION.SDK_INT>=26)startForegroundService(radioIntent);else startService(radioIntent);showSignal("");if(playingTitleOverlay!=null){playingTitleOverlay.setText(c.name);playingTitleOverlay.setVisibility(View.VISIBLE);}if(radioStopButton!=null)radioStopButton.setVisibility(section.equals("Radio")&&!homeVisible&&!inPip()?View.VISIBLE:View.GONE);}catch(Exception e){if(radioStopButton!=null)radioStopButton.setVisibility(View.GONE);Toast.makeText(this,"No se pudo iniciar la radio en segundo plano",Toast.LENGTH_LONG).show();}
   refreshPip();return;
  }
  stopService(new android.content.Intent(this,RadioPlaybackService.class));
  player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
  MediaItem.Builder item=new MediaItem.Builder().setUri(mediaUrl);
  String lower=android.net.Uri.parse(mediaUrl).getPath();lower=lower==null?"":lower.toLowerCase(Locale.ROOT);
  if(lower.endsWith(".m3u8")||lower.endsWith(".m3u")||(Xtream.isRef(c.url)&&c.url.endsWith(".m3u8")))item.setMimeType(MimeTypes.APPLICATION_M3U8);else if(lower.endsWith(".mpd"))item.setMimeType(MimeTypes.APPLICATION_MPD);else if(lower.endsWith(".mp3"))item.setMimeType(MimeTypes.AUDIO_MPEG);else if(lower.endsWith(".aac"))item.setMimeType(MimeTypes.AUDIO_AAC);
  if(!c.subtitle.isEmpty()&&safeUrl(c.subtitle))item.setSubtitleConfigurations(Collections.singletonList(new MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(c.subtitle)).setMimeType((c.subtitle.toLowerCase(Locale.ROOT).endsWith(".srt")||c.subtitle.contains("trackformat=srt"))?MimeTypes.APPLICATION_SUBRIP:MimeTypes.TEXT_VTT).setLanguage("es").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()));
  player.setMediaItem(item.build());applyVideoLimit();player.prepare();player.play();if(castSession!=null)castSelected();refreshPip();
 }
 boolean splitLayout(){Configuration c=getResources().getConfiguration();return tvMode()||c.screenWidthDp>=720&&c.screenWidthDp>c.screenHeightDp;}
 PremiumBackground premiumBackground(){int warm=themeIndex==12?0xffc99042:themeIndex==15?0xffdfac58:themeIndex==13?0xff45a6ce:themeIndex==14?0xffd893a4:accent();return new PremiumBackground(bg(),accent(),warm);}
 LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 void detach(View v){if(v!=null&&v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);}
 void space(LinearLayout l,int h){l.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
 void retheme(View v){if(v instanceof Button)styleButton((Button)v,v.isSelected());if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)retheme(g.getChildAt(i));}}
 TextView heading(String label,int size){TextView t=text(label,size);t.setTypeface(null,android.graphics.Typeface.BOLD);return t;}
 Button homeTile(String glyph,String label,Runnable action,int height){Button b=button(glyph+"\n"+label);b.setSingleLine(false);b.setMaxLines(2);b.setGravity(Gravity.CENTER);b.setTextSize(wide()?16:13);b.setTypeface(null,android.graphics.Typeface.BOLD);b.setTextColor(0xffedf3ff);b.setContentDescription(label);b.setBackground(panel(surface(),0xff151d2c,16));b.setOnFocusChangeListener((v,focused)->b.setBackground(panel(focused?accent():surface(),focused?0xff27314b:0xff151d2c,16)));b.setOnClickListener(v->action.run());b.setLayoutParams(new LinearLayout.LayoutParams(0,dp(height),1));return b;}
 void tileTo(LinearLayout row,Button b,int height){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),1);p.setMargins(dp(5),dp(5),dp(5),dp(5));row.addView(b,p);}
 void buildHome(){
  homeScroll=new ScrollView(this);homeScroll.setFillViewport(true);home=vertical();home.setPadding(dp(14),dp(14),dp(14),dp(18));home.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);homeScroll.addView(home,new ScrollView.LayoutParams(-1,-2));shell.addView(homeScroll,new LinearLayout.LayoutParams(-1,-1));
  LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER);ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_mexico_tv);top.addView(logo,new LinearLayout.LayoutParams(dp(48),dp(48)));
  LinearLayout brand=vertical();brand.setGravity(Gravity.CENTER);TextView brandTitle=heading("México TV",26);brandTitle.setGravity(Gravity.CENTER);brand.addView(brandTitle);TextView studio=text("ENTRETENIMIENTO EN UN SOLO LUGAR",9);studio.setTextColor(0xffaebbd0);studio.setGravity(Gravity.CENTER);studio.setPadding(dp(2),0,0,0);brand.addView(studio);top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
  homeClock=heading("",wide()?23:17);homeClock.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);homeClock.setMinWidth(dp(76));homeClock.setSingleLine(true);top.addView(homeClock,new LinearLayout.LayoutParams(-2,-2));home.addView(top,new LinearLayout.LayoutParams(-1,-2));space(home,14);
  LinearLayout hero=vertical();hero.setPadding(dp(16),dp(14),dp(16),dp(14));hero.setBackground(panel(accent(),surface(),18));
  TextView eyebrow=text("TU CENTRO DE ENTRETENIMIENTO",10);eyebrow.setGravity(Gravity.CENTER);eyebrow.setTextColor(0xfff6dfaa);eyebrow.setTypeface(null,android.graphics.Typeface.BOLD);hero.addView(eyebrow);
  TextView heroTitle=heading("Todo lo que quieres ver",wide()?23:20);heroTitle.setGravity(Gravity.CENTER);heroTitle.setMaxLines(2);hero.addView(heroTitle);
  TextView heroSub=text("Televisión en vivo, películas, series, radio y tus listas personales.",12);heroSub.setGravity(Gravity.CENTER);heroSub.setTextColor(0xffd5deec);hero.addView(heroSub);
  LinearLayout statusRow=new LinearLayout(this);statusRow.setGravity(Gravity.CENTER_VERTICAL);homeAccount=text("● Catálogo gratuito",12);homeAccount.setMaxLines(1);statusRow.addView(homeAccount,new LinearLayout.LayoutParams(0,-2,1));homeCount=text("",11);homeCount.setGravity(Gravity.END);homeCount.setMaxLines(2);statusRow.addView(homeCount,new LinearLayout.LayoutParams(0,-2,1));hero.addView(statusRow,new LinearLayout.LayoutParams(-1,-2));home.addView(hero,new LinearLayout.LayoutParams(-1,-2));space(home,14);
  TextView sectionTitle=heading("EXPLORAR CONTENIDO",12);sectionTitle.setGravity(Gravity.CENTER);sectionTitle.setTextColor(0xffb8c6dc);home.addView(sectionTitle,new LinearLayout.LayoutParams(-1,-2));space(home,4);
  int h=wide()?108:96;Button tv=homeTile("▣","TV EN VIVO",()->openSection("TV en vivo",false),h);tv.setTag("home:TV");homeMovies=homeTile("▶","PELÍCULAS",()->openSection("Películas",false),h);homeSeries=homeTile("▤","SERIES",()->openSection("Series",false),h);homeRadio=homeTile("♫","RADIO",()->openSection("Radio",false),h);
  LinearLayout main=new LinearLayout(this);tileTo(main,tv,h);tileTo(main,homeMovies,h);if(wide()){tileTo(main,homeSeries,h);tileTo(main,homeRadio,h);home.addView(main,new LinearLayout.LayoutParams(-1,-2));}else{home.addView(main,new LinearLayout.LayoutParams(-1,-2));LinearLayout extra=new LinearLayout(this);tileTo(extra,homeSeries,h);tileTo(extra,homeRadio,h);home.addView(extra,new LinearLayout.LayoutParams(-1,-2));}
  space(home,12);TextView toolsTitle=heading("TU BIBLIOTECA Y HERRAMIENTAS",12);toolsTitle.setGravity(Gravity.CENTER);toolsTitle.setTextColor(0xffb8c6dc);home.addView(toolsTitle,new LinearLayout.LayoutParams(-1,-2));space(home,4);
  LinearLayout second=new LinearLayout(this);tileTo(second,homeTile("☰","CUENTAS",()->xtreamMenu(),62),62);tileTo(second,homeTile("★","FAVORITOS",()->openSection("Favoritos",true),62),62);tileTo(second,homeTile("⚙","AJUSTES",()->settingsDialog(),62),62);home.addView(second,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout timerRow=new LinearLayout(this);timerButton=homeTile("⏱","TEMPORIZADOR",()->showShutdownTimerDialog(),54);tileTo(timerRow,timerButton,54);home.addView(timerRow,new LinearLayout.LayoutParams(-1,-2));refreshShutdownTimerButton();
  LinearLayout last=new LinearLayout(this);tileTo(last,homeTile("↻","ACTUALIZAR",()->{if(xtActive!=null)refreshXtream(true);refreshCatalog(true);Toast.makeText(this,"Reconstruyendo catálogo",Toast.LENGTH_SHORT).show();},52),52);tileTo(last,homeTile("⏻","SALIR",()->confirmExit(),52),52);home.addView(last,new LinearLayout.LayoutParams(-1,-2));
  space(home,10);LinearLayout cinema=vertical();cinema.setGravity(Gravity.CENTER);cinema.setPadding(dp(14),dp(12),dp(14),dp(12));cinema.setBackground(panel(surface(),bg(),14));TextView cineTitle=heading("CINE WEB",14);cineTitle.setGravity(Gravity.CENTER);cinema.addView(cineTitle,new LinearLayout.LayoutParams(-1,-2));TextView cineSub=text("Plataformas de cine, televisión y entretenimiento.",11);cineSub.setGravity(Gravity.CENTER);cineSub.setTextColor(0xffb5c4da);cinema.addView(cineSub,new LinearLayout.LayoutParams(-1,-2));Button cineButton=button("ABRIR CINE WEB  ›");cineButton.setOnClickListener(v->openCineWeb());cinema.addView(cineButton,new LinearLayout.LayoutParams(-1,dp(44)));home.addView(cinema,new LinearLayout.LayoutParams(-1,-2));space(home,8);LinearLayout sports=vertical();sports.setGravity(Gravity.CENTER);sports.setPadding(dp(14),dp(12),dp(14),dp(12));sports.setBackground(panel(surface(),bg(),14));TextView sportsTitle=heading("DEPORTES WEB",14);sportsTitle.setGravity(Gravity.CENTER);sports.addView(sportsTitle,new LinearLayout.LayoutParams(-1,-2));TextView sportsSub=text("Portales deportivos en un navegador integrado con controles para TV.",11);sportsSub.setGravity(Gravity.CENTER);sportsSub.setTextColor(0xffb5c4da);sports.addView(sportsSub,new LinearLayout.LayoutParams(-1,-2));Button sportsButton=button("ABRIR DEPORTES WEB  ›");sportsButton.setOnClickListener(v->openSportsWeb());sports.addView(sportsButton,new LinearLayout.LayoutParams(-1,dp(44)));home.addView(sports,new LinearLayout.LayoutParams(-1,-2));refreshHome();
 }
 void refreshHome(){if(homeAccount==null)return;homeAccount.setText(xtActive==null?"● Catálogo gratuito":"● Lista activa · "+xtActive.name);homeCount.setText(xtActive==null?"Televisión pública · Elige una sección":"TV: "+xtLiveCount+"  ·  Películas y series: "+(xtMovieCount+xtSeriesCount)+(xtBusy?"  ·  Cargando…":""));if(homeMovies!=null)homeMovies.setVisibility(hasVod("movie")?View.VISIBLE:View.GONE);if(homeSeries!=null)homeSeries.setVisibility(hasVod("series")?View.VISIBLE:View.GONE);if(homeRadio!=null)homeRadio.setVisibility(View.VISIBLE);if(railMovies!=null)railMovies.setVisibility(hasVod("movie")?View.VISIBLE:View.GONE);if(railSeries!=null)railSeries.setVisibility(hasVod("series")?View.VISIBLE:View.GONE);}
 void focusHome(){if(home==null)return;View tv=home.findViewWithTag("home:TV");if(tv!=null)tv.requestFocus();}
 void showHome(){if(closing)return;homeVisible=true;fullscreen=false;if(maussanWeb!=null){closeMaussan();selected=null;showSignal("MÉXICO TV\nSelecciona un canal");}cancelRetry();viewGeneration++;if(viewTask!=null)viewTask.cancel(true);focusAfterRender=false;refreshSelected();layoutMode();refreshHome();if(tvMode())focusHome();refreshPip();}
 void openCineWeb(){openWebHub(false);}
 void openSportsWeb(){openWebHub(true);}
 void openWebHub(boolean sports){if(closing||destroyed||inPip())return;String[] names=sports?CineWebActivity.sportsMenuNames():CineWebActivity.menuNames(),descriptions=sports?CineWebActivity.sportsMenuDescriptions():CineWebActivity.menuDescriptions();int[] icons=sports?CineWebActivity.sportsMenuIcons():CineWebActivity.menuIcons();android.widget.ScrollView sc=new android.widget.ScrollView(this);LinearLayout content=vertical();content.setPadding(dp(14),dp(8),dp(14),dp(12));TextView intro=text(sports?"Accesos deportivos web. Son páginas externas; revisa sus permisos y condiciones de transmisión.":"Tus plataformas de cine, televisión y navegación web en un solo lugar.",13);intro.setTextColor(0xffb9c5dc);intro.setPadding(dp(4),0,dp(4),dp(10));content.addView(intro);android.widget.GridLayout grid=new android.widget.GridLayout(this);grid.setColumnCount(2);grid.setUseDefaultMargins(false);final AlertDialog[] holder=new AlertDialog[1];for(int i=0;i<names.length;i++){final int index=i;LinearLayout card=vertical();card.setGravity(Gravity.CENTER);card.setPadding(dp(8),dp(9),dp(8),dp(9));android.graphics.drawable.GradientDrawable cardBg=panel(surface(),0xff171d30,14);cardBg.setStroke(dp(1),0x665d6b8a);card.setBackground(cardBg);ImageView icon=new ImageView(this);icon.setImageResource(icons[i]);icon.setColorFilter(0xffffd36a);icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);card.addView(icon,new LinearLayout.LayoutParams(-1,dp(24)));TextView title=heading(names[i],wide()?15:13);title.setTextColor(0xffffffff);title.setGravity(Gravity.CENTER);title.setMaxLines(2);title.setMinHeight(dp(32));card.addView(title,new LinearLayout.LayoutParams(-1,dp(42)));TextView detail=text(descriptions[i],11);detail.setGravity(Gravity.CENTER);detail.setTextColor(0xffb9c5dc);detail.setMaxLines(2);card.addView(detail,new LinearLayout.LayoutParams(-1,dp(44)));card.setFocusable(true);card.setClickable(true);card.setOnFocusChangeListener((v,focused)->v.setBackground(panel(focused?accent():surface(),focused?0xff27314b:0xff171d30,14)));card.setOnClickListener(v->{if(holder[0]!=null)holder[0].dismiss();launchWebPlatform(index,sports);});android.widget.GridLayout.LayoutParams lp=new android.widget.GridLayout.LayoutParams();lp.width=0;lp.height=dp(132);lp.columnSpec=android.widget.GridLayout.spec(i%2,1,1f);lp.rowSpec=android.widget.GridLayout.spec(i/2);lp.setMargins(dp(4),dp(4),dp(4),dp(4));grid.addView(card,lp);}content.addView(grid);sc.addView(content);AlertDialog dialog=new AlertDialog.Builder(this).setTitle((sports?"DEPORTES WEB":"CINE WEB")+"  ·  MÉXICO TV").setView(sc).setNegativeButton("Volver",null).create();holder[0]=dialog;dialog.setOnShowListener(d->{if(tvMode()&&grid.getChildCount()>0)grid.getChildAt(0).requestFocus();});dialog.show();}
void launchCinePlatform(int platform){launchWebPlatform(platform,false);}
 void launchWebPlatform(int platform,boolean sports){if(closing||destroyed||inPip())return;try{cancelRetry();generation++;closeMaussan();refreshSelected();refreshPip();startActivity(new android.content.Intent(this,CineWebActivity.class).putExtra("platform",platform).putExtra("sports",sports));}catch(RuntimeException e){Toast.makeText(this,"No se pudo abrir "+(sports?"Deportes Web":"Cine Web"),Toast.LENGTH_LONG).show();}}
 void openSection(String value,boolean favoritesOnly){if(closing)return;if(value.equals("Películas")&&!hasVod("movie")||value.equals("Series")&&!hasVod("series")){Toast.makeText(this,"No hay contenido en esta sección",Toast.LENGTH_SHORT).show();return;}homeVisible=false;section=value;refreshSelected();country="Todos";category="Todos";selectedCity="Todos";only=favoritesOnly;limit=60;search.setText("");layoutMode();refreshCategories();render();if(tvMode())focusAfterRender=true;}
 Button railButton(String label,String glyph,Runnable action){Button b=button(glyph+"\n"+label);b.setSingleLine(false);b.setMaxLines(2);b.setTextSize(12);b.setTag("rail:"+label);b.setContentDescription(label);b.setOnClickListener(v->action.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.setMargins(0,dp(2),0,dp(2));rail.addView(b,p);return b;}
 void layoutFilters(boolean stacked){filters.setOrientation(stacked?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);for(int i=0;i<filters.getChildCount();i++){View v=filters.getChildAt(i);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(stacked?-1:0,dp(stacked?34:42),stacked?0:(i<4?1.0f:.48f));p.setMargins(dp(2),dp(2),dp(2),dp(2));v.setLayoutParams(p);}}
 void buildBrowser(int mode){
  detach(stage);detach(filters);detach(scroll);detach(tabs);root.removeAllViews();browserClock=null;presentationMode=mode;categorySignature="";rail=null;railMovies=null;railSeries=null;categoryRows=null;previewTitle=null;previewFavorite=null;listTitle=null;
  if(mode==2){root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));return;}
  LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);Button start=button("⌂ Inicio");start.setContentDescription("Volver al inicio");start.setOnClickListener(v->showHome());top.addView(start,new LinearLayout.LayoutParams(dp(88),dp(36)));TextView title=heading("México TV",20);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));Button accounts=button("Cuentas");accounts.setOnClickListener(v->xtreamMenu());top.addView(accounts,new LinearLayout.LayoutParams(dp(82),dp(36)));browserClock=heading(new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()),16);browserClock.setSingleLine(true);browserClock.setGravity(Gravity.CENTER);top.addView(browserClock,new LinearLayout.LayoutParams(dp(80),dp(36)));root.addView(top,new LinearLayout.LayoutParams(-1,-2));
  if(mode==0){layoutFilters(false);root.addView(stage,new LinearLayout.LayoutParams(-1,dp(videoHeight())));root.addView(filters,new LinearLayout.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));root.addView(tabs,new LinearLayout.LayoutParams(-1,-2));return;}
  browser=new LinearLayout(this);root.addView(browser,new LinearLayout.LayoutParams(-1,0,1));rail=vertical();rail.setPadding(dp(3),0,dp(3),0);ScrollView railScroll=new ScrollView(this);railScroll.setFillViewport(false);railScroll.addView(rail,new ScrollView.LayoutParams(-1,-2));browser.addView(railScroll,new LinearLayout.LayoutParams(dp(77),-1));railHome=railButton("Inicio","⌂",()->showHome());railButton("TV","▣",()->openSection("TV en vivo",false));railButton("Radio","♫",()->openSection("Radio",false));railMovies=railButton("Películas","▶",()->openSection("Películas",false));railSeries=railButton("Series","▤",()->openSection("Series",false));railButton("Favoritos","★",()->openSection("Favoritos",true));railButton("Cine web","▶",()->openCineWeb());railButton("Cuentas","☰",()->xtreamMenu());railButton("Ajustes","⚙",()->settingsDialog());railButton("Salir","⏻",()->confirmExit());
  categoryColumn=vertical();categoryColumn.setPadding(dp(3),0,dp(3),0);categoryColumn.addView(heading("Categorías",16));layoutFilters(true); // Compact source, country and category controls; independent scrolling below.
  categoryColumn.addView(filters,new LinearLayout.LayoutParams(-1,-2));ScrollView catScroll=new ScrollView(this);categoryRows=vertical();catScroll.addView(categoryRows,new ScrollView.LayoutParams(-1,-2));categoryColumn.addView(catScroll,new LinearLayout.LayoutParams(-1,0,1));browser.addView(categoryColumn,new LinearLayout.LayoutParams(0,-1,1.0f));
  LinearLayout list=vertical();list.setPadding(dp(4),0,dp(4),0);listTitle=heading(section,16);list.addView(listTitle);list.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));browser.addView(list,new LinearLayout.LayoutParams(0,-1,1.35f));
  preview=vertical();preview.setPadding(dp(5),dp(3),dp(5),dp(4));int available=getResources().getConfiguration().screenWidthDp-100;int height=Math.max(100,Math.min((int)(available*.43*9/16),(int)(getResources().getConfiguration().screenHeightDp*.48)));preview.addView(stage,new LinearLayout.LayoutParams(-1,dp(height)));previewTitle=heading("Selecciona un canal",19);previewTitle.setMaxLines(2);preview.addView(previewTitle);LinearLayout actions=new LinearLayout(this);previewFavorite=button("☆ Favorito");previewFavorite.setOnClickListener(v->toggleFavorite(selected));addButton(actions,previewFavorite,1,42);Button screen=button("⛶ Completa");screen.setOnClickListener(v->toggle());addButton(actions,screen,1,42);preview.addView(actions);previewInfo=text("Elige una señal de tu catálogo.",13);previewInfo.setMaxLines(6);ScrollView detail=new ScrollView(this);LinearLayout detailContent=vertical();detailContent.addView(previewInfo);detailContent.addView(text("Programación: disponible cuando se integre una guía compatible.",11));detail.addView(detailContent,new ScrollView.LayoutParams(-1,-2));preview.addView(detail,new LinearLayout.LayoutParams(-1,0,1));browser.addView(preview,new LinearLayout.LayoutParams(0,-1,1.95f));refreshHome();refreshSelected();
 }
 void updateCategoryPanel(Map<String,Integer> counts,int allCount,int favCount){if(categoryRows==null)return;String signature=category+"|"+only+"|"+allCount+"|"+favCount+"|"+counts.toString();if(signature.equals(categorySignature))return;categorySignature=signature;View old=getCurrentFocus();Object tag=old==null?null:old.getTag();categoryRows.removeAllViews();categoryItem("Todos",allCount,false);categoryItem("Favoritos",favCount,true);int n=0;for(Map.Entry<String,Integer> e:counts.entrySet()){if(e.getKey().isEmpty()||e.getKey().equals("Todos"))continue;if(n++>=80)break;categoryItem(e.getKey(),e.getValue(),false);}if(counts.size()>80){Button more=button("Más categorías…");more.setOnClickListener(v->chooseCategory());categoryRows.addView(more,new LinearLayout.LayoutParams(-1,dp(tvMode()?34:38)));}if(tag instanceof String&&((String)tag).startsWith("cat:")){View target=categoryRows.findViewWithTag(tag);if(target!=null)target.requestFocus();}}
 void categoryItem(String group,int count,boolean favorite){Button b=button(group+"  ·  "+count);b.setTag("cat:"+group);b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);b.setPadding(dp(8),0,dp(5),0);styleButton(b,favorite?only:!only&&category.equals(group));b.setOnClickListener(v->{category=favorite?"Todos":group;if(section.equals("Radio"))country="Todos";only=favorite;limit=60;refreshCategories();render();});categoryRows.addView(b,new LinearLayout.LayoutParams(-1,dp(tvMode()?34:38)));}
 void addListRow(Channel c,boolean movie){LinearLayout tile=new LinearLayout(this);tile.setGravity(Gravity.CENTER_VERTICAL);tile.setPadding(dp(7),0,dp(5),0);tile.setFocusable(true);tile.setClickable(true);tile.setTag("item:"+c.url);tile.setDescendantFocusability(tvMode()?ViewGroup.FOCUS_BLOCK_DESCENDANTS:ViewGroup.FOCUS_AFTER_DESCENDANTS);TextView art=text(movie?"▶":"▣",14);art.setPadding(0,0,dp(5),0);art.setTag("art");art.setContentDescription(movie?"Película o serie":"Televisión");tile.addView(art,new LinearLayout.LayoutParams(dp(28),-2));TextView title=text(c.name,13);title.setTag("title");title.setPadding(0,0,0,0);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);tile.addView(title,new LinearLayout.LayoutParams(0,-2,1));Button star=button(isFavorite(c)?"★":"☆");star.setTag("item:star:"+c.url);star.setContentDescription(favoriteLabel(c)+" · "+c.name);star.setFocusable(true);star.setOnFocusChangeListener((v,focused)->styleButton(star,focused));star.setOnClickListener(v->toggleFavorite(c));tile.addView(star,new LinearLayout.LayoutParams(dp(34),dp(32)));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(tvMode()?42:48));lp.setMargins(0,dp(2),0,dp(2));rows.addView(tile,lp);tiles.put(c.url,tile);styleChannel(tile,c.url,false);tile.setOnFocusChangeListener((v,focus)->styleChannel(tile,c.url,focus));tile.setOnClickListener(v->play(c));tile.setOnLongClickListener(v->{toggleFavorite(c);return true;});}
 void toggle(){homeVisible=false;fullscreen=!fullscreen;if(!tvMode())setRequestedOrientation(fullscreen?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);layoutMode();if(fullscreen)showChannelTitle();}
 void layoutMode(){
  if(closing||destroyed||stage==null||filters==null||tabs==null)return;boolean floating=inPip(),compact=fullscreen||floating;int mode=compact?2:splitLayout()?1:0;if(presentationMode!=mode){buildBrowser(mode);if(mode!=2){refreshCategories();render();}}if(homeScroll!=null)homeScroll.setVisibility(homeVisible&&!compact?View.VISIBLE:View.GONE);root.setVisibility(homeVisible&&!compact?View.GONE:View.VISIBLE);bar.setVisibility(floating?View.GONE:View.VISIBLE);pip.setVisibility(!floating&&maussanWeb==null&&supportsPip()?View.VISIBLE:View.GONE);
  full.setContentDescription(fullscreen?"Salir de pantalla completa":"Pantalla completa");if(nextSignal!=null&&floating)nextSignal.setVisibility(View.GONE);if(mode==0)stage.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(videoHeight())));if(mode==1&&previewTitle!=null){int available=getResources().getConfiguration().screenWidthDp-100;stage.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(Math.max(100,Math.min((int)(available*.43*9/16),(int)(getResources().getConfiguration().screenHeightDp*.48))))));}
  video.setUseController(!floating);pip.setVisibility(!floating&&maussanWeb==null&&supportsPip()?View.VISIBLE:View.GONE);if(floating&&isAudioOnlySelection())updatePipAudioOverlay();else signalOverlay.setVisibility(!floating&&signalOverlay.length()>0?View.VISIBLE:View.GONE);
  if(Build.VERSION.SDK_INT>=30){WindowInsetsController controller=getWindow().getInsetsController();if(controller!=null){if(fullscreen&&!floating){controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);controller.hide(WindowInsets.Type.systemBars());}else controller.show(WindowInsets.Type.systemBars());}shell.requestApplyInsets();}
  else {getWindow().getDecorView().setSystemUiVisibility(fullscreen&&!floating?5894:0);shell.setPadding(compact?0:dp(5),compact?0:dp(5),compact?0:dp(5),compact?0:dp(5));}
 }
 boolean canFloat(){if(homeVisible||closing||maussanWeb!=null||!supportsPip()||selected==null)return false;if(selected.kind.equals("radio"))return getSharedPreferences("radio_playback",MODE_PRIVATE).getBoolean("playing",false)||getPreferences(0).getBoolean("resume_playback",false);return player!=null&&player.getPlayWhenReady()&&player.getPlayerError()==null&&player.getPlaybackState()!=Player.STATE_ENDED&&player.getPlaybackState()!=Player.STATE_IDLE;}
 @androidx.annotation.RequiresApi(26) PictureInPictureParams pipParams(){
  PictureInPictureParams.Builder b=new PictureInPictureParams.Builder().setAspectRatio(new Rational(16,9));
  Rect bounds=new Rect();if(stage.getGlobalVisibleRect(bounds))b.setSourceRectHint(bounds);
  if(Build.VERSION.SDK_INT>=31)b.setAutoEnterEnabled(autoPip&&canFloat());if(Build.VERSION.SDK_INT>=33&&selected!=null)b.setTitle(selected.name);
  return b.build();
 }
 void refreshPip(){if(Build.VERSION.SDK_INT>=26&&!closing&&!destroyed&&supportsPip()&&!inPip()&&video!=null)try{setPictureInPictureParams(pipParams());}catch(RuntimeException ignored){}}
 boolean enterFloating(){if(Build.VERSION.SDK_INT<26||!canFloat())return false;try{return enterPictureInPictureMode(pipParams());}catch(RuntimeException e){return false;}}
 @Override public void onUserLeaveHint(){super.onUserLeaveHint();if(Build.VERSION.SDK_INT<31&&autoPip&&supportsPip()&&!inPip())enterFloating();}
 @Override public void onPictureInPictureModeChanged(boolean active,Configuration config){super.onPictureInPictureModeChanged(active,config);if(closing||destroyed)return;if(pipExitTask!=null){catalogHandler.removeCallbacks(pipExitTask);pipExitTask=null;}if(active){if(nextTask!=null){catalogHandler.removeCallbacks(nextTask);nextTask=null;}viewGeneration++;if(viewTask!=null)viewTask.cancel(true);}layoutMode();applyVideoLimit();if(active)updatePipAudioOverlay();else{showSignal("");render();refreshPip();pipExitTask=()->{pipExitTask=null;if(!closing&&!destroyed&&!inPip()&&!foreground&&!isFinishing())closeApp();};catalogHandler.postDelayed(pipExitTask,700L);}}
 @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);layoutMode();render();}
 @Override public void onBackPressed(){if(fullscreen)toggle();else if(!homeVisible)showHome();else confirmExit();}
 @Override protected void onStart(){super.onStart();foreground=true;restoreShutdownTimer();if(closing)return;catalogHandler.removeCallbacks(tickClock);catalogHandler.post(tickClock);catalogHandler.removeCallbacks(autoRefresh);catalogHandler.postDelayed(autoRefresh,REFRESH_MS);updateKeepScreenOn();resumeRadioServiceIfNeeded();if(xtActive!=null){if(!xtRestored)restorePrivateCatalog();else if(xtLast==0||System.currentTimeMillis()-xtLast>REFRESH_MS)refreshXtream(false);}if(!cacheLoading&&!closing&&(firstRefresh||System.currentTimeMillis()-getPreferences(0).getLong("catalog_updated",0)>REFRESH_MS)){firstRefresh=false;if(freeTvChannels.isEmpty()||channels.size()<baseChannels.size()+10||System.currentTimeMillis()-getPreferences(0).getLong("catalog_updated",0)>REFRESH_MS)refreshCatalog();}refreshRadioCatalog(false);resumePlaybackIfNeeded();}
 @Override protected void onStop(){super.onStop();if(isFinishing()&&!closing){closeApp();return;}foreground=false;catalogHandler.removeCallbacks(tickClock);catalogHandler.removeCallbacks(autoRefresh);updateKeepScreenOn();if(closing||destroyed||inPip())return;pauseForegroundWork();android.os.PowerManager pm=(android.os.PowerManager)getSystemService(POWER_SERVICE);boolean screenOff=pm!=null&&!pm.isInteractive();if(maussanWeb!=null&&!screenOff){closeMaussan();selected=null;refreshSelected();showSignal("MÉXICO TV\nSelecciona un canal");}if(player!=null){cancelRetry();wasPlaying=player.getPlayWhenReady();if(!screenOff)player.pause();refreshPip();}}
 void pauseForegroundWork(){
  java.util.concurrent.Future<?> task=catalogTask;if(task!=null&&!task.isDone())task.cancel(true);
  task=xtTask;if(task!=null&&!task.isDone())task.cancel(true);
  task=radioTask;if(task!=null&&!task.isDone())task.cancel(true);
  task=databasePageTask;if(task!=null&&!task.isDone())task.cancel(true);
  task=viewTask;if(task!=null&&!task.isDone())task.cancel(true);
  java.net.HttpURLConnection connection=activeConnection;if(connection!=null)connection.disconnect();
  connection=activeRadioConnection;if(connection!=null)connection.disconnect();PrivateHttp.cancelActiveRequests();
  loading=false;forceCatalogRefresh=false;pendingCatalogRefresh=false;
  xtBusy=false;xtStage="";radioCatalogLoading=false;forceRadioCatalogRefresh=false;pendingRadioCatalogRefresh=false;
  databasePageLoading=false;viewGeneration++;
  if(searchUpdateTask!=null){searchHandler.removeCallbacks(searchUpdateTask);searchUpdateTask=null;}
  searchHandler.removeCallbacksAndMessages(null);cancelRetry();
  if(titleHideTask!=null){catalogHandler.removeCallbacks(titleHideTask);titleHideTask=null;}
  if(stablePlaybackReset!=null){catalogHandler.removeCallbacks(stablePlaybackReset);stablePlaybackReset=null;}
  if(catalogPreparationDialog!=null){catalogPreparationDialog.dismiss();catalogPreparationDialog=null;}
  artworkLoader.getQueue().clear();artworkLoader.purge();for(java.net.HttpURLConnection artworkConnection:new java.util.HashSet<>(activeArtworkConnections))artworkConnection.disconnect();artworkTargets.clear();
 }
 void resumeRadioServiceIfNeeded(){if(closing||destroyed)return;android.content.SharedPreferences prefs=getSharedPreferences("radio_playback",MODE_PRIVATE);if(!prefs.getBoolean("playing",false))return;String url=prefs.getString("url",""),title=prefs.getString("title","Radio");if(url==null||url.isEmpty())return;android.content.Intent intent=new android.content.Intent(this,RadioPlaybackService.class).setAction(RadioPlaybackService.ACTION_RESUME).putExtra(RadioPlaybackService.EXTRA_AUTH_TOKEN,radioServiceToken()).putExtra(RadioPlaybackService.EXTRA_URL,url).putExtra(RadioPlaybackService.EXTRA_TITLE,title);try{if(Build.VERSION.SDK_INT>=26)startForegroundService(intent);else startService(intent);}catch(RuntimeException ignored){}}
 void resumePlaybackIfNeeded(){if(!closing&&!destroyed&&player!=null&&wasPlaying){wasPlaying=false;if(player.getPlaybackState()==Player.STATE_IDLE||player.getPlaybackState()==Player.STATE_ENDED)player.prepare();player.play();if(player.getPlaybackState()==Player.STATE_BUFFERING)armTimeout();}}
 @Override protected void onResume(){super.onResume();if(pipExitTask!=null){catalogHandler.removeCallbacks(pipExitTask);pipExitTask=null;}if(closing||destroyed)return;foreground=true;updateKeepScreenOn();resumeRadioServiceIfNeeded();resumePlaybackIfNeeded();layoutMode();refreshPip();}
 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus&&!inPip()&&!closing&&!destroyed){layoutMode();refreshPip();}}
 void releaseResources(){releaseResources(false);}
 void releaseResources(boolean stopRadio){
  if(closing)return;closing=true;
  java.util.concurrent.Future<?> task=catalogTask;if(task!=null)task.cancel(true);
  task=xtTask;if(task!=null)task.cancel(true);
  task=radioTask;if(task!=null)task.cancel(true);
  task=databasePageTask;if(task!=null)task.cancel(true);
  task=viewTask;if(task!=null)task.cancel(true);
  java.net.HttpURLConnection connection=activeConnection;if(connection!=null)connection.disconnect();
  connection=activeRadioConnection;if(connection!=null)connection.disconnect();PrivateHttp.cancelActiveRequests();
  if(stopRadio){stopService(new android.content.Intent(this,RadioPlaybackService.class));getSharedPreferences("radio_playback",MODE_PRIVATE).edit().clear().apply();PRIVATE_ART_CACHE.evictAll();}
  closeMaussan();cancelRetry();catalogHandler.removeCallbacksAndMessages(null);searchHandler.removeCallbacksAndMessages(null);
  if(catalogPreparationDialog!=null){catalogPreparationDialog.dismiss();catalogPreparationDialog=null;}
  generation++;viewGeneration++;selected=null;wasPlaying=false;
  loader.shutdownNow();radioLoader.shutdownNow();xtLoader.shutdownNow();privateValidation.shutdownNow();viewLoader.shutdownNow();artworkLoader.getQueue().clear();artworkLoader.shutdownNow();for(java.net.HttpURLConnection artworkConnection:new java.util.HashSet<>(activeArtworkConnections))artworkConnection.disconnect();artworkTargets.clear();privateDisk.shutdownNow();
  if(castContext!=null)try{castContext.getSessionManager().removeSessionManagerListener(castSessionListener,CastSession.class);}catch(RuntimeException ignored){}
  detachCastRemote(castSession);castSession=null;if(dlnaManager!=null){dlnaManager.close();dlnaManager=null;}
  if(player!=null){video.setPlayer(null);player.release();player=null;}
  if(stopRadio)clearPlaybackTemporaryCache();if(video!=null)video.setKeepScreenOn(false);
 }
 void refreshShutdownTimerButton(){if(timerButton==null)return;long end=getPreferences(0).getLong("timer_shutdown_at",0L);timerButton.setText(end>System.currentTimeMillis()?"⏱  TEMPORIZADOR ACTIVO":"⏱  TEMPORIZADOR");}
 void activateShutdownTimer(long durationMs){if(durationMs<60000L)return;shutdownAtMs=System.currentTimeMillis()+durationMs;getPreferences(0).edit().putLong("timer_shutdown_at",shutdownAtMs).apply();catalogHandler.removeCallbacks(shutdownTimerTask);catalogHandler.postDelayed(shutdownTimerTask,durationMs);refreshShutdownTimerButton();Toast.makeText(this,"Cierre programado",Toast.LENGTH_SHORT).show();}
 void cancelShutdownTimer(){catalogHandler.removeCallbacks(shutdownTimerTask);shutdownAtMs=0L;getPreferences(0).edit().remove("timer_shutdown_at").apply();refreshShutdownTimerButton();Toast.makeText(this,"Temporizador desactivado",Toast.LENGTH_SHORT).show();}
 void restoreShutdownTimer(){long end=getPreferences(0).getLong("timer_shutdown_at",0L);if(end<=0L)return;long left=end-System.currentTimeMillis();if(left<=0L){closeApp();return;}shutdownAtMs=end;catalogHandler.removeCallbacks(shutdownTimerTask);catalogHandler.postDelayed(shutdownTimerTask,left);refreshShutdownTimerButton();}
 void showShutdownTimerDialog(){android.widget.NumberPicker hours=new android.widget.NumberPicker(this),minutes=new android.widget.NumberPicker(this);hours.setMinValue(0);hours.setMaxValue(12);hours.setWrapSelectorWheel(false);minutes.setMinValue(0);minutes.setMaxValue(59);minutes.setWrapSelectorWheel(false);long end=getPreferences(0).getLong("timer_shutdown_at",0L),left=Math.max(0L,end-System.currentTimeMillis());if(left>0){long mins=(left+59999L)/60000L;hours.setValue((int)(mins/60L));minutes.setValue((int)(mins%60L));}else{hours.setValue(0);minutes.setValue(30);}LinearLayout pickers=new LinearLayout(this);pickers.setGravity(Gravity.CENTER);pickers.setPadding(dp(12),dp(8),dp(12),dp(8));LinearLayout hourCol=vertical(),minuteCol=vertical();TextView hLabel=text("HORAS",11),mLabel=text("MINUTOS",11);hLabel.setGravity(Gravity.CENTER);mLabel.setGravity(Gravity.CENTER);hourCol.addView(hLabel);hourCol.addView(hours);minuteCol.addView(mLabel);minuteCol.addView(minutes);pickers.addView(hourCol,new LinearLayout.LayoutParams(0,-2,1));TextView sep=heading(":",24);sep.setGravity(Gravity.CENTER);pickers.addView(sep,new LinearLayout.LayoutParams(dp(24),-2));pickers.addView(minuteCol,new LinearLayout.LayoutParams(0,-2,1));AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Temporizador de apagado").setMessage("Elige cuánto tiempo quieres que México TV permanezca encendido. Al terminar se cerrarán la reproducción, la radio, las páginas web y la aplicación. No se activa hasta pulsar Iniciar.").setView(pickers).setPositiveButton("Iniciar",null).setNegativeButton("Cerrar",null).setNeutralButton("Desactivar",null).create();dialog.setOnShowListener(v->{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{long duration=(hours.getValue()*60L+minutes.getValue())*60000L;if(duration<60000L){Toast.makeText(this,"Elige al menos un minuto",Toast.LENGTH_SHORT).show();return;}activateShutdownTimer(duration);dialog.dismiss();});dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(b->{cancelShutdownTimer();dialog.dismiss();});});dialog.show();}
 void closeApp(){if(closing)return;catalogHandler.removeCallbacks(shutdownTimerTask);getPreferences(0).edit().remove("timer_shutdown_at").putBoolean("resume_playback",false).apply();getSharedPreferences("radio_playback",MODE_PRIVATE).edit().clear().apply();releaseResources(true);try{finishAffinity();}catch(RuntimeException ignored){}try{finishAndRemoveTask();}catch(RuntimeException ignored){}finish();}
 @Override protected void onDestroy(){destroyed=true;releaseResources(isFinishing());super.onDestroy();}
}