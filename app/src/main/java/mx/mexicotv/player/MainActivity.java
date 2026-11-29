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
import java.io.*;
import java.util.*;

@androidx.media3.common.util.UnstableApi
public class MainActivity extends Activity {
 static class Channel { final String name,url,category,country,kind,language,description,subtitle; Channel(String n,String u){this(n,u,"General","mx","live","other","","");} Channel(String n,String u,String g,String co,String k,String l,String d,String sub){name=n;url=u;category=g;country=co;kind=k;language=l;description=d;subtitle=sub;} }
 final ArrayList<Channel> channels=new ArrayList<>(); final ArrayList<Channel> baseChannels=new ArrayList<>();
 final ArrayList<Channel> vod=new ArrayList<>(); final ArrayList<String[]> platforms=new ArrayList<>(); final Handler catalogHandler=new Handler(Looper.getMainLooper()); final Runnable autoRefresh=new Runnable(){public void run(){if(!closing){if(foreground||inPip())refreshCatalog();catalogHandler.postDelayed(this,6*60*60*1000L);}}};
 final Set<String> favorites=new HashSet<>();
 LinearLayout root,header,bar,rows;
 FrameLayout stage;
 PlayerView video;
 ExoPlayer player;
 EditText search;
 TextView status;
 ScrollView scroll;
 Button fav,full,pip; Spinner categories,countrySpinner; TextView updateInfo; String country="Todos"; final String[] countryCodes={"Todos","mx","ar","bo","cl","co","cr","cu","do","ec","sv","es","gt","hn","ni","pa","py","pe","pr","uy","ve","us","gq","fr","de","it","pt","gb","ch","nl","be","at","ca","se","no","dk","fi","ie","pl","gr","br","bz","ht","ad","cz","ro","hr","hu","sk","si","ua","ru","tr","Otros"}; final String[] countryLabels={"Todos los países","México","Argentina","Bolivia","Chile","Colombia","Costa Rica","Cuba","República Dominicana","Ecuador","El Salvador","España","Guatemala","Honduras","Nicaragua","Panamá","Paraguay","Perú","Puerto Rico","Uruguay","Venezuela","Estados Unidos","Guinea Ecuatorial","Francia","Alemania","Italia","Portugal","Reino Unido","Suiza","Países Bajos","Bélgica","Austria","Canadá","Suecia","Noruega","Dinamarca","Finlandia","Irlanda","Polonia","Grecia","Brasil","Belice","Haití","Andorra","Chequia","Rumania","Croacia","Hungría","Eslovaquia","Eslovenia","Ucrania","Rusia","Turquía","Otros"}; String category="Todos", section="TV en vivo"; volatile boolean destroyed=false,closing=false,wasFloating=false; LinearLayout tabs,filters,categoryChips,shell,content,cardRow; int cardCount=0,limit=60; HorizontalScrollView chipScroll; Button reset,exit; volatile java.net.HttpURLConnection activeConnection; java.util.concurrent.ExecutorService loader=java.util.concurrent.Executors.newSingleThreadExecutor();
 boolean only=false,fullscreen=false,wasPlaying=false;
 Channel selected; SmartSpeech speech; boolean energySaver=false; final HashMap<String,View> tiles=new HashMap<>(); final Runnable energyTick=new Runnable(){public void run(){if(!closing&&foreground){updateSpeech();catalogHandler.postDelayed(this,15000);}}};
 int generation=0,retries=0,themeIndex=0; volatile boolean foreground=false; boolean otherLanguages=false,firstRefresh=true;
 long lastErrorRefresh=0; Runnable retryTask,timeoutTask;
 TextView signalOverlay; boolean autoPip=true,webMode=false; android.webkit.WebView webPlayer; Button ccButton; SubtitleTranslator translator; Button languageButton,countryButton,categoryButton,searchButton;
 final int[][] colors={{0xff0b1525,0xff172c46,0xff294c75},{0xff101114,0xff202329,0xff444850},{0xff0d201c,0xff183a30,0xff28684e},{0xff1b1329,0xff302243,0xff60457f},{0xff241418,0xff3e242c,0xff743c4a},{0xff1b2634,0xff32445b,0xff516c8b},{0xff0a1824,0xff133b4b,0xff237b90},{0xff17191f,0xff35313c,0xff8a5c9d},{0xff211c13,0xff3b3021,0xff87613a},{0xff121e20,0xff274244,0xff497c73},{0xff151828,0xff25345b,0xff4c72ad},{0xff222029,0xff3a2f42,0xff865d75}};
 final String[] themeNames={"Azul marino","Negro elegante","Verde petróleo","Violeta oscuro","Rojo vino","Gris azulado","Azul turquesa","Grafito y lavanda","Café y ámbar","Jade y grafito","Azul índigo","Ciruela y rosa"};
 static int compareSpanish(String a,String b){java.text.Collator c=java.text.Collator.getInstance(new Locale("es","MX"));c.setStrength(java.text.Collator.PRIMARY);int result=c.compare(a,b);return result!=0?result:a.compareToIgnoreCase(b);}
 static int menuRank(String label){if(label.equals("Todos")||label.equals("Todos los países"))return -1;if(label.equals("Otros")||label.startsWith("Salir completamente"))return 1;return 0;}
 static Integer[] sortedIndices(String[] items){Integer[] order=new Integer[items.length];for(int i=0;i<order.length;i++)order[i]=i;Arrays.sort(order,(a,b)->{int r=Integer.compare(menuRank(items[a]),menuRank(items[b]));return r==0?compareSpanish(items[a],items[b]):r;});return order;}
 static String[] sortedLabels(String[] items,Integer[] order){String[] labels=new String[order.length];for(int i=0;i<order.length;i++)labels[i]=items[order[i]];return labels;}
 AlertDialog.Builder sortedMenu(AlertDialog.Builder builder,String[] items,android.content.DialogInterface.OnClickListener listener){Integer[] order=sortedIndices(items);return builder.setItems(sortedLabels(items,order),(d,i)->listener.onClick(d,order[i]));}
 AlertDialog.Builder sortedChoice(AlertDialog.Builder builder,String[] items,int current,android.content.DialogInterface.OnClickListener listener){Integer[] order=sortedIndices(items);int checked=Arrays.asList(order).indexOf(current);return builder.setSingleChoiceItems(sortedLabels(items,order),checked,(d,i)->listener.onClick(d,order[i]));}
 int bg(){return colors[themeIndex][0];} int surface(){return colors[themeIndex][1];} int accent(){return colors[themeIndex][2];}
 boolean wide(){return tvMode()||getResources().getConfiguration().screenWidthDp>=600;}

