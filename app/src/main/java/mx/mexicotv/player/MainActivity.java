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
 static class Channel { final String name,url,category,country,kind,language,description,subtitle; Channel(String n,String u){this(n,u,"General","mx","live","","","");} Channel(String n,String u,String g,String co,String k,String l,String d,String sub){name=n;url=u;category=g;country=co;kind=k;language=l;description=d;subtitle=sub;} }
 final ArrayList<Channel> channels=new ArrayList<>(); final ArrayList<Channel> baseChannels=new ArrayList<>();
 final ArrayList<Channel> vod=new ArrayList<>(); final ArrayList<String[]> platforms=new ArrayList<>(); final Handler catalogHandler=new Handler(Looper.getMainLooper()); final Runnable autoRefresh=new Runnable(){public void run(){if(!closing){refreshCatalog();catalogHandler.postDelayed(this,6*60*60*1000L);}}};
 final Set<String> favorites=new HashSet<>();
 LinearLayout root,header,bar,rows;
 FrameLayout stage;
 PlayerView video;
 ExoPlayer player;
 EditText search;
 TextView status;
 ScrollView scroll;
 Button fav,full,pip; Spinner categories,countrySpinner; TextView updateInfo; String country="Todos"; final String[] countryCodes={"Todos","mx","ar","bo","cl","co","cr","cu","do","ec","sv","es","gt","hn","ni","pa","py","pe","pr","uy","ve","us","gq","fr","de","it","pt","gb","ch","nl","be","at","ca","se","no","dk","fi","ie","pl","gr","Otros"}; final String[] countryLabels={"Todos los países","México","Argentina","Bolivia","Chile","Colombia","Costa Rica","Cuba","República Dominicana","Ecuador","El Salvador","España","Guatemala","Honduras","Nicaragua","Panamá","Paraguay","Perú","Puerto Rico","Uruguay","Venezuela","EE. UU. Latino","Guinea Ecuatorial","Francia","Alemania","Italia","Portugal","Reino Unido","Suiza","Países Bajos","Bélgica","Austria","Canadá","Suecia","Noruega","Dinamarca","Finlandia","Irlanda","Polonia","Grecia","Otros"}; String category="Todos", section="TV en vivo"; volatile boolean destroyed=false,closing=false,wasFloating=false; LinearLayout tabs,filters,categoryChips,shell,content,cardRow; int cardCount=0,limit=60; HorizontalScrollView chipScroll; Button reset,exit; volatile java.net.HttpURLConnection activeConnection; java.util.concurrent.ExecutorService loader=java.util.concurrent.Executors.newSingleThreadExecutor();
 boolean only=false,fullscreen=false,wasPlaying=false;
 Channel selected;
 int generation=0,retries=0,themeIndex=0; boolean foreground=false,otherLanguages=false;
 long lastErrorRefresh=0; Runnable retryTask,timeoutTask;
 TextView signalOverlay; Button languageButton,countryButton,categoryButton,searchButton;
 final int[][] colors={{0xff0b1525,0xff172c46,0xff294c75},{0xff101114,0xff202329,0xff444850},{0xff0d201c,0xff183a30,0xff28684e},{0xff1b1329,0xff302243,0xff60457f},{0xff241418,0xff3e242c,0xff743c4a},{0xff1b2634,0xff32445b,0xff516c8b}};
 final String[] themeNames={"Azul marino","Negro elegante","Verde petróleo","Violeta oscuro","Rojo vino","Gris azulado"};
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
  player=new ExoPlayer.Builder(this).build();video.setPlayer(player);
  player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredAudioLanguage("es").setPreferredTextLanguage("es").build());
  player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
  player.addListener(new Player.Listener(){
   @Override public void onPlaybackStateChanged(int state){if(selected==null||closing)return;if(state==Player.STATE_BUFFERING){showSignal("Conectando…");armTimeout();}else if(state==Player.STATE_READY){retries=0;cancelRetry();showSignal("");}else if(state==Player.STATE_ENDED){if(selected.kind.equals("live"))signalLost();else showSignal("Reproducción finalizada");}refreshPip();}
   @Override public void onPlayerError(PlaybackException error){if(selected!=null&&!closing)signalLost();}
   @Override public void onIsPlayingChanged(boolean playing){refreshPip();}
  });
  filters=new LinearLayout(this);filters.setGravity(Gravity.CENTER_VERTICAL);root.addView(filters,new LinearLayout.LayoutParams(-1,-2));
  languageButton=button("Español");addButton(filters,languageButton,1.2f,42);languageButton.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Idioma del contenido").setSingleChoiceItems(new String[]{"Español y subtítulos en español","Otros idiomas / no confirmados"},otherLanguages?1:0,(d,i)->{otherLanguages=i==1;limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show());
  countryButton=button("País");addButton(filters,countryButton,1.2f,42);countryButton.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("País").setSingleChoiceItems(countryLabels,Math.max(0,Arrays.asList(countryCodes).indexOf(country)),(d,i)->{country=countryCodes[i];limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show());
  categoryButton=button("Categoría");addButton(filters,categoryButton,1.2f,42);categoryButton.setOnClickListener(v->chooseCategory());
  search=new EditText(this);
  searchButton=button("⌕");searchButton.setContentDescription("Buscar");addButton(filters,searchButton,0.55f,42);searchButton.setOnClickListener(v->searchDialog());
  fav=button("☆");fav.setContentDescription("Mostrar favoritos");addButton(filters,fav,0.55f,42);fav.setOnClickListener(v->{only=!only;limit=60;refreshCategories();render();});
  scroll=new ScrollView(this);scroll.setFillViewport(false);rows=new LinearLayout(this);rows.setOrientation(1);scroll.addView(rows,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  tabs=new LinearLayout(this);tabs.setGravity(Gravity.CENTER_VERTICAL);root.addView(tabs,new LinearLayout.LayoutParams(-1,-2));
  for(String name:new String[]{"TV","Películas","Series","Ajustes","Salir"}){Button t=button(name);t.setTag(name);t.setTextSize(wide()?15:11);addButton(tabs,t,1,46);t.setOnClickListener(v->{if(name.equals("Salir")){closeApp();return;}if(name.equals("Ajustes")){settingsDialog();return;}section=name.equals("TV")?"TV en vivo":name;country="Todos";category="Todos";only=false;limit=60;search.setText("");refreshCategories();render();});}
  updateInfo=new TextView(this);
  readCachedCatalog();refreshCategories();render();layoutMode();
  catalogHandler.post(autoRefresh);
 }
 void showSignal(String message){if(signalOverlay==null)return;signalOverlay.setText(message);signalOverlay.setVisibility(message.isEmpty()||inPip()?View.GONE:View.VISIBLE);}
 void searchDialog(){EditText input=new EditText(this);input.setSingleLine(true);input.setHint("Buscar por nombre");input.setText(search.getText());new AlertDialog.Builder(this).setTitle("Buscar").setView(input).setPositiveButton("Buscar",(d,w)->{search.setText(input.getText());limit=60;refreshCategories();render();}).setNeutralButton("Limpiar",(d,w)->{search.setText("");limit=60;refreshCategories();render();}).setNegativeButton("Cancelar",null).show();}
 void chooseCategory(){String[] groups=section.equals("TV en vivo")?new String[]{"Todos","General","Noticias","Deportes","Cine","Series","Infantil","Música","Cultura","Arte","Documentales","Entretenimiento","Educación","Religión","Otros"}:new String[]{"Todos","Acción","Comedia","Drama","Documental","Documental científico","Animación","Otros"};new AlertDialog.Builder(this).setTitle("Categoría").setSingleChoiceItems(groups,Math.max(0,Arrays.asList(groups).indexOf(category)),(d,i)->{category=groups[i];limit=60;d.dismiss();refreshCategories();render();}).setNegativeButton("Cancelar",null).show();}
 void refreshCategories(){
  languageButton.setText(otherLanguages?"Otros idiomas":"Español");countryButton.setText(country.equals("Todos")?"Países":countryLabel(country));countryButton.setEnabled(section.equals("TV en vivo"));countryButton.setAlpha(countryButton.isEnabled()?1f:0.45f);
  categoryButton.setText(category.equals("Todos")?"Categorías":category);fav.setText(only?"★":"☆");
  styleButton(languageButton,otherLanguages);styleButton(countryButton,!country.equals("Todos"));styleButton(categoryButton,!category.equals("Todos"));styleButton(searchButton,search.length()>0);styleButton(fav,only);
  for(int i=0;i<tabs.getChildCount();i++){Button t=(Button)tabs.getChildAt(i);styleButton(t,section.equals("TV en vivo")?"TV".equals(t.getTag()):section.equals(t.getTag()));}
 }
 void settingsDialog(){String[] opts={"Color de la aplicación","Actualizar señales y catálogo","Restablecer filtros","Limpiar caché de catálogos","Acerca de","Salir completamente"};new AlertDialog.Builder(this).setTitle("Ajustes · México TV").setItems(opts,(d,i)->{switch(i){case 0:new AlertDialog.Builder(this).setTitle("Elige tu color").setSingleChoiceItems(themeNames,themeIndex,(a,n)->{themeIndex=n;getPreferences(0).edit().putInt("theme",n).apply();applyTheme();a.dismiss();}).setNegativeButton("Cerrar",null).show();break;case 1:refreshCatalog();Toast.makeText(this,"Consultando catálogos",Toast.LENGTH_SHORT).show();break;case 2:country="Todos";category="Todos";otherLanguages=false;only=false;search.setText("");limit=60;refreshCategories();render();break;case 3:getPreferences(0).edit().remove("live_catalog_v21").remove("vod_catalog").apply();channels.clear();channels.addAll(baseChannels);vod.clear();render();refreshCatalog();break;case 4:aboutDialog();break;case 5:closeApp();break;}}).show();}
 void applyTheme(){root.setBackgroundColor(bg());shell.setBackgroundColor(bg());for(int i=0;i<bar.getChildCount();i++)styleButton((Button)bar.getChildAt(i),false);refreshCategories();render();}
 void aboutDialog(){LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setGravity(Gravity.CENTER);card.setPadding(dp(22),dp(24),dp(22),dp(24));card.setBackground(panel(accent(),bg(),18));ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_mexico_tv);card.addView(logo,new LinearLayout.LayoutParams(dp(92),dp(92)));TextView brand=text("MÉXICO TV",28);brand.setGravity(Gravity.CENTER);brand.setTypeface(null,android.graphics.Typeface.BOLD);card.addView(brand);TextView ver=text("VERSIÓN 2.1  •  2026",13);ver.setGravity(Gravity.CENTER);card.addView(ver);TextView line=text("Televisión y entretenimiento sin fronteras",15);line.setGravity(Gravity.CENTER);card.addView(line);TextView author=text("Hecho por MARCELLA Software",19);author.setGravity(Gravity.CENTER);author.setTypeface(null,android.graphics.Typeface.BOLD);card.addView(author);TextView info=text("Catálogos públicos y contenido autorizado · "+updateInfo.getText(),12);info.setGravity(Gravity.CENTER);card.addView(info);new AlertDialog.Builder(this).setView(card).setPositiveButton("Cerrar",null).show();}
 String groupName(String raw){
  String g=raw.toLowerCase(Locale.ROOT);
  if(g.contains("movie"))return "Cine";if(g.contains("series"))return "Series";if(g.contains("sport"))return "Deportes";if(g.contains("news"))return "Noticias";if(g.contains("music"))return "Música";if(g.contains("kids")||g.contains("animation"))return "Infantil";if(g.contains("culture"))return "Cultura";if(g.contains("art"))return "Arte";if(g.contains("documentary"))return "Documentales";if(g.contains("entertainment"))return "Entretenimiento";if(g.contains("education"))return "Educación";if(g.contains("religious"))return "Religión";if(g.contains("general")||g.contains("local"))return "General";return "Otros";
 }
 boolean loading=false;
 void refreshCatalog(){if(closing||destroyed||loading)return;loading=true;updateInfo.setText("Actualizando catálogo…");loader.execute(()->{loadVod();loadInternational();runOnUiThread(()->{loading=false;if(!closing&&!destroyed)updateInfo.setText("Última consulta: "+java.text.DateFormat.getDateTimeInstance().format(new Date()));});});}
 String attribute(String line,String key){java.util.regex.Matcher m=java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(key)+"=\"([^\"]*)\"").matcher(line);return m.find()?m.group(1):"";}
 static class Entry {String id,name,url,group;Entry(String i,String n,String u,String g){id=i;name=n;url=u;group=g;}}
 ArrayList<Entry> readPlaylist(String source)throws Exception{
  ArrayList<Entry> result=new ArrayList<>();java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(source).openConnection();activeConnection=c;
  try{if(closing)throw new IOException("Cerrado");c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setRequestProperty("User-Agent","MexicoTV/2.0.1");c.setUseCaches(false);
   try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){String line,name="",id="",group="";while(!closing&&(line=r.readLine())!=null&&result.size()<12000){line=line.trim();if(line.startsWith("#EXTINF:")){int comma=line.indexOf(',');name=comma>=0?line.substring(comma+1).trim():"";id=attribute(line,"tvg-id");group=attribute(line,"group-title");}else if(!name.isEmpty()&&(line.startsWith("https://")||line.startsWith("http://"))){String g=group.toLowerCase(Locale.ROOT);if(!g.contains("adult")&&!g.contains("xxx"))result.add(new Entry(id,name,line,group));name="";}}}
  }finally{c.disconnect();activeConnection=null;}return result;
 }
 String originCode(String id){int dot=id.lastIndexOf('.');if(dot>=0&&id.length()==dot+3){String co=id.substring(dot+1).toLowerCase(Locale.ROOT);if(Arrays.asList(countryCodes).contains(co))return co;}return "Otros";}
 void publishLive(ArrayList<Channel> found,String message){ArrayList<Channel> snapshot=new ArrayList<>(found);runOnUiThread(()->{if(closing||destroyed)return;LinkedHashMap<String,Channel> merged=new LinkedHashMap<>();for(Channel c:channels)merged.put(c.country+"|"+c.url,c);for(Channel c:snapshot)merged.put(c.country+"|"+c.url,c);channels.clear();channels.addAll(merged.values());saveLiveCache();updateInfo.setText(message+" · "+channels.size()+" señales");render();});}
 void loadInternational(){
  ArrayList<Channel> found=new ArrayList<>();HashSet<String> ids=new HashSet<>(),urls=new HashSet<>();
  try{for(Entry e:readPlaylist("https://iptv-org.github.io/iptv/languages/spa.m3u")){if(!e.id.isEmpty())ids.add(e.id);urls.add(e.url);found.add(new Channel(e.name,e.url,groupName(e.group),originCode(e.id),"live","es","",""));}if(found.isEmpty())throw new IOException("Lista vacía");publishLive(found,"Lista en español cargada");}catch(Exception e){runOnUiThread(()->{if(!closing)updateInfo.setText("No se pudo obtener la lista en español; se conserva la copia anterior.");});return;}
  for(String co:countryCodes){if(closing)return;if(co.length()!=2)continue;try{ArrayList<Channel> regional=new ArrayList<>();for(Entry e:readPlaylist("https://iptv-org.github.io/iptv/countries/"+co+".m3u")){if(ids.contains(e.id)||urls.contains(e.url))regional.add(new Channel(e.name,e.url,groupName(e.group),co,"live","es","",""));}if(!regional.isEmpty())publishLive(regional,"Actualizado: "+countryLabel(co));}catch(Exception ignored){}}
 }
 void openOfficial(String url){try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Exception e){Toast.makeText(this,"No hay navegador disponible",Toast.LENGTH_SHORT).show();}}
 void render(){
  rows.removeAllViews();cardRow=null;cardCount=0;String q=search.getText().toString().toLowerCase(Locale.ROOT);
  if(section.equals("Inicio")&&q.isEmpty()){renderHome();return;}
  if(section.equals("Ajustes")){renderSettings();return;}
  if(section.equals("Favoritos")){rows.addView(text("Mis favoritos",24));HashSet<String> seen=new HashSet<>();for(Channel c:channels)if(favorites.contains(c.url)&&seen.add(c.url))addRow(c,false);for(Channel c:vod)if(favorites.contains(c.url)&&seen.add(c.url))addRow(c,true);if(seen.isEmpty())rows.addView(text("Marca una estrella para guardar un contenido.",15));return;}
  if(!section.equals("TV en vivo")&&!section.equals("Inicio")){
   rows.addView(text(section+" bajo demanda",22));
   int count=0;String kind=section.equals("Películas")?"movie":"series";
   for(Channel c:vod){if(!kind.equals(c.kind)||(only&&!favorites.contains(c.url))||!c.name.toLowerCase(Locale.ROOT).contains(q))continue;count++;addRow(c,true);}
   if(count==0)rows.addView(text("No hay títulos disponibles con estos filtros. Los títulos autorizados aparecerán al actualizar el catálogo.",14));
   if(!only){rows.addView(text("Plataformas externas oficiales",16));for(String[] site:platforms){if(!site[0].toLowerCase(Locale.ROOT).contains(q))continue;Button b=button(site[0]+" · Abrir catálogo");rows.addView(b);b.setOnClickListener(v->openOfficial(site[1]));}}
   return;
  }
  int matches=0;
  rows.addView(text(only?"Favoritos":category+" · TV en vivo",18));
  ArrayList<Channel> ordered=new ArrayList<>(channels);ordered.sort((a,b)->a.name.compareToIgnoreCase(b.name));
  HashSet<String> visibleUrls=new HashSet<>();
  for(Channel c:ordered){if((!country.equals("Todos")&&!country.equals(c.country)&&!only)||(!category.equals("Todos")&&!only&&!category.equals(c.category))||(only&&!favorites.contains(c.url))||!c.name.toLowerCase(Locale.ROOT).contains(q))continue;
   if(!visibleUrls.add(c.url))continue;matches++;if(matches<=limit)addRow(c,false);
  }
  if(matches>limit){Button more=button("Mostrar más · "+(matches-limit));rows.addView(more);more.setOnClickListener(v->{limit+=60;render();});}
  if(matches==0)rows.addView(text(loading?"Cargando señales del catálogo…":"No hay señales para estos filtros. Prueba Todos o Actualizar.",16));
 }
 android.graphics.drawable.GradientDrawable panel(int a,int b,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
 void heading(String title,String subtitle){cardRow=null;cardCount=0;TextView t=text(title,22);t.setTypeface(null,android.graphics.Typeface.BOLD);rows.addView(t);if(!subtitle.isEmpty()){TextView sub=text(subtitle,13);sub.setTextColor(0xff9eb6d2);rows.addView(sub);}}
 void navigate(String name,String co,String g){section=name;country=co;category=g;only=false;limit=60;search.setText("");countrySpinner.setSelection(Math.max(0,Arrays.asList(countryCodes).indexOf(co)));refreshCategories();render();}
 void renderHome(){
  LinearLayout hero=new LinearLayout(this);hero.setOrientation(1);hero.setPadding(dp(20),dp(18),dp(20),dp(18));hero.setBackground(panel(0xff254b79,0xff101d35,20));
  TextView brand=text("MÉXICO TV",30);brand.setTypeface(null,android.graphics.Typeface.BOLD);hero.addView(brand);hero.addView(text("MARCELLA SOFTWARE  ·  2.0",12));hero.addView(text("Entretenimiento sin fronteras",21));hero.addView(text("Televisión y cine en español",15));Button explore=button("Explorar televisión");hero.addView(explore);explore.setOnClickListener(v->navigate("TV en vivo","Todos","Todos"));rows.addView(hero);
  heading("Televisión internacional","Selecciona una región");LinearLayout region=new LinearLayout(this);rows.addView(region);for(String[] p:new String[][]{{"México","mx"},{"España","es"},{"EE. UU. Latino","us"}}){Button b=button(p[0]);region.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->navigate("TV en vivo",p[1],"Todos"));}
  for(String g:new String[]{"Deportes","Cine","Noticias","Música","Infantil"}){heading(g,"");int n=0;HashSet<String> seen=new HashSet<>();for(Channel c:channels)if(c.category.equals(g)&&seen.add(c.url)&&n++<4)addRow(c,false);if(n==0)rows.addView(text("Explora el catálogo actualizado",13));}
  heading("Películas y series","Contenido bajo demanda");for(Channel c:vod)addRow(c,true);
 }
 void renderSettings(){heading("Ajustes","México TV · MARCELLA Software");Button r=button("Actualizar catálogo ahora");rows.addView(r);r.setOnClickListener(v->refreshCatalog());Button c=button("Limpiar caché de catálogos");rows.addView(c);c.setOnClickListener(v->{getPreferences(0).edit().remove("live_catalog").remove("vod_catalog").apply();channels.clear();channels.addAll(baseChannels);vod.clear();refreshCatalog();render();});Button e=button("Salir completamente");rows.addView(e);e.setOnClickListener(v->closeApp());}
 void addRow(Channel c,boolean movie){
  int cols=tvMode()?4:(getResources().getConfiguration().screenWidthDp>=600?3:2);
  if(cardRow==null||cardCount%cols==0){cardRow=new LinearLayout(this);rows.addView(cardRow,new LinearLayout.LayoutParams(-1,-2));}
  LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setPadding(dp(9),dp(9),dp(9),dp(9));tile.setBackground(panel(0xff203c60,0xff14243c,14));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));cardRow.addView(tile,lp);cardCount++;
  TextView artwork=text(movie?"▶":c.name.substring(0,Math.min(2,c.name.length())).toUpperCase(Locale.ROOT),30);artwork.setGravity(Gravity.CENTER);artwork.setBackground(panel(0xff355b88,0xff172e4d,10));tile.addView(artwork,new LinearLayout.LayoutParams(-1,dp(tvMode()?86:74)));
  TextView title=text(c.name,15);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setTypeface(null,android.graphics.Typeface.BOLD);tile.addView(title,new LinearLayout.LayoutParams(-1,dp(tvMode()?62:52)));
  TextView meta=text(movie?c.language:c.category+" · "+countryLabel(c.country),11);meta.setMaxLines(1);meta.setTextColor(0xffa5bddb);tile.addView(meta);
  tile.setFocusable(true);tile.setClickable(true);tile.setOnFocusChangeListener((v,focus)->tile.setBackground(focus?panel(0xff507fb7,0xff294d77,14):panel(0xff203c60,0xff14243c,14)));tile.setOnClickListener(v->play(c));
  Button star=button(favorites.contains(c.url)?"★ Guardado":"☆ Favorito");tile.addView(star);star.setOnClickListener(v->{if(!favorites.add(c.url))favorites.remove(c.url);getPreferences(0).edit().putStringSet("favorites",new HashSet<>(favorites)).apply();star.setText(favorites.contains(c.url)?"★ Guardado":"☆ Favorito");});
 }
 String countryLabel(String code){for(int i=0;i<countryCodes.length;i++)if(countryCodes[i].equals(code))return countryLabels[i];return code.toUpperCase(Locale.ROOT);}
 boolean safeUrl(String url){return url.startsWith("https://")&&android.net.Uri.parse(url).getHost()!=null;}
 void applyVod(String json)throws Exception{
  org.json.JSONObject rootJson=new org.json.JSONObject(json);if(rootJson.getInt("schema")!=1)throw new IOException("Formato incompatible");
  ArrayList<Channel> next=new ArrayList<>();HashSet<String> seen=new HashSet<>();org.json.JSONArray items=rootJson.getJSONArray("items");
  for(int i=0;i<items.length()&&i<5000;i++){org.json.JSONObject x=items.getJSONObject(i);String k=x.optString("kind"),u=x.optString("url"),lang=x.optString("language"),sub=x.optString("subtitle"),title=x.optString("title").trim();if(!k.equals("movie")&&!k.equals("series"))continue;if(!safeUrl(u)||title.isEmpty()||!seen.add(u)||!x.optBoolean("authorized")||!(lang.equals("es")||lang.equals("es-419")||lang.equals("es-ES")||(lang.equals("sub-es")&&safeUrl(sub))))continue;next.add(new Channel(title,u,x.optString("genre"),"",k,lang,x.optString("description"),sub));}
  ArrayList<String[]> sites=new ArrayList<>();org.json.JSONArray a=rootJson.optJSONArray("platforms");if(a!=null)for(int i=0;i<a.length()&&i<50;i++){org.json.JSONObject o=a.getJSONObject(i);if(safeUrl(o.optString("url")))sites.add(new String[]{o.optString("name"),o.optString("url")});}
  vod.clear();vod.addAll(next);platforms.clear();platforms.addAll(sites);
 }
 void loadVod(){
  try{java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL("https://raw.githubusercontent.com/marceya/tvmexico/main/catalog/vod.json").openConnection();activeConnection=c;c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setUseCaches(false);StringBuilder buf=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){String line;while(!closing&&(line=r.readLine())!=null){buf.append(line);if(buf.length()>2000000)throw new IOException("Catálogo demasiado grande");}}finally{c.disconnect();activeConnection=null;}String json=buf.toString();runOnUiThread(()->{if(closing||destroyed)return;try{applyVod(json);getPreferences(0).edit().putString("vod_catalog",json).apply();render();}catch(Exception ignored){Toast.makeText(this,"Catálogo VOD inválido; conservando copia anterior",Toast.LENGTH_SHORT).show();}});}catch(Exception ignored){runOnUiThread(()->{if(!closing&&!destroyed)Toast.makeText(this,"VOD sin conexión; conservando catálogo anterior",Toast.LENGTH_SHORT).show();});}
 }
 void saveLiveCache(){try{org.json.JSONArray a=new org.json.JSONArray();for(Channel c:channels){org.json.JSONObject o=new org.json.JSONObject();o.put("name",c.name);o.put("url",c.url);o.put("category",c.category);o.put("country",c.country);a.put(o);}getPreferences(0).edit().putString("live_catalog",a.toString()).apply();}catch(Exception ignored){}}
 void readCachedCatalog(){try{org.json.JSONArray a=new org.json.JSONArray(getPreferences(0).getString("live_catalog","[]"));if(a.length()>0){ArrayList<Channel> list=new ArrayList<>();for(int i=0;i<a.length()&&i<10000;i++){org.json.JSONObject o=a.getJSONObject(i);list.add(new Channel(o.getString("name"),o.getString("url"),o.getString("category"),o.getString("country"),"live","es","",""));}channels.clear();channels.addAll(list);}}catch(Exception ignored){}try{applyVod(getPreferences(0).getString("vod_catalog","{\"schema\":1,\"items\":[],\"platforms\":[{\"name\":\"ViX\",\"url\":\"https://vix.com/\"},{\"name\":\"Pluto TV\",\"url\":\"https://pluto.tv/\"}]}"));}catch(Exception ignored){}}
 void play(Channel c){
  if(closing||player==null)return;
  selected=c;stage.setVisibility(View.VISIBLE);int token=++generation;status.setText("Conectando: "+c.name);
  MediaItem.Builder item=new MediaItem.Builder().setUri(c.url);
  String lower=c.url.toLowerCase(Locale.ROOT);
  if(lower.contains(".m3u8"))item.setMimeType(MimeTypes.APPLICATION_M3U8);
  else if(lower.contains(".mpd"))item.setMimeType(MimeTypes.APPLICATION_MPD);
  if(!c.subtitle.isEmpty()&&safeUrl(c.subtitle))item.setSubtitleConfigurations(Collections.singletonList(new MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(c.subtitle)).setMimeType((c.subtitle.toLowerCase(Locale.ROOT).endsWith(".srt")||c.subtitle.contains("trackformat=srt"))?MimeTypes.APPLICATION_SUBRIP:MimeTypes.TEXT_VTT).setLanguage("es").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()));
  player.setMediaItem(item.build());player.prepare();player.play();refreshPip();
  new Handler(Looper.getMainLooper()).postDelayed(()->{if(token==generation&&player!=null&&player.getPlaybackState()==Player.STATE_BUFFERING){status.setText("La señal tarda en responder: "+c.name);}},25000);
 }
 void toggle(){fullscreen=!fullscreen;setRequestedOrientation(fullscreen?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);layoutMode();}
 void layoutMode(){
  boolean floating=inPip(),compact=fullscreen||floating;
  header.setVisibility(compact?View.GONE:View.VISIBLE);search.setVisibility(compact?View.GONE:View.VISIBLE);tabs.setVisibility(compact?View.GONE:View.VISIBLE);stage.setVisibility(selected!=null||compact?View.VISIBLE:View.GONE);filters.setVisibility(compact?View.GONE:View.VISIBLE);countrySpinner.setVisibility(!compact&&section.equals("TV en vivo")?View.VISIBLE:View.GONE);updateInfo.setVisibility(compact?View.GONE:View.VISIBLE);categories.setVisibility(View.GONE);chipScroll.setVisibility(!compact&&section.equals("TV en vivo")?View.VISIBLE:View.GONE);scroll.setVisibility(compact?View.GONE:View.VISIBLE);
  bar.setVisibility(floating?View.GONE:View.VISIBLE);fav.setVisibility(compact?View.GONE:View.VISIBLE);pip.setVisibility(!compact&&supportsPip()?View.VISIBLE:View.GONE);
  full.setText(fullscreen?"Salir de pantalla completa":"Pantalla completa");
  stage.setLayoutParams(compact?new LinearLayout.LayoutParams(-1,0,1):new LinearLayout.LayoutParams(-1,dp(videoHeight())));
  video.setUseController(!floating);
  if(Build.VERSION.SDK_INT>=30){
   WindowInsetsController controller=getWindow().getInsetsController();
   if(controller!=null){if(fullscreen&&!floating){controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);controller.hide(WindowInsets.Type.systemBars());}else controller.show(WindowInsets.Type.systemBars());}
  }else getWindow().getDecorView().setSystemUiVisibility(fullscreen&&!floating?5894:0);
  if(Build.VERSION.SDK_INT>=35)shell.requestApplyInsets();else root.setPadding(compact?0:dp(8),compact?0:dp(8),compact?0:dp(8),compact?0:dp(8));
 }
 boolean canFloat(){return !closing&&supportsPip()&&selected!=null&&player!=null&&player.getPlayWhenReady()&&player.getPlayerError()==null&&player.getPlaybackState()!=Player.STATE_ENDED;}
 PictureInPictureParams pipParams(){
  PictureInPictureParams.Builder b=new PictureInPictureParams.Builder().setAspectRatio(new Rational(16,9));
  Rect bounds=new Rect();if(video.getGlobalVisibleRect(bounds))b.setSourceRectHint(bounds);
  if(Build.VERSION.SDK_INT>=31)b.setAutoEnterEnabled(canFloat());
  return b.build();
 }
 void refreshPip(){if(supportsPip()&&Build.VERSION.SDK_INT>=31&&!inPip()&&video!=null)try{setPictureInPictureParams(pipParams());}catch(IllegalStateException ignored){}}
 boolean enterFloating(){if(!canFloat())return false;try{return enterPictureInPictureMode(pipParams());}catch(IllegalStateException|IllegalArgumentException e){return false;}}
 @Override public void onUserLeaveHint(){super.onUserLeaveHint();if(Build.VERSION.SDK_INT>=26&&Build.VERSION.SDK_INT<31)enterFloating();}
 @Override public void onPictureInPictureModeChanged(boolean active,Configuration config){super.onPictureInPictureModeChanged(active,config);if(active)wasFloating=true;layoutMode();if(!active){refreshPip();new Handler(Looper.getMainLooper()).postDelayed(()->{if(wasFloating&&!inPip()&&!hasWindowFocus()&&!closing)closeApp();},700);}}
 @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);layoutMode();}
 @Override public void onBackPressed(){if(fullscreen)toggle();else if(!section.equals("Inicio"))navigate("Inicio","Todos","Todos");else new AlertDialog.Builder(this).setTitle("¿Salir de México TV?").setMessage("Se detendrá la reproducción.").setNegativeButton("Cancelar",null).setPositiveButton("Salir",(d,w)->closeApp()).show();}
 @Override protected void onStart(){super.onStart();if(!closing&&player!=null&&wasPlaying){player.play();wasPlaying=false;}}
 @Override protected void onStop(){super.onStop();if(player!=null&&!inPip()){if(wasFloating){closeApp();return;}wasPlaying=player.getPlayWhenReady();player.pause();}}
 @Override protected void onResume(){super.onResume();if(!inPip())wasFloating=false;}
 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus&&!inPip())wasFloating=false;}
 void releaseResources(){closing=true;catalogHandler.removeCallbacksAndMessages(null);generation++;selected=null;wasPlaying=false;loader.shutdownNow();java.net.HttpURLConnection c=activeConnection;if(c!=null)c.disconnect();if(player!=null){video.setPlayer(null);player.release();player=null;}getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
 void closeApp(){if(closing)return;releaseResources();finishAndRemoveTask();}
 @Override protected void onDestroy(){destroyed=true;releaseResources();super.onDestroy();}
}
