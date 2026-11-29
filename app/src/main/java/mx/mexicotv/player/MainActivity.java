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
 static class Channel { final String name,url,category; Channel(String n,String u){this(n,u,"México");} Channel(String n,String u,String g){name=n;url=u;category=g;} }
 final ArrayList<Channel> channels=new ArrayList<>();
 final Set<String> favorites=new HashSet<>();
 LinearLayout root,header,bar,rows;
 FrameLayout stage;
 PlayerView video;
 ExoPlayer player;
 EditText search;
 TextView status;
 ScrollView scroll;
 Button fav,full,pip; Spinner categories; String category="México"; boolean destroyed=false;
 boolean only=false,fullscreen=false,wasPlaying=false;
 Channel selected;
 int generation=0;
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(size);t.setPadding(dp(12),dp(8),dp(12),dp(8));return t;}
 Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);return b;}
 boolean supportsPip(){return Build.VERSION.SDK_INT>=26 && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);}
 boolean inPip(){return Build.VERSION.SDK_INT>=26 && isInPictureInPictureMode();}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  favorites.addAll(getPreferences(0).getStringSet("favorites",Collections.emptySet()));
  try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("channels.txt"),"UTF-8"))){
   String line,name="";while((line=r.readLine())!=null){line=line.trim();if(line.isEmpty())continue;if(line.startsWith("http://")||line.startsWith("https://"))channels.add(new Channel(name,line));else name=line;}
  }catch(IOException e){Toast.makeText(this,"No se pudo leer la lista",Toast.LENGTH_LONG).show();}
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff10151c);
  if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());boolean compact=fullscreen||inPip();v.setPadding(compact?0:x.left+dp(8),compact?0:x.top+dp(8),compact?0:x.right+dp(8),compact?0:x.bottom+dp(8));return i;});
  else root.setPadding(dp(8),dp(8),dp(8),dp(8));
  setContentView(root);
  header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);root.addView(header);
  status=text("México TV · "+channels.size()+" señales",18);header.addView(status,new LinearLayout.LayoutParams(0,-2,1));
  Button about=button("Acerca de");header.addView(about);about.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("México TV").setMessage("Versión 1.2\nTelevisión mexicana en vivo\n\nHecho por MARCELLA Software\n2026").setPositiveButton("Cerrar",null).show());
  stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);root.addView(stage,new LinearLayout.LayoutParams(-1,dp(220)));
  video=new PlayerView(this);video.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);video.setUseController(true);video.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);video.setKeepContentOnPlayerReset(false);
  stage.addView(video,new FrameLayout.LayoutParams(-1,-1));
  player=new ExoPlayer.Builder(this).build();video.setPlayer(player);
  player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredAudioLanguage("es").setPreferredTextLanguage("es").build());
  player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
  player.addListener(new Player.Listener(){
   @Override public void onPlaybackStateChanged(int state){if(selected==null)return;if(state==Player.STATE_BUFFERING)status.setText("Conectando: "+selected.name);else if(state==Player.STATE_READY)status.setText(selected.name);else if(state==Player.STATE_ENDED)status.setText("Transmisión finalizada: "+selected.name);refreshPip();}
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
  categories=new Spinner(this);root.addView(categories);
  scroll=new ScrollView(this);rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){render();}public void afterTextChanged(Editable e){}});
  refreshCategories();
  categories.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int i,long id){category=String.valueOf(p.getItemAtPosition(i));render();}public void onNothingSelected(android.widget.AdapterView<?> p){}});
  render();
  new Thread(()->loadInternational()).start();
 }
 void refreshCategories(){
  java.util.TreeSet<String> groups=new java.util.TreeSet<>();
  for(Channel c:channels)groups.add(c.category);
  ArrayList<String> options=new ArrayList<>();options.add("México");options.add("Todas");groups.remove("México");options.addAll(groups);options.add("VOD · Plataformas oficiales");
  ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,options);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);categories.setAdapter(a);categories.setSelection(Math.max(0,options.indexOf(category)));
 }
 void loadInternational(){
  ArrayList<Channel> found=new ArrayList<>();
  try{
   java.net.HttpURLConnection connection=(java.net.HttpURLConnection)new java.net.URL("https://iptv-org.github.io/iptv/languages/spa.m3u").openConnection();
   connection.setConnectTimeout(15000);connection.setReadTimeout(20000);
   try(BufferedReader r=new BufferedReader(new InputStreamReader(connection.getInputStream(),"UTF-8"))){
    String line,name="",group="General";
    while((line=r.readLine())!=null&&found.size()<10000){
     line=line.trim();
     if(line.startsWith("#EXTINF:")){
      int comma=line.indexOf(',');name=comma>=0?line.substring(comma+1).trim():"";
      java.util.regex.Matcher m=java.util.regex.Pattern.compile("group-title=\"([^\"]*)\"").matcher(line);group=m.find()?m.group(1):"General";
     }else if(line.startsWith("https://")&&!name.isEmpty()){
      if(!group.toLowerCase(Locale.ROOT).contains("xxx")&&!group.toLowerCase(Locale.ROOT).contains("adult"))found.add(new Channel(name,line,"Internacional · "+group));
      name="";
     }
    }
   }finally{connection.disconnect();}
   runOnUiThread(()->{if(destroyed)return;HashSet<String> seen=new HashSet<>();for(Channel c:channels)seen.add(c.url);for(Channel c:found)if(seen.add(c.url))channels.add(c);refreshCategories();render();});
  }catch(Exception e){runOnUiThread(()->{if(!destroyed)Toast.makeText(this,"Catálogo internacional no disponible; se conserva México.",Toast.LENGTH_SHORT).show();});}
 }
 void openOfficial(String url){try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Exception e){Toast.makeText(this,"No hay navegador disponible",Toast.LENGTH_SHORT).show();}}
 void render(){
  rows.removeAllViews();String q=search.getText().toString().toLowerCase(Locale.ROOT);
  if(category.equals("VOD · Plataformas oficiales")){String[][] sites={{"ViX · Películas y series en español","https://vix.com/"},{"Pluto TV · Bajo demanda","https://pluto.tv/"},{"Cine Archive · Cine abierto (seleccionar español o subtítulos)","https://cinearchive.es/cinema"}};for(String[] site:sites){if(!site[0].toLowerCase(Locale.ROOT).contains(q))continue;Button b=button(site[0]);rows.addView(b);b.setOnClickListener(v->openOfficial(site[1]));}return;}
  for(Channel c:channels){if((!category.equals("Todas")&&!only&&!category.equals(c.category))||(only&&!favorites.contains(c.url))||!c.name.toLowerCase(Locale.ROOT).contains(q))continue;
   LinearLayout row=new LinearLayout(this);TextView title=text(c.name,16);row.addView(title,new LinearLayout.LayoutParams(0,-2,1));title.setOnClickListener(v->play(c));
   Button star=button(favorites.contains(c.url)?"★":"☆");row.addView(star,new LinearLayout.LayoutParams(dp(55),-2));star.setOnClickListener(v->{if(!favorites.add(c.url))favorites.remove(c.url);getPreferences(0).edit().putStringSet("favorites",new HashSet<>(favorites)).apply();render();});
   rows.addView(row);View sep=new View(this);sep.setBackgroundColor(0xff303844);rows.addView(sep,new LinearLayout.LayoutParams(-1,dp(1)));
  }
 }
 void play(Channel c){
  selected=c;int token=++generation;status.setText("Conectando: "+c.name);
  MediaItem.Builder item=new MediaItem.Builder().setUri(c.url);
  String lower=c.url.toLowerCase(Locale.ROOT);
  if(lower.contains(".m3u8"))item.setMimeType(MimeTypes.APPLICATION_M3U8);
  else if(lower.contains(".mpd"))item.setMimeType(MimeTypes.APPLICATION_MPD);
  player.setMediaItem(item.build());player.prepare();player.play();refreshPip();
  new Handler(Looper.getMainLooper()).postDelayed(()->{if(token==generation&&player!=null&&player.getPlaybackState()==Player.STATE_BUFFERING){status.setText("La señal tarda en responder: "+c.name);}},25000);
 }
 void toggle(){fullscreen=!fullscreen;setRequestedOrientation(fullscreen?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);layoutMode();}
 void layoutMode(){
  boolean floating=inPip(),compact=fullscreen||floating;
  header.setVisibility(compact?View.GONE:View.VISIBLE);search.setVisibility(compact?View.GONE:View.VISIBLE);categories.setVisibility(compact?View.GONE:View.VISIBLE);scroll.setVisibility(compact?View.GONE:View.VISIBLE);
  bar.setVisibility(floating?View.GONE:View.VISIBLE);fav.setVisibility(compact?View.GONE:View.VISIBLE);pip.setVisibility(!compact&&supportsPip()?View.VISIBLE:View.GONE);
  full.setText(fullscreen?"Salir de pantalla completa":"Pantalla completa");
  stage.setLayoutParams(compact?new LinearLayout.LayoutParams(-1,0,1):new LinearLayout.LayoutParams(-1,dp(220)));
  video.setUseController(!floating);
  if(Build.VERSION.SDK_INT>=30){
   WindowInsetsController controller=getWindow().getInsetsController();
   if(controller!=null){if(fullscreen&&!floating){controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);controller.hide(WindowInsets.Type.systemBars());}else controller.show(WindowInsets.Type.systemBars());}
  }else getWindow().getDecorView().setSystemUiVisibility(fullscreen&&!floating?5894:0);
  if(Build.VERSION.SDK_INT>=35)root.requestApplyInsets();else root.setPadding(compact?0:dp(8),compact?0:dp(8),compact?0:dp(8),compact?0:dp(8));
 }
 boolean canFloat(){return supportsPip()&&selected!=null&&player!=null&&player.getPlayWhenReady()&&player.getPlayerError()==null&&player.getPlaybackState()!=Player.STATE_ENDED;}
 PictureInPictureParams pipParams(){
  PictureInPictureParams.Builder b=new PictureInPictureParams.Builder().setAspectRatio(new Rational(16,9));
  Rect bounds=new Rect();if(video.getGlobalVisibleRect(bounds))b.setSourceRectHint(bounds);
  if(Build.VERSION.SDK_INT>=31)b.setAutoEnterEnabled(canFloat());
  return b.build();
 }
 void refreshPip(){if(supportsPip()&&Build.VERSION.SDK_INT>=31&&!inPip()&&video!=null)try{setPictureInPictureParams(pipParams());}catch(IllegalStateException ignored){}}
 boolean enterFloating(){if(!canFloat())return false;try{return enterPictureInPictureMode(pipParams());}catch(IllegalStateException|IllegalArgumentException e){return false;}}
 @Override public void onUserLeaveHint(){super.onUserLeaveHint();if(Build.VERSION.SDK_INT>=26&&Build.VERSION.SDK_INT<31)enterFloating();}
 @Override public void onPictureInPictureModeChanged(boolean active,Configuration config){super.onPictureInPictureModeChanged(active,config);layoutMode();if(!active)refreshPip();}
 @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);layoutMode();}
 @Override public void onBackPressed(){if(fullscreen)toggle();else if(!enterFloating())super.onBackPressed();}
 @Override protected void onStart(){super.onStart();if(player!=null&&wasPlaying){player.play();wasPlaying=false;}}
 @Override protected void onStop(){super.onStop();if(player!=null&&!inPip()){wasPlaying=player.getPlayWhenReady();player.pause();}}
 @Override protected void onDestroy(){destroyed=true;generation++;if(player!=null){video.setPlayer(null);player.release();player=null;}super.onDestroy();}
}