 boolean tvMode(){return getPackageManager().hasSystemFeature("android.software.leanback")||getPackageManager().hasSystemFeature("android.hardware.type.television")||((getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION);}
 int videoHeight(){int h=getResources().getConfiguration().screenHeightDp,w=getResources().getConfiguration().screenWidthDp;return Math.max(72,Math.min((int)(w*9f/16f),(int)(h*(wide()?0.47f:0.40f))));}
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(0xffe1e9f5);t.setTextSize(size+(tvMode()?3:0));t.setPadding(dp(12),dp(8),dp(12),dp(8));return t;}
 Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(0xffe1e9f5);b.setTextSize(wide()?15:12);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(5),0,dp(5),0);b.setSingleLine(true);b.setEllipsize(TextUtils.TruncateAt.END);b.setFocusable(true);styleButton(b,false);b.setOnFocusChangeListener((v,focus)->styleButton(b,b.isSelected()));return b;}
 void styleButton(Button b,boolean selected){b.setSelected(selected);android.graphics.drawable.GradientDrawable d=panel(selected||b.hasFocus()?accent():surface(),selected||b.hasFocus()?accent():surface(),10);if(b.hasFocus())d.setStroke(dp(2),0xffb7d8ff);b.setBackground(d);}
 void addButton(LinearLayout parent,Button b,float weight,int height){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(height),weight);lp.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(b,lp);}

 boolean supportsPip(){return !tvMode() && Build.VERSION.SDK_INT>=26 && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);}
 boolean inPip(){return Build.VERSION.SDK_INT>=26 && isInPictureInPictureMode();}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  autoPip=getPreferences(0).getBoolean("auto_pip",true);energySaver=getPreferences(0).getBoolean("energy_saver",false);
  themeIndex=Math.max(0,Math.min(colors.length-1,getPreferences(0).getInt("theme",0)));
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  favorites.addAll(getPreferences(0).getStringSet("favorites",Collections.emptySet()));
  try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("channels.txt"),"UTF-8"))){
   String line,name="";while((line=r.readLine())!=null){line=line.trim();if(line.isEmpty())continue;if(line.startsWith("http://")||line.startsWith("https://"))channels.add(new Channel(name,line));else name=line;}
  }catch(IOException ignored){}
  baseChannels.addAll(channels);
  shell=new LinearLayout(this);shell.setOrientation(1);shell.setBackgroundColor(bg());
  root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(bg());
  shell.addView(root,new LinearLayout.LayoutParams(-1,-1));setContentView(shell);
  if(Build.VERSION.SDK_INT>=30)shell.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());boolean compact=fullscreen||inPip();int pad=dp(wide()?12:5);v.setPadding(compact?0:x.left+pad,compact?0:x.top+pad,compact?0:x.right+pad,compact?0:x.bottom+pad);return i;});
  else shell.setPadding(dp(5),dp(5),dp(5),dp(5));
  stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);root.addView(stage,new LinearLayout.LayoutParams(-1,dp(videoHeight())));
  video=new PlayerView(this);video.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);video.setUseController(true);video.setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER);video.setKeepContentOnPlayerReset(false);stage.addView(video,new FrameLayout.LayoutParams(-1,-1));
  signalOverlay=text("MÉXICO TV\nSelecciona un canal",18);signalOverlay.setGravity(Gravity.CENTER);signalOverlay.setMaxLines(3);signalOverlay.setBackgroundColor(0xb008111e);stage.addView(signalOverlay,new FrameLayout.LayoutParams(-1,-1));
  bar=new LinearLayout(this);bar.setGravity(Gravity.END);FrameLayout.LayoutParams controls=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);controls.setMargins(dp(4),dp(4),dp(4),0);stage.addView(bar,controls);
  full=button("⛶");full.setContentDescription("Pantalla completa");bar.addView(full,new LinearLayout.LayoutParams(dp(48),dp(42)));full.setOnClickListener(v->toggle());
  pip=button("▣");pip.setContentDescription("Ventana flotante");bar.addView(pip,new LinearLayout.LayoutParams(dp(48),dp(42)));pip.setOnClickListener(v->{if(!enterFloating())Toast.makeText(this,"Inicia una señal y permite imagen en imagen.",Toast.LENGTH_SHORT).show();});pip.setVisibility(supportsPip()?View.VISIBLE:View.GONE);
  Button tracks=button("⋮");tracks.setContentDescription("Ajustes de reproducción");bar.addView(tracks,new LinearLayout.LayoutParams(dp(42),dp(42)));tracks.setOnClickListener(v->trackOptions());
  ccButton=button("CC");ccButton.setContentDescription("Subtítulos traducidos");bar.addView(ccButton,new LinearLayout.LayoutParams(dp(42),dp(42)));ccButton.setOnClickListener(v->subtitleSettings());
  speech=new SmartSpeech(this);androidx.media3.exoplayer.DefaultRenderersFactory factory=new androidx.media3.exoplayer.DefaultRenderersFactory(this){@Override protected androidx.media3.exoplayer.audio.AudioSink buildAudioSink(android.content.Context context,boolean floatOutput,boolean playbackParams){return new androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context).setAudioProcessors(new androidx.media3.common.audio.AudioProcessor[]{new androidx.media3.exoplayer.audio.TeeAudioProcessor(speech)}).setEnableFloatOutput(false).setEnableAudioTrackPlaybackParams(playbackParams).build();}};
  player=new ExoPlayer.Builder(this,factory).build();video.setPlayer(player);
  translator=new SubtitleTranslator(this,stage,video,player);
  player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredAudioLanguage("es").setPreferredTextLanguage("es").build());
  player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
  player.addListener(new Player.Listener(){
   @Override public void onPlaybackStateChanged(int state){if(selected==null||closing)return;if(state==Player.STATE_BUFFERING){showSignal("Conectando…");armTimeout();}else if(state==Player.STATE_READY){retries=0;cancelRetry();showSignal("");}else if(state==Player.STATE_ENDED){if(selected.kind.equals("live"))signalLost();else showSignal("Reproducción finalizada");}refreshPip();}
   @Override public void onPlayerError(PlaybackException error){if(selected!=null&&!closing)signalLost();}
   @Override public void onIsPlayingChanged(boolean playing){refreshPip();updateSpeech();}
   @Override public void onPlayWhenReadyChanged(boolean ready,int reason){refreshPip();}
   @Override public void onTracksChanged(Tracks tracks){if(translator!=null)translator.tracksChanged(tracks);}
   @Override public void onCues(androidx.media3.common.text.CueGroup cues){if(translator!=null)translator.cuesChanged(cues);}
  });
  filters=new LinearLayout(this);filters.setGravity(Gravity.CENTER_VERTICAL);root.addView(filters,new LinearLayout.LayoutParams(-1,-2));
  languageButton=button("Español");addButton(filters,languageButton,1.2f,42);languageButton.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Idioma del contenido").setSingleChoiceItems(new String[]{"Español y subtítulos en español","Otros idiomas / no confirmados"},otherLanguages?1:0,(d,i)->{otherLanguages=i==1;limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show());
  countryButton=button("País");addButton(filters,countryButton,1.2f,42);countryButton.setOnClickListener(v->sortedChoice(new AlertDialog.Builder(this).setTitle("País"),countryLabels,Math.max(0,Arrays.asList(countryCodes).indexOf(country)),(d,i)->{country=countryCodes[i];limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show());
  categoryButton=button("Categoría");addButton(filters,categoryButton,1.2f,42);categoryButton.setOnClickListener(v->chooseCategory());
  search=new EditText(this);
  searchButton=button("⌕");searchButton.setContentDescription("Buscar");addButton(filters,searchButton,0.55f,42);searchButton.setOnClickListener(v->searchDialog());
  fav=button("☆");fav.setContentDescription("Mostrar favoritos");addButton(filters,fav,0.55f,42);fav.setOnClickListener(v->{only=!only;limit=60;refreshCategories();render();});
  scroll=new ScrollView(this);scroll.setFillViewport(false);rows=new LinearLayout(this);rows.setOrientation(1);scroll.addView(rows,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  tabs=new LinearLayout(this);tabs.setGravity(Gravity.CENTER_VERTICAL);root.addView(tabs,new LinearLayout.LayoutParams(-1,-2));
  for(String name:new String[]{"TV","Películas","Series","Ajustes","Salir"}){Button t=button(name);t.setTag(name);t.setTextSize(wide()?15:11);addButton(tabs,t,1,46);t.setOnClickListener(v->{if(name.equals("Salir")){closeApp();return;}if(name.equals("Ajustes")){settingsDialog();return;}section=name.equals("TV")?"TV en vivo":name;country="Todos";category="Todos";only=false;limit=60;search.setText("");refreshCategories();render();});}
  updateInfo=new TextView(this);
  readCachedCatalog();refreshCategories();render();layoutMode();styleButton(ccButton,translator.isEnabled());
  catalogHandler.postDelayed(autoRefresh,6*60*60*1000L);
 }
 void trackOptions(){if(webMode){sortedMenu(new AlertDialog.Builder(this).setTitle(selected==null?"Señal oficial":selected.name),new String[]{"Recargar reproductor oficial","Ver sitio oficial dentro de la app","Detener reproducción","Abrir en navegador"},(d,i)->{if(i==0&&selected!=null)showMaussan(selected);else if(i==1&&webPlayer!=null&&selected!=null)webPlayer.loadUrl(selected.url);else if(i==3&&selected!=null)openOfficial(selected.url);else if(i==2){closeWebPlayer();selected=null;refreshSelected();showSignal("MÉXICO TV\nSelecciona un canal");}}).show();return;}if(player==null||selected==null){Toast.makeText(this,"Selecciona un contenido primero",Toast.LENGTH_SHORT).show();return;}sortedMenu(new AlertDialog.Builder(this).setTitle("Reproducción"),new String[]{"Calidad de vídeo","Audio","Subtítulos","Detener reproducción"},(d,i)->{if(i==3){cancelRetry();generation++;selected=null;refreshSelected();if(translator!=null)translator.setChannel(false);player.stop();player.clearMediaItems();showSignal("MÉXICO TV\nSelecciona un canal");refreshPip();return;}int type=i==0?C.TRACK_TYPE_VIDEO:i==1?C.TRACK_TYPE_AUDIO:C.TRACK_TYPE_TEXT;try{new androidx.media3.ui.TrackSelectionDialogBuilder(this,i==0?"Calidad":i==1?"Audio":"Subtítulos",player,type).setShowDisableOption(i==2).build().show();}catch(RuntimeException e){Toast.makeText(this,"No hay opciones disponibles para esta señal",Toast.LENGTH_SHORT).show();}}).show();}
 void updateSpeech(){if(speech==null||translator==null||player==null||closing)return;android.os.PowerManager power=(android.os.PowerManager)getSystemService(POWER_SERVICE);boolean hot=Build.VERSION.SDK_INT>=29&&power!=null&&power.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_SEVERE;android.os.BatteryManager battery=(android.os.BatteryManager)getSystemService(BATTERY_SERVICE);int level=battery==null?100:battery.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);boolean low=battery!=null&&level>=0&&level<=15&&!battery.isCharging();boolean blocked=energySaver||hot||low||(power!=null&&power.isPowerSaveMode());translator.suspend(!foreground||inPip()||hot||low);speech.enable(foreground&&!inPip()&&!blocked&&!webMode&&player.isPlaying()&&translator.wantsSpeech());}
 void downloadSpeechModel(){if(speech==null)return;if(!speech.capable()){Toast.makeText(this,speech.status(),Toast.LENGTH_LONG).show();return;}new AlertDialog.Builder(this).setTitle("Modelo de voz local").setMessage("Descarga opcional de 32 MB. Se recomienda Wi-Fi. La voz se procesa en el dispositivo y no se graba.").setPositiveButton("Descargar",(d,w)->speech.download()).setNegativeButton("Cancelar",null).show();}
 void storageDialog(){sortedMenu(new AlertDialog.Builder(this).setTitle("Almacenamiento"),new String[]{speech==null?"Modelo de voz":speech.status(),"Eliminar modelo de voz","Eliminar modelos de traducción","Limpiar caché web"},(d,i)->{if(i==0)downloadSpeechModel();else if(i==1&&speech!=null){speech.delete();}else if(i==2&&translator!=null)translator.deleteTranslationModels();else if(i==3){try{android.webkit.WebView w=new android.webkit.WebView(this);w.clearCache(true);w.destroy();Toast.makeText(this,"Caché web limpiada",Toast.LENGTH_SHORT).show();}catch(RuntimeException ignored){}}}).show();}
 void energyDialog(){new AlertDialog.Builder(this).setTitle("Ahorro de energía").setMessage("Limita el vídeo a 720p si hay una pista compatible y suspende el reconocimiento de voz.").setPositiveButton(energySaver?"Desactivar":"Activar",(d,w)->{energySaver=!energySaver;getPreferences(0).edit().putBoolean("energy_saver",energySaver).apply();applyVideoLimit();updateSpeech();}).setNegativeButton("Cancelar",null).show();}
 void applyVideoLimit(){if(player!=null)player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setMaxVideoSize(energySaver||inPip()?1280:Integer.MAX_VALUE,energySaver||inPip()?720:Integer.MAX_VALUE).build());}
 void subtitleSettings(){if(translator!=null)translator.settings(()->{styleButton(ccButton,translator.isEnabled());});}
 void pipSettings(){sortedMenu(new AlertDialog.Builder(this).setTitle("Ventana flotante"),new String[]{autoPip?"Desactivar PiP automático":"Activar PiP automático","Permiso de imagen en imagen"},(d,i)->{if(i==0){autoPip=!autoPip;getPreferences(0).edit().putBoolean("auto_pip",autoPip).apply();refreshPip();}else if(Build.VERSION.SDK_INT>=26){try{startActivity(new android.content.Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS",android.net.Uri.parse("package:"+getPackageName())));}catch(Exception e){Toast.makeText(this,"Busca Imagen en imagen en Ajustes de Android",Toast.LENGTH_LONG).show();}}}).show();}
 void showMaussan(Channel c){
  closeWebPlayer();cancelRetry();generation++;selected=null;refreshSelected();wasPlaying=false;player.stop();player.clearMediaItems();if(translator!=null)translator.setChannel(false);
  try{webMode=true;selected=c;refreshSelected();video.setVisibility(View.GONE);showSignal("");webPlayer=new android.webkit.WebView(this);webPlayer.setBackgroundColor(Color.BLACK);
   android.webkit.WebSettings w=webPlayer.getSettings();w.setJavaScriptEnabled(true);w.setDomStorageEnabled(true);w.setMediaPlaybackRequiresUserGesture(false);w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);
   final String sourceHost=android.net.Uri.parse(c.url).getHost();webPlayer.setWebViewClient(new android.webkit.WebViewClient(){@Override public boolean shouldOverrideUrlLoading(android.webkit.WebView v,android.webkit.WebResourceRequest req){if(!req.isForMainFrame())return false;android.net.Uri u=req.getUrl();String host=u.getHost();if(!"https".equals(u.getScheme())||host==null)return true;String base=sourceHost==null?"":sourceHost.replaceFirst("^www\\.","");return !(host.equals(base)||host.endsWith("."+base));}});
   webPlayer.setWebChromeClient(new android.webkit.WebChromeClient());FrameLayout.LayoutParams webBounds=new FrameLayout.LayoutParams(-1,-1);webBounds.topMargin=dp(46);stage.addView(webPlayer,1,webBounds);bar.bringToFront();if(c.kind.equals("web"))webPlayer.loadUrl(c.url);else webPlayer.loadDataWithBaseURL("https://marceya.github.io/tvmexico/","<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head><body style='margin:0;background:black'><iframe title='Maussan TV en vivo' style='border:0;width:100vw;height:100vh' src='https://www.youtube.com/embed/live_stream?channel=UCfieQy0P2LhK1Xp-9_hy78g&amp;autoplay=1&amp;playsinline=1' allow='autoplay; encrypted-media; picture-in-picture' allowfullscreen></iframe></body></html>","text/html","UTF-8",null);
   layoutMode();refreshPip();
  }catch(RuntimeException e){closeWebPlayer();selected=null;refreshSelected();showSignal("Reproductor web no disponible");}
 }
 void closeWebPlayer(){webMode=false;if(webPlayer!=null){webPlayer.stopLoading();webPlayer.onPause();stage.removeView(webPlayer);webPlayer.destroy();webPlayer=null;}if(video!=null)video.setVisibility(View.VISIBLE);if(pip!=null)pip.setVisibility(supportsPip()?View.VISIBLE:View.GONE);if(ccButton!=null)ccButton.setVisibility(View.VISIBLE);}
 void showSignal(String message){if(signalOverlay==null)return;signalOverlay.setText(message);signalOverlay.setVisibility(message.isEmpty()||inPip()?View.GONE:View.VISIBLE);}
 void searchDialog(){EditText input=new EditText(this);input.setSingleLine(true);input.setHint("Buscar por nombre");input.setText(search.getText());new AlertDialog.Builder(this).setTitle("Buscar").setView(input).setPositiveButton("Buscar",(d,w)->{search.setText(input.getText());limit=60;refreshCategories();render();}).setNeutralButton("Limpiar",(d,w)->{search.setText("");limit=60;refreshCategories();render();}).setNegativeButton("Cancelar",null).show();}
 void chooseCategory(){String[] groups=section.equals("TV en vivo")?new String[]{"Todos","General","Noticias","Deportes","Cine","Series","Infantil","Música","Cultura","Arte","Documentales","Entretenimiento","Educación","Ciencia","Religión","Otros"}:new String[]{"Todos","Acción","Comedia","Drama","Documental","Documental científico","Animación","Otros"};sortedChoice(new AlertDialog.Builder(this).setTitle("Categoría"),groups,Math.max(0,Arrays.asList(groups).indexOf(category)),(d,i)->{category=groups[i];limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show();}
 void refreshCategories(){
  languageButton.setText(otherLanguages?"Otros idiomas":"Español");countryButton.setText(country.equals("Todos")?"Países":countryLabel(country));countryButton.setEnabled(section.equals("TV en vivo"));countryButton.setAlpha(countryButton.isEnabled()?1f:0.45f);
  categoryButton.setText(category.equals("Todos")?"Categorías":category);fav.setText(only?"★":"☆");
  styleButton(languageButton,otherLanguages);styleButton(countryButton,!country.equals("Todos"));styleButton(categoryButton,!category.equals("Todos"));styleButton(searchButton,search.length()>0);styleButton(fav,only);
  for(int i=0;i<tabs.getChildCount();i++){Button t=(Button)tabs.getChildAt(i);styleButton(t,section.equals("TV en vivo")?"TV".equals(t.getTag()):section.equals(t.getTag()));}
 }
 void settingsDialog(){String[] opts={"Color de la aplicación","Actualizar señales y catálogo","Restablecer filtros","Limpiar caché de catálogos","Acerca de","Salir completamente","Ventana flotante automática","Subtítulos inteligentes","Ahorro de energía","Administrar almacenamiento"};sortedMenu(new AlertDialog.Builder(this).setTitle("Ajustes · México TV"),opts,(d,i)->{switch(i){case 0:sortedChoice(new AlertDialog.Builder(this).setTitle("Elige tu color"),themeNames,themeIndex,(a,n)->{themeIndex=n;getPreferences(0).edit().putInt("theme",n).apply();applyTheme();a.dismiss();}).setNegativeButton("Cerrar",null).show();break;case 1:refreshCatalog();Toast.makeText(this,"Consultando catálogos",Toast.LENGTH_SHORT).show();break;case 2:country="Todos";category="Todos";otherLanguages=false;only=false;search.setText("");limit=60;refreshCategories();render();break;case 3:getPreferences(0).edit().remove("live_catalog_v21").remove("vod_catalog").apply();channels.clear();channels.addAll(baseChannels);vod.clear();render();refreshCatalog();break;case 4:aboutDialog();break;case 5:closeApp();break;case 6:pipSettings();break;case 7:subtitleSettings();break;case 8:energyDialog();break;case 9:storageDialog();break;}}).show();}
 void applyTheme(){root.setBackgroundColor(bg());shell.setBackgroundColor(bg());for(int i=0;i<bar.getChildCount();i++){Button b=(Button)bar.getChildAt(i);styleButton(b,b==ccButton&&translator!=null&&translator.isEnabled());}refreshCategories();render();}
 void aboutDialog(){LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setGravity(Gravity.CENTER);card.setPadding(dp(22),dp(24),dp(22),dp(24));card.setBackground(panel(accent(),bg(),18));ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_mexico_tv);card.addView(logo,new LinearLayout.LayoutParams(dp(92),dp(92)));TextView brand=text("MÉXICO TV",28);brand.setGravity(Gravity.CENTER);brand.setTypeface(null,android.graphics.Typeface.BOLD);card.addView(brand);TextView ver=text("VERSIÓN 2.4.4 SMART OPTIMIZED  •  2026",13);ver.setGravity(Gravity.CENTER);card.addView(ver);TextView line=text("Televisión y entretenimiento sin fronteras",15);line.setGravity(Gravity.CENTER);card.addView(line);TextView author=text("Hecho por MARCELLA Software",19);author.setGravity(Gravity.CENTER);author.setTypeface(null,android.graphics.Typeface.BOLD);card.addView(author);TextView info=text("Catálogos públicos y contenido autorizado · "+updateInfo.getText(),12);info.setGravity(Gravity.CENTER);card.addView(info);new AlertDialog.Builder(this).setView(card).setPositiveButton("Cerrar",null).show();}
 String groupName(String raw){
  String g=raw.toLowerCase(Locale.ROOT);if(g.contains("science"))return "Ciencia";
  if(g.contains("movie")||g.contains("cinema"))return "Cine";if(g.contains("series"))return "Series";if(g.contains("sport"))return "Deportes";if(g.contains("news"))return "Noticias";if(g.contains("music"))return "Música";if(g.contains("kids")||g.contains("animation"))return "Infantil";if(g.contains("culture"))return "Cultura";if(g.contains("art"))return "Arte";if(g.contains("documentary"))return "Documentales";if(g.contains("entertainment"))return "Entretenimiento";if(g.contains("education"))return "Educación";if(g.contains("religious"))return "Religión";if(g.contains("general")||g.contains("local"))return "General";return "Otros";
 }
 boolean loading=false;
 void refreshCatalog(){if(closing||destroyed||loading)return;loading=true;updateInfo.setText("Actualizando catálogo…");loader.execute(()->{loadVod();loadInternational();runOnUiThread(()->{loading=false;if(!closing&&!destroyed){saveLiveCache();if(foreground)getPreferences(0).edit().putLong("catalog_updated",System.currentTimeMillis()).apply();updateInfo.setText("Última consulta: "+java.text.DateFormat.getDateTimeInstance().format(new Date()));}});});}
 String attribute(String line,String key){java.util.regex.Matcher m=java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(key)+"=\"([^\"]*)\"").matcher(line);return m.find()?m.group(1):"";}
 static class Entry {String id,name,url,group;Entry(String i,String n,String u,String g){id=i;name=n;url=u;group=g;}}
 ArrayList<Entry> readPlaylist(String source)throws Exception{
  ArrayList<Entry> result=new ArrayList<>();java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(source).openConnection();activeConnection=c;
  try{if(closing)throw new IOException("Cerrado");c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setRequestProperty("User-Agent","MexicoTV/2.4.4");c.setUseCaches(false);
   try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){String line,name="",id="",group="";while(!closing&&(line=r.readLine())!=null&&result.size()<12000){line=line.trim();if(line.startsWith("#EXTINF:")){int comma=line.indexOf(',');name=comma>=0?line.substring(comma+1).trim():"";id=attribute(line,"tvg-id").split("@",2)[0];group=attribute(line,"group-title");}else if(!name.isEmpty()&&(line.startsWith("https://")||line.startsWith("http://"))){String g=group.toLowerCase(Locale.ROOT);if(!g.contains("adult")&&!g.contains("xxx"))result.add(new Entry(id,name,line,group));name="";}}}
  }finally{c.disconnect();activeConnection=null;}return result;
 }
 String originCode(String id){int dot=id.lastIndexOf('.');if(dot>=0&&id.length()==dot+3){String co=id.substring(dot+1).toLowerCase(Locale.ROOT);if(Arrays.asList(countryCodes).contains(co))return co;}return "Otros";}
 HashMap<String,String> categoryMetadata(){
  HashMap<String,String> result=new HashMap<>();java.net.HttpURLConnection c=null;
  try{c=(java.net.HttpURLConnection)new java.net.URL("https://iptv-org.github.io/api/channels.json").openConnection();activeConnection=c;c.setConnectTimeout(10000);c.setReadTimeout(15000);try(android.util.JsonReader r=new android.util.JsonReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){r.beginArray();while(!closing&&r.hasNext()){String id="",cat="";boolean nsfw=false;r.beginObject();while(r.hasNext()){String key=r.nextName();if(key.equals("id")&&r.peek()==android.util.JsonToken.STRING)id=r.nextString();else if(key.equals("is_nsfw")&&r.peek()==android.util.JsonToken.BOOLEAN)nsfw=r.nextBoolean();else if(key.equals("categories")&&r.peek()==android.util.JsonToken.BEGIN_ARRAY){r.beginArray();while(r.hasNext()){String g=r.nextString();if(cat.isEmpty())cat=g;}r.endArray();}else r.skipValue();}r.endObject();if(!id.isEmpty())result.put(id,nsfw?"!":cat);}}}catch(Exception ignored){}finally{if(c!=null)c.disconnect();activeConnection=null;}return result;
 }
 String channelGroup(Entry e,Map<String,String> meta){String cat=meta.get(e.id);return groupName(cat==null||cat.isEmpty()?e.group:cat);}
 void publishLive(ArrayList<Channel> found,String message,boolean replaceAll,Set<String> updatedCountries){
  ArrayList<Channel> snapshot=new ArrayList<>(found);HashSet<String> updated=new HashSet<>(updatedCountries);
  runOnUiThread(()->{if(closing||destroyed)return;LinkedHashMap<String,Channel> merged=new LinkedHashMap<>();for(Channel c:channels){if(!updated.contains(c.country))merged.put(c.country+"|"+c.url,c);}for(Channel c:snapshot)merged.put(c.country+"|"+c.url,c);channels.clear();channels.addAll(merged.values());updateInfo.setText(message+" · "+channels.size()+" señales");render();});
 }
 void loadInternational(){
  ArrayList<Channel> spanish=new ArrayList<>();HashSet<String> urls=new HashSet<>(),origins=new HashSet<>();HashMap<String,String> meta=categoryMetadata();
  try{for(Entry e:readPlaylist("https://iptv-org.github.io/iptv/languages/spa.m3u")){if("!".equals(meta.get(e.id)))continue;urls.add(e.url);String co=originCode(e.id);origins.add(co);spanish.add(new Channel(e.name,e.url,channelGroup(e,meta),co,"live","es","",""));}if(spanish.isEmpty())throw new IOException("Lista vacía");
   publishLive(spanish,"Lista en español cargada",true,Collections.emptySet());
  }catch(Exception e){runOnUiThread(()->{if(!closing)updateInfo.setText("No se pudo obtener el catálogo en español; se conserva la copia anterior.");});return;}
  ArrayList<Channel> batch=new ArrayList<>();HashSet<String> updated=new HashSet<>();int n=0;
  for(String co:countryCodes){if(closing)return;if(!foreground)break;if(co.length()!=2)continue;try{ArrayList<Entry> entries=readPlaylist("https://iptv-org.github.io/iptv/countries/"+co+".m3u");if(entries.isEmpty())continue;for(Entry e:entries){if("!".equals(meta.get(e.id)))continue;batch.add(new Channel(e.name,e.url,channelGroup(e,meta),co,"live",urls.contains(e.url)?"es":"other","",""));}for(Channel c:spanish)if(c.country.equals(co))batch.add(c);updated.add(co);if(++n%5==0){publishLive(batch,"Actualizando países",false,updated);batch.clear();updated.clear();}}catch(Exception ignored){}}
  if(!batch.isEmpty())publishLive(batch,"Catálogo internacional actualizado",false,updated);
 }
 void openOfficial(String url){try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Exception e){Toast.makeText(this,"No hay navegador disponible",Toast.LENGTH_SHORT).show();}}
 void addOfficialChannels(ArrayList<Channel> list){
  list.add(new Channel("a más+ 7.2 · Azteca","https://www.tvazteca.com/amastv/especiales-a/envivo","Entretenimiento","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("ADN Noticias (ADN40)","https://www.adn40.mx/tv-en-vivo/","Noticias","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("Azteca 7","https://envivo.tvazteca.com/channel/azteca-7","General","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("Azteca Internacional","https://envivo.tvazteca.com/channel/azteca-internacional","General","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("Azteca UNO","https://www.tvazteca.com/aztecauno/novelas/en-vivo","Entretenimiento","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("Azteca Noticias · Hechos","https://www.tvazteca.com/aztecanoticias/videos/envivo/","Noticias","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("DeporTV · Azteca","https://www.tvazteca.com/aztecadeportes/deportv/envivo","Deportes","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("MasterChef · Emisiones especiales","https://www.tvazteca.com/aztecauno/masterchef/transmision-en-vivo-24-7/","Entretenimiento","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("Regional News México · En vivo","https://www.tvazteca.com/regional-news/envivo/","Noticias","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("TV Azteca En Vivo · Guía y canales temáticos","https://envivo.tvazteca.com/","General","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("TV Azteca · Noticias regionales (programas)","https://envivo.tvazteca.com/category/regional-news-mexico","Noticias","mx","web","es","Fuente web oficial; disponibilidad según programación.",""));
  list.add(new Channel("Azteca 7 · Partidos","https://www.tvazteca.com/azteca7/azteca-7-especiales/envivo/","Deportes","mx","web","es","",""));
  list.add(new Channel("Azteca Deportes Network","https://www.tvazteca.com/aztecadeportes/azteca-deportes-network-en-vivo/","Deportes","mx","web","es","",""));
  list.add(new Channel("Claro Sports","https://www.clarosports.com/en-vivo-home/","Deportes","mx","web","es","",""));
  list.add(new Channel("Claro Sports 2","https://www.clarosports.com/en-vivo/claro-sports-2-mexico-en-vivo/","Deportes","mx","web","es","",""));
  list.add(new Channel("Claro Sports 3","https://www.clarosports.com/en-vivo/claro-sports-3-mexico-en-vivo/","Deportes","mx","web","es","",""));
  list.add(new Channel("Claro Sports 4","https://www.clarosports.com/en-vivo/claro-sports-4-mexico-en-vivo/","Deportes","mx","web","es","",""));
  list.add(new Channel("ViX Gratis · Contenido con anuncios","https://vix.com/","Deportes","mx","platform","es","",""));
  list.add(new Channel("FOX Deportes · Tubi (eventos)","https://tubitv.com/es-mx/live","Deportes","mx","web","es","",""));
  list.add(new Channel("FOX One MX · Programas públicos","https://www.youtube.com/channel/UCpJN_3WCOtfICbsKKxZcBsg","Deportes","mx","web","es","",""));
  list.add(new Channel("ESPN México · Programas públicos","https://www.youtube.com/channel/UC4vmPjKs8tJM0HMd9JmgZ-g","Deportes","mx","web","es","",""));
  list.add(new Channel("Concacaf · Eventos públicos","https://www.youtube.com/channel/UCqn7r-so0mBLaJTtTms9dAQ","Deportes","mx","web","es","",""));
  list.add(new Channel("Pluto TV · Deportes gratuitos","https://pluto.tv/latam/home/","Deportes","mx","web","es","",""));
  list.add(new Channel("Canal Catorce · MXPlus","https://mxplus.tv/television/canal-14","General","mx","web","es","",""));
  list.add(new Channel("Canal Once · MXPlus","https://mxplus.tv/television/canal-11","Cultura","mx","web","es","",""));
  list.add(new Channel("Canal 22 · MXPlus","https://mxplus.tv/television/canal-22","Cultura","mx","web","es","",""));
  list.add(new Channel("Capital 21 · MXPlus","https://mxplus.tv/television/canal-21","General","mx","web","es","",""));
  list.add(new Channel("Mexiquense TV · MXPlus","https://mxplus.tv/television/television-mexiquense","General","mx","web","es","",""));
  list.add(new Channel("SMRTV · MXPlus","https://mxplus.tv/television/smrtv","General","mx","web","es","",""));
  list.add(new Channel("TV Migrante · MXPlus","https://mxplus.tv/television/tv-migrante","General","mx","web","es","",""));
  list.add(new Channel("TV Puebla · MXPlus","https://mxplus.tv/television/tv-puebla","General","mx","web","es","",""));
  list.add(new Channel("TV UNAM · MXPlus","https://mxplus.tv/television/tv-unam","Cultura","mx","web","es","",""));
 }
 void render(){
  if(rows==null||closing)return;int oldY=scroll.getScrollY();View focus=getCurrentFocus();Object oldTag=focus==null?null:focus.getTag();rows.removeAllViews();tiles.clear();cardRow=null;cardCount=0;
  String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);boolean live=section.equals("TV en vivo");String kind=section.equals("Películas")?"movie":"series";
  ArrayList<Channel> ordered=new ArrayList<>(live?channels:vod);if(live)addOfficialChannels(ordered);if(live)ordered.add(new Channel("Maussan Televisión","https://maussantelevision.com/tv-en-vivo/","Ciencia","mx","external","es","Transmisión oficial externa",""));final java.text.Collator collator=java.text.Collator.getInstance(new Locale("es","MX"));collator.setStrength(java.text.Collator.PRIMARY);ordered.sort((a,b)->{int c=collator.compare(a.name,b.name);return c!=0?c:a.name.compareToIgnoreCase(b.name);});HashSet<String> seen=new HashSet<>();int matches=0;
  for(Channel c:ordered){
   boolean spanish=c.language.equals("es")||c.language.startsWith("es-")||c.language.equals("sub-es");
   if(spanish==otherLanguages||(!live&&!kind.equals(c.kind))||(live&&!country.equals("Todos")&&!country.equals(c.country))||(!category.equals("Todos")&&!category.equalsIgnoreCase(c.category))||(only&&!favorites.contains(c.url))||!c.name.toLowerCase(Locale.ROOT).contains(q)||!seen.add(c.url))continue;
   matches++;if(matches<=limit)addRow(c,!live);
  }
  if(matches==0)rows.addView(text(loading?"Actualizando catálogo…":"No hay contenido para estos filtros.",14));
  if(matches>limit){Button more=button("Mostrar más ("+(matches-limit)+")");rows.addView(more,new LinearLayout.LayoutParams(-1,dp(44)));more.setOnClickListener(v->{limit+=60;render();});}
  if(!live&&!otherLanguages&&!only&&q.isEmpty()){rows.addView(text("Plataformas oficiales externas",13));for(String[] site:platforms){Button b=button(site[0]+" · Abrir catálogo");rows.addView(b,new LinearLayout.LayoutParams(-1,dp(44)));b.setOnClickListener(v->openOfficial(site[1]));}}
  scroll.post(()->{scroll.scrollTo(0,oldY);if(oldTag instanceof String&&((String)oldTag).startsWith("item:")){View target=rows.findViewWithTag(oldTag);if(target!=null)target.requestFocus();}});
 }
 android.graphics.drawable.GradientDrawable panel(int a,int b,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
 void addRow(Channel c,boolean movie){
  int cols=wide()?Math.max(3,Math.min(6,getResources().getConfiguration().screenWidthDp/190)):2;
  if(cardRow==null||cardCount%cols==0){cardRow=new LinearLayout(this);cardRow.setWeightSum(cols);rows.addView(cardRow,new LinearLayout.LayoutParams(-1,-2));}
  LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setPadding(dp(5),dp(4),dp(5),dp(4));tile.setBackground(panel(surface(),bg(),12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(wide()?106:94),1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));cardRow.addView(tile,lp);cardCount++;
  LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);tile.addView(top,new LinearLayout.LayoutParams(-1,dp(wide()?62:54)));
  TextView artwork=text(movie?"▶":"▣",22);artwork.setPadding(0,0,0,0);artwork.setGravity(Gravity.CENTER);artwork.setBackground(panel(accent(),surface(),8));top.addView(artwork,new LinearLayout.LayoutParams(dp(wide()?45:34),dp(wide()?45:34)));
  TextView title=text(c.name,13);title.setPadding(dp(5),0,dp(2),0);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);title.setTypeface(null,android.graphics.Typeface.BOLD);top.addView(title,new LinearLayout.LayoutParams(0,-1,1));title.setGravity(Gravity.CENTER_VERTICAL);
  LinearLayout bottom=new LinearLayout(this);bottom.setGravity(Gravity.CENTER_VERTICAL);tile.addView(bottom,new LinearLayout.LayoutParams(-1,0,1));
  TextView meta=text(movie?c.language:c.kind.equals("subscription")?"Requiere cuenta / plan":c.kind.equals("platform")?"Opción gratis · Anuncios":(c.kind.equals("external")||c.kind.equals("web"))?"Sitio oficial · Web":countryLabel(c.country)+" · "+c.category,10);meta.setPadding(dp(2),0,0,0);meta.setMaxLines(1);meta.setEllipsize(TextUtils.TruncateAt.END);meta.setTextColor(0xffa5bddb);bottom.addView(meta,new LinearLayout.LayoutParams(0,-2,1));
  Button star=button(favorites.contains(c.url)?"★":"☆");star.setContentDescription("Favorito "+c.name);bottom.addView(star,new LinearLayout.LayoutParams(dp(36),dp(30)));star.setOnClickListener(v->{if(!favorites.add(c.url))favorites.remove(c.url);getPreferences(0).edit().putStringSet("favorites",new HashSet<>(favorites)).apply();star.setText(favorites.contains(c.url)?"★":"☆");if(only)render();});
  tiles.put(c.url,tile);tile.setTag("item:"+c.url);title.setTag("title");artwork.setTag("art");artwork.setContentDescription(movie?"Película o serie":"Televisión");styleChannel(tile,c.url,tile.hasFocus());star.setTag("item:star:"+c.url);tile.setFocusable(true);tile.setClickable(true);tile.setOnFocusChangeListener((v,focus)->styleChannel(tile,c.url,focus));tile.setOnClickListener(v->play(c));
 }
 void styleChannel(View tile,String url,boolean focus){boolean active=selected!=null&&selected.url.equals(url);android.graphics.drawable.GradientDrawable d=panel(active?0xff183b34:focus?accent():surface(),active?0xff112b27:focus?accent():bg(),12);if(active||focus)d.setStroke(dp(2),active?0xff58dba2:0xffb7d8ff);tile.setBackground(d);TextView title=tile.findViewWithTag("title"),art=tile.findViewWithTag("art");if(title!=null)title.setTextColor(active?0xff58dba2:0xffe1e9f5);if(art!=null){art.setText(active||"Película o serie".contentEquals(art.getContentDescription())?"▶":"▣");art.setTextColor(active?0xff58dba2:0xffe1e9f5);}}
 void refreshSelected(){for(Map.Entry<String,View> e:tiles.entrySet())styleChannel(e.getValue(),e.getKey(),e.getValue().hasFocus());}
 String countryLabel(String code){for(int i=0;i<countryCodes.length;i++)if(countryCodes[i].equals(code))return countryLabels[i];return code.toUpperCase(Locale.ROOT);}
 boolean safeUrl(String url){return url.startsWith("https://")&&android.net.Uri.parse(url).getHost()!=null;}
 void applyVod(String json)throws Exception{
  org.json.JSONObject rootJson=new org.json.JSONObject(json);if(rootJson.getInt("schema")!=1)throw new IOException("Formato incompatible");
  ArrayList<Channel> next=new ArrayList<>();HashSet<String> seen=new HashSet<>();org.json.JSONArray items=rootJson.getJSONArray("items");
  for(int i=0;i<items.length()&&i<5000;i++){org.json.JSONObject x=items.getJSONObject(i);String k=x.optString("kind"),u=x.optString("url"),lang=x.optString("language"),sub=x.optString("subtitle"),title=x.optString("title").trim();if(!k.equals("movie")&&!k.equals("series"))continue;if(!safeUrl(u)||title.isEmpty()||!seen.add(u)||!x.optBoolean("authorized")||lang.isEmpty()||(lang.equals("sub-es")&&!safeUrl(sub)))continue;next.add(new Channel(title,u,x.optString("genre"),"",k,lang,x.optString("description"),sub));}
  ArrayList<String[]> sites=new ArrayList<>();org.json.JSONArray a=rootJson.optJSONArray("platforms");if(a!=null)for(int i=0;i<a.length()&&i<50;i++){org.json.JSONObject o=a.getJSONObject(i);if(safeUrl(o.optString("url")))sites.add(new String[]{o.optString("name"),o.optString("url")});}
  vod.clear();vod.addAll(next);sites.sort((left,right)->compareSpanish(left[0],right[0]));platforms.clear();platforms.addAll(sites);
 }
 void loadVod(){
  if(closing)return;try{java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL("https://raw.githubusercontent.com/marceya/tvmexico/main/catalog/vod.json").openConnection();activeConnection=c;c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setUseCaches(false);StringBuilder buf=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){String line;while(!closing&&(line=r.readLine())!=null){buf.append(line);if(buf.length()>2000000)throw new IOException("Catálogo demasiado grande");}}finally{c.disconnect();activeConnection=null;}String json=buf.toString();runOnUiThread(()->{if(closing||destroyed)return;try{applyVod(json);getPreferences(0).edit().putString("vod_catalog",json).apply();render();}catch(Exception ignored){Toast.makeText(this,"Catálogo VOD inválido; conservando copia anterior",Toast.LENGTH_SHORT).show();}});}catch(Exception ignored){runOnUiThread(()->{if(!closing&&!destroyed)Toast.makeText(this,"VOD sin conexión; conservando catálogo anterior",Toast.LENGTH_SHORT).show();});}
 }
 void saveLiveCache(){try{org.json.JSONArray a=new org.json.JSONArray();for(Channel c:channels){if(a.length()>=20000)break;org.json.JSONObject o=new org.json.JSONObject();o.put("name",c.name);o.put("url",c.url);o.put("category",c.category);o.put("country",c.country);o.put("language",c.language);a.put(o);}getPreferences(0).edit().putString("live_catalog_v21",a.toString()).apply();}catch(Exception ignored){}}
 void readCachedCatalog(){try{org.json.JSONArray a=new org.json.JSONArray(getPreferences(0).getString("live_catalog_v21","[]"));if(a.length()>0){ArrayList<Channel> list=new ArrayList<>();for(int i=0;i<a.length()&&i<40000;i++){org.json.JSONObject o=a.getJSONObject(i);list.add(new Channel(o.getString("name"),o.getString("url"),o.getString("category"),o.getString("country"),"live",o.optString("language","other"),"",""));}channels.clear();channels.addAll(list);}}catch(Exception ignored){}try{applyVod(getPreferences(0).getString("vod_catalog","{\"schema\":1,\"items\":[],\"platforms\":[{\"name\":\"ViX\",\"url\":\"https://vix.com/\"},{\"name\":\"Pluto TV\",\"url\":\"https://pluto.tv/\"}]}"));}catch(Exception ignored){}}
 void cancelRetry(){if(retryTask!=null)catalogHandler.removeCallbacks(retryTask);if(timeoutTask!=null)catalogHandler.removeCallbacks(timeoutTask);retryTask=null;timeoutTask=null;}
 void armTimeout(){if(timeoutTask!=null)catalogHandler.removeCallbacks(timeoutTask);final int token=generation;timeoutTask=()->{if(token==generation&&!closing&&player!=null&&player.getPlaybackState()==Player.STATE_BUFFERING){player.stop();signalLost();}};catalogHandler.postDelayed(timeoutTask,25000);}
 void signalLost(){
  if(closing||selected==null||player==null)return;
  showSignal("Sin señal temporalmente");cancelRetry();if(!foreground&&!inPip())return;
  long now=android.os.SystemClock.elapsedRealtime();if(now-lastErrorRefresh>5*60*1000L||lastErrorRefresh==0){lastErrorRefresh=now;refreshCatalog();}
  if(retries>=3)return;final int token=generation;long delay=15000L*(1L<<retries++);retryTask=()->{if(token==generation&&!closing&&player!=null&&(foreground||inPip())){showSignal("Sin señal temporalmente");player.prepare();player.play();}};catalogHandler.postDelayed(retryTask,delay);
 }
 void play(Channel c){
  if(closing||player==null)return;
  if(c.kind.equals("subscription")||c.kind.equals("platform")){new AlertDialog.Builder(this).setTitle(c.name).setMessage(c.kind.equals("subscription")?"Servicio oficial sujeto a cuenta o suscripción. Se abre en su plataforma, sin eludir restricciones.":"Elige únicamente contenido gratuito con anuncios. Omite cualquier oferta Premium. La disponibilidad depende de tu región.").setPositiveButton("Abrir plataforma",(d,w)->{cancelRetry();closeWebPlayer();selected=null;refreshSelected();player.stop();player.clearMediaItems();if(translator!=null)translator.setChannel(false);refreshPip();showSignal("MÉXICO TV\nSelecciona un canal");openOfficial(c.url);}).setNegativeButton("Cancelar",null).show();return;}if(c.kind.equals("external")||c.kind.equals("web")){showMaussan(c);return;}
  closeWebPlayer();
  cancelRetry();generation++;retries=0;if(speech!=null){speech.enable(false);speech.reset();}selected=c;refreshSelected();if(translator!=null)translator.setChannel(c.kind.equals("live")&&!c.language.equals("es")&&!c.language.startsWith("es-"));showSignal("Conectando…");
  MediaItem.Builder item=new MediaItem.Builder().setUri(c.url);
  String lower=c.url.toLowerCase(Locale.ROOT);
  if(lower.contains(".m3u8"))item.setMimeType(MimeTypes.APPLICATION_M3U8);else if(lower.contains(".mpd"))item.setMimeType(MimeTypes.APPLICATION_MPD);
  if(!c.subtitle.isEmpty()&&safeUrl(c.subtitle))item.setSubtitleConfigurations(Collections.singletonList(new MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(c.subtitle)).setMimeType((c.subtitle.toLowerCase(Locale.ROOT).endsWith(".srt")||c.subtitle.contains("trackformat=srt"))?MimeTypes.APPLICATION_SUBRIP:MimeTypes.TEXT_VTT).setLanguage("es").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()));
  player.setMediaItem(item.build());applyVideoLimit();player.prepare();player.play();refreshPip();
 }
 void toggle(){fullscreen=!fullscreen;if(!tvMode())setRequestedOrientation(fullscreen?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);layoutMode();}
 void layoutMode(){
  if(stage==null||filters==null||tabs==null)return;boolean floating=inPip(),compact=fullscreen||floating;
  filters.setVisibility(compact?View.GONE:View.VISIBLE);scroll.setVisibility(compact?View.GONE:View.VISIBLE);tabs.setVisibility(compact?View.GONE:View.VISIBLE);bar.setVisibility(floating?View.GONE:View.VISIBLE);pip.setVisibility(!floating&&supportsPip()?View.VISIBLE:View.GONE);
  full.setContentDescription(fullscreen?"Salir de pantalla completa":"Pantalla completa");stage.setLayoutParams(compact?new LinearLayout.LayoutParams(-1,0,1):new LinearLayout.LayoutParams(-1,dp(videoHeight())));
  video.setUseController(!floating&&!webMode);pip.setVisibility(!floating&&!webMode&&supportsPip()?View.VISIBLE:View.GONE);if(ccButton!=null)ccButton.setVisibility(!floating&&!webMode?View.VISIBLE:View.GONE);signalOverlay.setVisibility(!floating&&signalOverlay.length()>0?View.VISIBLE:View.GONE);
  if(Build.VERSION.SDK_INT>=30){WindowInsetsController controller=getWindow().getInsetsController();if(controller!=null){if(fullscreen&&!floating){controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);controller.hide(WindowInsets.Type.systemBars());}else controller.show(WindowInsets.Type.systemBars());}shell.requestApplyInsets();}
  else {getWindow().getDecorView().setSystemUiVisibility(fullscreen&&!floating?5894:0);shell.setPadding(compact?0:dp(5),compact?0:dp(5),compact?0:dp(5),compact?0:dp(5));}
 }
 boolean canFloat(){return !closing&&supportsPip()&&!webMode&&selected!=null&&player!=null&&player.getPlayWhenReady()&&player.getPlayerError()==null&&player.getPlaybackState()!=Player.STATE_ENDED&&player.getPlaybackState()!=Player.STATE_IDLE;}
 PictureInPictureParams pipParams(){
  PictureInPictureParams.Builder b=new PictureInPictureParams.Builder().setAspectRatio(new Rational(16,9));
  Rect bounds=new Rect();if(stage.getGlobalVisibleRect(bounds))b.setSourceRectHint(bounds);
  if(Build.VERSION.SDK_INT>=31)b.setAutoEnterEnabled(autoPip&&canFloat());
  return b.build();
 }
 void refreshPip(){if(supportsPip()&&!inPip()&&video!=null)try{setPictureInPictureParams(pipParams());}catch(RuntimeException ignored){}}
 boolean enterFloating(){if(!canFloat())return false;try{return enterPictureInPictureMode(pipParams());}catch(RuntimeException e){return false;}}
 @Override public void onUserLeaveHint(){super.onUserLeaveHint();if(autoPip&&supportsPip()&&!inPip())enterFloating();}
 @Override public void onPictureInPictureModeChanged(boolean active,Configuration config){super.onPictureInPictureModeChanged(active,config);if(active)wasFloating=true;layoutMode();applyVideoLimit();updateSpeech();if(!active){refreshPip();new Handler(Looper.getMainLooper()).postDelayed(()->{if(wasFloating&&!inPip()&&!hasWindowFocus()&&!closing)closeApp();},700);}}
 @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);layoutMode();render();}
 @Override public void onBackPressed(){if(fullscreen)toggle();else new AlertDialog.Builder(this).setTitle("¿Salir de México TV?").setMessage("Se detendrá la reproducción.").setNegativeButton("Cancelar",null).setPositiveButton("Salir",(d,w)->closeApp()).show();}
 @Override protected void onStart(){super.onStart();foreground=true;catalogHandler.removeCallbacks(energyTick);catalogHandler.post(energyTick);if(!closing&&(firstRefresh||System.currentTimeMillis()-getPreferences(0).getLong("catalog_updated",0)>6*60*60*1000L)){firstRefresh=false;if(channels.size()<baseChannels.size()+10||System.currentTimeMillis()-getPreferences(0).getLong("catalog_updated",0)>6*60*60*1000L)refreshCatalog();}if(!closing&&player!=null&&wasPlaying){player.play();wasPlaying=false;}updateSpeech();}
 @Override protected void onStop(){super.onStop();foreground=false;catalogHandler.removeCallbacks(energyTick);updateSpeech();if(webPlayer!=null){closeWebPlayer();selected=null;refreshSelected();showSignal("MÉXICO TV\nSelecciona un canal");}if(player!=null&&!inPip()){cancelRetry();if(wasFloating){closeApp();return;}wasPlaying=player.getPlayWhenReady();player.pause();}}
 @Override protected void onResume(){super.onResume();if(!inPip())wasFloating=false;refreshPip();if(webPlayer!=null)webPlayer.onResume();}
 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus&&!inPip())wasFloating=false;}
 void releaseResources(){if(closing)return;closing=true;if(speech!=null)speech.close();closeWebPlayer();if(translator!=null){translator.close();translator=null;}cancelRetry();catalogHandler.removeCallbacksAndMessages(null);generation++;selected=null;refreshSelected();wasPlaying=false;loader.shutdownNow();java.net.HttpURLConnection c=activeConnection;if(c!=null)c.disconnect();if(player!=null){video.setPlayer(null);player.release();player=null;}getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
 void closeApp(){if(closing)return;releaseResources();finishAndRemoveTask();}
 @Override protected void onDestroy(){destroyed=true;releaseResources();super.onDestroy();}
}
