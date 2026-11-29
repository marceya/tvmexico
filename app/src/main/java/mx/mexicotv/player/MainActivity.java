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
 Button fav,full,pip; Spinner categories,countrySpinner; TextView updateInfo; String country="Todos"; final String[] countryCodes={"Todos","mx","ar","bo","cl","co","cr","cu","do","ec","sv","es","gt","hn","ni","pa","py","pe","pr","uy","ve","us","gq","fr","de","it","pt","gb","ch","nl","be","at","ca","se","no","dk","fi","ie","pl","gr","Otros"}; final String[] countryLabels={"Todos los países","México","Argentina","Bolivia","Chile","Colombia","Costa Rica","Cuba","República Dominicana","Ecuador","El Salvador","España","Guatemala","Honduras","Nicaragua","Panamá","Paraguay","Perú","Puerto Rico","Uruguay","Venezuela","EE. UU. Latino","Guinea Ecuatorial","Francia","Alemania","Italia","Portugal","Reino Unido","Suiza","Países Bajos","Bélgica","Austria","Canadá","Suecia","Noruega","Dinamarca","Finlandia","Irlanda","Polonia","Grecia","Otros"}; String category="Todos", section="Inicio"; volatile boolean destroyed=false,closing=false,wasFloating=false; LinearLayout tabs,filters,categoryChips,shell,content,cardRow; int cardCount=0,limit=60; HorizontalScrollView chipScroll; Button reset,exit; volatile java.net.HttpURLConnection activeConnection; java.util.concurrent.ExecutorService loader=java.util.concurrent.Executors.newSingleThreadExecutor();
 boolean only=false,fullscreen=false,wasPlaying=false;
 Channel selected;
 int generation=0;
 boolean tvMode(){return getPackageManager().hasSystemFeature("android.software.leanback")||getPackageManager().hasSystemFeature("android.hardware.type.television")||((getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION);}
 int videoHeight(){return Math.max(120,Math.min(tvMode()?300:240,getResources().getConfiguration().screenHeightDp/3));}
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(0xffe1e9f5);t.setTextSize(size+(tvMode()?3:0));t.setPadding(dp(12),dp(8),dp(12),dp(8));return t;}
 Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(0xffe1e9f5);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff254263));b.setFocusable(true);b.setOnFocusChangeListener((v,focus)->{v.setAlpha(focus?1f:0.88f);v.setScaleX(focus?1.035f:1f);v.setScaleY(focus?1.035f:1f);});return b;}
 boolean supportsPip(){return !tvMode() && Build.VERSION.SDK_INT>=26 && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);}
 boolean inPip(){return Build.VERSION.SDK_INT>=26 && isInPictureInPictureMode();}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  favorites.addAll(getPreferences(0).getStringSet("favorites",Collections.emptySet()));
  try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("channels.txt"),"UTF-8"))){
   String line,name="";while((line=r.readLine())!=null){line=line.trim();if(line.isEmpty())continue;if(line.startsWith("http://")||line.startsWith("https://"))channels.add(new Channel(name,line));else name=line;}
  }catch(IOException e){Toast.makeText(this,"No se pudo leer la lista",Toast.LENGTH_LONG).show();}
  baseChannels.addAll(channels);
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff0b1424);
  shell=new LinearLayout(this);shell.setBackgroundColor(0xff0b1424);shell.setOrientation(tvMode()?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);setContentView(shell);shell.addView(root,new LinearLayout.LayoutParams(tvMode()?0:-1,tvMode()?-1:0,1));
  if(Build.VERSION.SDK_INT>=35)shell.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());boolean compact=fullscreen||inPip();v.setPadding(compact?0:x.left+dp(8),compact?0:x.top+dp(8),compact?0:x.right+dp(8),compact?0:x.bottom+dp(8));return i;});
  else root.setPadding(dp(8),dp(8),dp(8),dp(8));
  header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);root.addView(header);
  status=text("México TV · "+channels.size()+" señales",18);header.addView(status,new LinearLayout.LayoutParams(0,-2,1));
  Button about=button("Acerca de");header.addView(about);exit=button("Salir");header.addView(exit);exit.setOnClickListener(v->closeApp());about.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("México TV").setMessage("Versión 2.0.1\nTelevisión y entretenimiento en español\n\nHecho por MARCELLA Software\n2026").setPositiveButton("Cerrar",null).show());
  stage=new FrameLayout(this);stage.setVisibility(View.GONE);stage.setBackgroundColor(Color.BLACK);root.addView(stage,new LinearLayout.LayoutParams(-1,dp(videoHeight())));
  video=new PlayerView(this);video.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);video.setUseController(true);video.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);video.setKeepContentOnPlayerReset(false);
  stage.addView(video,new FrameLayout.LayoutParams(-1,-1));
  player=new ExoPlayer.Builder(this).build();video.setPlayer(player);
  player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredAudioLanguage("es").setPreferredTextLanguage("es").build());
  player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
  player.addListener(new Player.Listener(){
   @Override public void onPlaybackStateChanged(int state){if(selected==null)return;if(state==Player.STATE_BUFFERING)status.setText("Conectando: "+selected.name);else if(state==Player.STATE_READY)status.setText(selected.kind.equals("live")?selected.name:selected.name+" · "+selected.description);else if(state==Player.STATE_ENDED)status.setText("Transmisión finalizada: "+selected.name);refreshPip();}
   @Override public void onPlayerError(PlaybackException error){if(selected!=null)status.setText("Señal no disponible: "+selected.name);Toast.makeText(MainActivity.this,"No se pudo reproducir esta señal",Toast.LENGTH_SHORT).show();refreshPip();}
   @Override public void onIsPlayingChanged(boolean playing){refreshPip();}
  });
  bar=new LinearLayout(this);root.addView(bar);
  fav=button("Favoritos");full=button("Pantalla completa");pip=button("Flotante");
  bar.addView(fav,new LinearLayout.LayoutParams(0,-2,1));bar.addView(full,new LinearLayout.LayoutParams(0,-2,1));bar.addView(pip,new LinearLayout.LayoutParams(0,-2,1));
  pip.setVisibility(supportsPip()?View.VISIBLE:View.GONE);
  fav.setOnClickListener(v->{only=!only;fav.setText(only?"Todos":"Favoritos");render();});
  full.setOnClickListener(v->toggle());pip.setOnClickListener(v->{if(!enterFloating())Toast.makeText(this,"Activa Imagen en imagen en ajustes de Android e inicia un canal.",Toast.LENGTH_LONG).show();});
  search=new EditText(this);search.setSingleLine(true);search.setHint("Buscar canal…");root.addView(search);
  tabs=new LinearLayout(this);tabs.setOrientation(tvMode()?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);tabs.setPadding(dp(6),dp(8),dp(6),dp(8));tabs.setBackgroundColor(0xff122239);if(tvMode())shell.addView(tabs,0,new LinearLayout.LayoutParams(dp(155),-1));else shell.addView(tabs,new LinearLayout.LayoutParams(-1,-2));
  for(String name:new String[]{"Inicio","TV en vivo","Películas","Series","Favoritos","Ajustes"}){Button tab=button(name);tabs.addView(tab,tvMode()?new LinearLayout.LayoutParams(-1,dp(48)):new LinearLayout.LayoutParams(0,dp(58),1));tab.setTextSize(tvMode()?15:10);tab.setMinWidth(0);tab.setMinimumWidth(0);tab.setPadding(dp(2),0,dp(2),0);tab.setOnClickListener(v->{section=name;only=name.equals("Favoritos");limit=60;country="Todos";if(countrySpinner!=null)countrySpinner.setSelection(0);fav.setText("Favoritos");search.setText("");category="Todos";refreshCategories();render();});}
  filters=new LinearLayout(this);root.addView(filters);
  categories=new Spinner(this);filters.addView(categories,new LinearLayout.LayoutParams(0,-2,1));
  reset=button("Restablecer");filters.addView(reset);reset.setOnClickListener(v->{section="TV en vivo";category="Todos";country="Todos";countrySpinner.setSelection(0);only=false;fav.setText("Favoritos");search.setText("");refreshCategories();render();});
  Button refresh=button("↻");filters.addView(refresh);refresh.setOnClickListener(v->refreshCatalog());
  countrySpinner=new Spinner(this);
  ArrayAdapter<String> ca=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,countryLabels);ca.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);countrySpinner.setAdapter(ca);root.addView(countrySpinner);
  countrySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){country=countryCodes[pos];if(rows!=null)render();}public void onNothingSelected(AdapterView<?> parent){}});
  updateInfo=text("Catálogo: preparando actualización",12);root.addView(updateInfo);
  chipScroll=new HorizontalScrollView(this);chipScroll.setHorizontalScrollBarEnabled(false);categoryChips=new LinearLayout(this);chipScroll.addView(categoryChips);root.addView(chipScroll);
  scroll=new ScrollView(this);rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){render();}public void afterTextChanged(Editable e){}});
  refreshCategories();

  readCachedCatalog();render();
  catalogHandler.post(autoRefresh);
 }
 void refreshCategories(){
  String[] groups={"Todos","General","Noticias","Deportes","Cine","Series","Infantil","Música","Cultura","Arte","Documentales","Entretenimiento","Educación","Religión","Otros"};
  ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,groups);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);categories.setAdapter(a);categories.setSelection(Math.max(0,Arrays.asList(groups).indexOf(category)));
  countrySpinner.setVisibility(section.equals("TV en vivo")?View.VISIBLE:View.GONE);
  categories.setVisibility(View.GONE);chipScroll.setVisibility(section.equals("TV en vivo")?View.VISIBLE:View.GONE);categoryChips.removeAllViews();for(String g:groups){Button chip=button(g);categoryChips.addView(chip);chip.setBackgroundTintList(android.content.res.ColorStateList.valueOf(g.equals(category)?0xff3668a0:0xff254263));chip.setOnClickListener(v->{category=g;only=false;fav.setText("Favoritos");refreshCategories();render();});}
  for(int i=0;i<tabs.getChildCount();i++){Button b=(Button)tabs.getChildAt(i);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(b.getText().toString().equals(section)?0xff3668a0:0xff254263));}
  search.setHint(section.equals("TV en vivo")?"Buscar canal…":"Buscar título o plataforma…");
 }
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
