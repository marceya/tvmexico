package mx.mexicotv.player;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import android.widget.*;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@androidx.media3.common.util.UnstableApi
public final class CineWebActivity extends Activity {
 private String start,name;
 private String allowedHost;
 private boolean sports;
 private String sectionName;
 private static final String[] NAMES={"GNULA","Pluto TV","ViX","Plex","RTVE Play","Tubi","Canela.TV","PelisJuanita","Google"};
 private static final String[] LABELS={"GNULA · Navegador web","Pluto TV · TV y películas","ViX · Catálogo gratuito y con anuncios","Plex · Cine online","RTVE Play · Acceso internacional limitado","Tubi · Cine gratis en México","Canela.TV · Cine y series en español","PelisJuanita · Cine y series web","Google · Búsqueda y navegación web"};
 private static final String[] DESCRIPTIONS={"Portal de cine y televisión","Canales en vivo y contenido bajo demanda","Películas y series con anuncios","Cine y canales gratuitos","Contenidos sujetos a región","Películas y series gratis","Entretenimiento en español","Portal web de películas y series","Busca páginas, películas y contenido en la web"};
 private static final String[] GLYPHS={"▶","▣","V","P","◉","T","C","J","G"};
 static String[] menuLabels(){return LABELS.clone();}
 static String[] menuNames(){return NAMES.clone();}
 static String[] menuDescriptions(){return DESCRIPTIONS.clone();}
 static String[] menuGlyphs(){return GLYPHS.clone();}
 static int[] menuIcons(){return new int[]{android.R.drawable.ic_media_play,android.R.drawable.ic_menu_view,android.R.drawable.ic_menu_search,android.R.drawable.ic_menu_gallery,android.R.drawable.ic_menu_recent_history,android.R.drawable.ic_menu_slideshow,android.R.drawable.ic_menu_info_details,android.R.drawable.ic_menu_gallery,android.R.drawable.ic_menu_search};}
 static String[] sportsMenuNames(){return SPORT_NAMES.clone();}
 static String[] sportsMenuLabels(){return SPORT_LABELS.clone();}
 static String[] sportsMenuDescriptions(){return SPORT_DESCRIPTIONS.clone();}
 static int[] sportsMenuIcons(){return new int[]{android.R.drawable.ic_media_play,android.R.drawable.ic_menu_view,android.R.drawable.ic_menu_info_details,android.R.drawable.ic_menu_agenda,android.R.drawable.ic_media_play,android.R.drawable.ic_menu_slideshow,android.R.drawable.ic_menu_revert,android.R.drawable.ic_menu_gallery,android.R.drawable.ic_menu_search,android.R.drawable.ic_menu_compass,android.R.drawable.ic_menu_recent_history,android.R.drawable.ic_menu_today,android.R.drawable.ic_menu_directions,android.R.drawable.ic_menu_view,android.R.drawable.ic_media_play,android.R.drawable.ic_menu_info_details,android.R.drawable.ic_menu_agenda,android.R.drawable.ic_menu_compass,android.R.drawable.ic_menu_gallery,android.R.drawable.ic_menu_recent_history,android.R.drawable.ic_menu_search};}
 private static final String[] URLS={"https://ver.gnula.one/","https://pluto.tv/","https://vix.com/es-es/","https://watch.plex.tv/","https://www.rtve.es/play/","https://tubitv.com/es-mx/","https://canela.tv/","https://pelisjuanita.com/","https://www.google.com/?igu=1"};
 private static final String[] SPORT_NAMES={"Fútbol Libre Hoy","Pelota Libres","Tarjeta Roja Live","Tarjeta Roja MBA","Pirlo TV LA","Pirlo TV BAR","Roja Directa","FCTV 33 HD","FCTV 33 GO","DamiTV","Fútbol Para Todos","Fútbol 24 TV","Fútbol en Vivo TV","TV Azteca Deportes","Telemundo Deportes","TUDN","Liga MX","FIFA","Claro Sports","RÉCORD","MARCA"};
 private static final String[] SPORT_LABELS={"Fútbol Libre Hoy · Portal deportivo","Pelota Libres · Portal deportivo","Tarjeta Roja Live · Portal deportivo","Tarjeta Roja MBA · Portal deportivo","Pirlo TV LA · Portal deportivo","Pirlo TV BAR · Portal deportivo","Roja Directa · Portal deportivo","FCTV 33 HD · Portal deportivo","FCTV 33 GO · Portal deportivo","DamiTV · Portal deportivo","Fútbol Para Todos · Portal deportivo","Fútbol 24 TV · Portal deportivo","Fútbol en Vivo TV · Portal deportivo","TV Azteca Deportes · Sitio oficial","Telemundo Deportes · Sitio oficial","TUDN · Sitio oficial","Liga MX · Sitio oficial","FIFA · Sitio oficial","Claro Sports · Sitio oficial","RÉCORD · Sitio deportivo","MARCA · Sitio deportivo"};
 private static final String[] SPORT_DESCRIPTIONS={"Agenda y enlaces deportivos · disponibilidad variable","Portal deportivo · disponibilidad variable","Portal deportivo · disponibilidad variable","Portal deportivo · disponibilidad variable","Agenda y enlaces de partidos · disponibilidad variable","Portal deportivo · disponibilidad variable","Agenda y enlaces deportivos · disponibilidad variable","Agenda y enlaces de fútbol · disponibilidad variable","Portal deportivo · disponibilidad variable","Agenda de fútbol y otros deportes","Portal deportivo · disponibilidad variable","Portal deportivo · disponibilidad variable","Portal deportivo · disponibilidad variable","Fútbol mexicano, partidos y análisis según programación","Noticias y transmisiones oficiales disponibles","Cobertura de fútbol y deportes","Calendario, clubes, resultados y noticias","Competiciones, noticias y contenido oficial","Deportes y eventos disponibles en su portal","Noticias y análisis deportivos","Noticias y cobertura deportiva"};
 private static final String[] SPORT_URLS={"https://futbollibrehoy.org/","https://pelotalibres.si/","https://tarjetarojalive.com/","https://tarjetaroja.mba/","https://pirlotv.la/","https://pirlotv.bar/","https://rojadirecta.cloud/","https://www.fctv33hd.fit/","https://www.fctv33go.beauty/es","https://damitv.pro/","https://futbolparatodos.io/","https://futbol24tv.lol/","https://futbolenvivo-tv.com/","https://www.tvazteca.com/aztecadeportes/","https://www.telemundodeportes.com/","https://www.tudn.com/","https://ligamx.net/","https://www.fifa.com/es","https://www.clarosports.com/","https://www.record.com.mx/","https://www.marca.com/mx/"};
 private int platform;
 private FrameLayout frame;
 private LinearLayout layout,toolbar;
 private WebView web;
 private View custom;
 private WebChromeClient.CustomViewCallback customCallback;
 private TextView status;
 private boolean closing;
 private View pointer;
 private boolean pointerEnabled=true;
 private float pointerX,pointerY;
 private static final Set<String> AD_HOSTS=new HashSet<>(Arrays.asList(
  "doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com","adnxs.com","adsrvr.org","adroll.com","advertising.com","adtech.de","openx.net","pubmatic.com"," rubiconproject.com".trim(),"casalemedia.com","criteo.com"," taboola.com".trim(),"outbrain.com","revcontent.com","mgid.com","adform.net","smartadserver.com","zedo.com","bidgear.com","pushwelcome.com","pushnami.com","hilltopads.net","adcash.com",
  "popads.net","popcash.net","popunder.net","popmyads.com","onclickads.net","onclickalgo.com","exoclick.com","trafficjunky.com","juicyads.com"," ero-advertising.com".trim()," propellerads.com".trim()," admaven.com".trim()," monetize.com".trim()," servebom.com".trim()," richpush.co".trim()," directadvert.net".trim()," clickadu.com".trim()," galaksion.com".trim()," adsterra.com".trim()," a-ads.com".trim()," revenuehits.com".trim(),"yllix.com","plugrush.com","inpage-push.com","pushground.com","notix.io","hilltopads.com","adskeeper.co.uk"," dianomi.com".trim()
 ));
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private Button control(String label,int icon,Runnable task){
  Button b=new Button(this);b.setText(label);b.setCompoundDrawablesWithIntrinsicBounds(icon,0,0,0);b.setCompoundDrawablePadding(dp(3));android.graphics.drawable.Drawable drawable=b.getCompoundDrawables()[0];if(drawable!=null){drawable=drawable.mutate();drawable.setBounds(0,0,dp(16),dp(16));b.setCompoundDrawables(drawable,null,null,null);}b.setAllCaps(false);b.setTextColor(0xfff7f3ff);b.setTextSize(isTvDevice()?13:11);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(5),0,dp(5),0);b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);b.setGravity(Gravity.CENTER);b.setContentDescription(label);
  android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(0xff29213d);bg.setCornerRadius(dp(12));bg.setStroke(dp(1),0xff57466f);b.setBackground(bg);
  b.setOnFocusChangeListener((v,focused)->{android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(focused?0xff7545a6:0xff29213d);d.setCornerRadius(dp(12));d.setStroke(dp(focused?2:1),focused?0xffffd36a:0xff57466f);b.setBackground(d);});
  b.setOnClickListener(v->task.run());LinearLayout.LayoutParams lp=isTvDevice()?new LinearLayout.LayoutParams(0,dp(40),1):new LinearLayout.LayoutParams(dp(82),dp(40));lp.setMargins(dp(3),dp(2),dp(3),dp(2));toolbar.addView(b,lp);return b;
 }
@Override public void onCreate(Bundle state){
  super.onCreate(state);
  sports=getIntent().getBooleanExtra("sports",false);sectionName=sports?"Deportes online":"Cine online";String[] activeUrls=sports?SPORT_URLS:URLS;String[] activeNames=sports?SPORT_NAMES:NAMES;platform=getIntent().getIntExtra("platform",0);if(platform<0||platform>=activeUrls.length)platform=0;start=activeUrls[platform];name=activeNames[platform];allowedHost=baseHost(Uri.parse(start).getHost());
  frame=new FrameLayout(this);frame.setBackgroundColor(Color.BLACK);layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setBackgroundColor(0xff100c20);frame.addView(layout,new FrameLayout.LayoutParams(-1,-1));setContentView(frame);
  if(Build.VERSION.SDK_INT>=30)frame.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(x.left,x.top,x.right,x.bottom);return i;});
  TextView heading=new TextView(this);heading.setText((sports?"⚽  DEPORTES WEB  ·  ":"🎬  CINE WEB  ·  ")+name);heading.setTextColor(0xffffd36a);heading.setTextSize(isTvDevice()?18:16);heading.setTypeface(null,android.graphics.Typeface.BOLD);heading.setPadding(dp(12),dp(8),dp(12),dp(5));layout.addView(heading,new LinearLayout.LayoutParams(-1,-2));
  HorizontalScrollView toolbarScroll=new HorizontalScrollView(this);toolbarScroll.setHorizontalScrollBarEnabled(false);toolbarScroll.setFillViewport(isTvDevice());toolbarScroll.setBackgroundColor(0xff171126);layout.addView(toolbarScroll,new LinearLayout.LayoutParams(-1,dp(54)));
  toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);toolbar.setPadding(dp(5),dp(3),dp(5),dp(3));toolbarScroll.addView(toolbar,new HorizontalScrollView.LayoutParams(isTvDevice()?-1:-2,-1));
  control("Atrás",android.R.drawable.ic_media_previous,()->{if(web!=null&&web.canGoBack())web.goBack();else finish();});
  control("Inicio",android.R.drawable.ic_menu_view,()->{if(web!=null)web.loadUrl(start);});
  control("Subir",android.R.drawable.arrow_up_float,()->scrollPage(-1));
  control("Bajar",android.R.drawable.arrow_down_float,()->scrollPage(1));
  control("Puntero",android.R.drawable.ic_menu_mylocation,this::togglePointer);
  control("Volver",android.R.drawable.ic_menu_revert,this::returnToApp);
  control("Salir",android.R.drawable.ic_menu_close_clear_cancel,this::exitApp);
  status=new TextView(this);status.setTextColor(0xfff0e9ff);status.setTextSize(12);status.setMaxLines(2);status.setEllipsize(android.text.TextUtils.TruncateAt.END);status.setPadding(dp(12),dp(7),dp(12),dp(7));status.setBackgroundColor(0xff211a31);status.setText(sectionName+"  ·  "+name+"  ·  Cargando…");layout.addView(status,new LinearLayout.LayoutParams(-1,-2));
try{
   web=new WebView(this);web.setBackgroundColor(Color.BLACK);web.setFocusable(true);web.setFocusableInTouchMode(true);
   // Ejecuta el bloqueo antes de los scripts de cada página, incluido GNULA.
   if(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
    WebViewCompat.addDocumentStartJavaScript(web,popupProtectionScript(),java.util.Collections.singleton("*"));
   }
   pointerEnabled=true;
   WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(false);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);s.setGeolocationEnabled(false);s.setCacheMode(WebSettings.LOAD_DEFAULT);s.setSupportZoom(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
   if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
   CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
   web.setDownloadListener((url,ua,disposition,mime,length)->notice("Descarga bloqueada por seguridad"));
   web.setWebViewClient(new WebViewClient(){
    @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){if(isAdvertisingResource(request.getUrl()))return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));return super.shouldInterceptRequest(view,request);}
    @Override public WebResourceResponse shouldInterceptRequest(WebView view,String url){if(isAdvertisingResource(Uri.parse(url)))return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));return super.shouldInterceptRequest(view,url);}

    @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){if(!request.isForMainFrame())return false;return !allowed(request.getUrl());}
    @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return false;}
    @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap icon){if(!allowed(Uri.parse(url))){view.stopLoading();notice("Redirección externa bloqueada");return;}status.setText(sectionName+" · Cargando…");}
    @Override public void onPageFinished(WebView view,String url){installPopupProtection();status.setText(name+"  ·  "+(Uri.parse(url).getHost()==null?sectionName:Uri.parse(url).getHost())+"  ·  Protección activa");if(pointerEnabled&&web!=null){if(toolbar.findFocus()==null)web.requestFocus();updatePointer();}}
    @Override public void onReceivedError(WebView view,WebResourceRequest request,WebResourceError error){if(request.isForMainFrame())status.setText("No se pudo cargar la página · Recargar o Cerrar");}
    @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){if(view==web)web=null;if(custom!=null){frame.removeView(custom);custom=null;customCallback=null;layout.setVisibility(View.VISIBLE);}if(view.getParent() instanceof ViewGroup)((ViewGroup)view.getParent()).removeView(view);view.destroy();status.setText("Navegador sin memoria o interrumpido · Cierra y vuelve a abrir");return true;}
   });
   web.setWebChromeClient(new WebChromeClient(){
    @Override public boolean onCreateWindow(WebView view,boolean dialog,boolean gesture,android.os.Message result){notice("Ventana emergente bloqueada");return false;}
    @Override public void onPermissionRequest(PermissionRequest request){request.deny();}
    @Override public boolean onShowFileChooser(WebView view,ValueCallback<Uri[]> callback,FileChooserParams params){callback.onReceiveValue(null);return true;}
    @Override public void onShowCustomView(View view,CustomViewCallback callback){if(custom!=null){callback.onCustomViewHidden();return;}custom=view;customCallback=callback;layout.setVisibility(View.GONE);frame.addView(view,new FrameLayout.LayoutParams(-1,-1));if(Build.VERSION.SDK_INT>=30&&getWindow().getInsetsController()!=null)getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());else frame.setSystemUiVisibility(5894);}
    @Override public void onHideCustomView(){exitVideo();}
   });
   layout.addView(web,new LinearLayout.LayoutParams(-1,0,1));createPointer();web.post(()->{positionPointerAtContentCenter();if(pointerEnabled)web.requestFocus();});if(!sports&&platform==4){TextView info=new TextView(this);info.setText("RTVE Play: algunos contenidos no están disponibles fuera de España. RTVE Play+ requiere suscripción.");info.setTextColor(0xffe1d9f5);info.setPadding(dp(8),dp(4),dp(8),dp(4));layout.addView(info,2,new LinearLayout.LayoutParams(-1,-2));}if(state!=null&&web.restoreState(state)==null)web.loadUrl(start);else if(state==null)web.loadUrl(start);
   web.requestFocus();
  }catch(RuntimeException e){closeWeb();status.setText("Navegador no disponible en este dispositivo");}
 }
 private boolean isTvDevice(){return getPackageManager().hasSystemFeature("android.software.leanback")||getPackageManager().hasSystemFeature("android.hardware.type.television")||("Amazon".equalsIgnoreCase(Build.MANUFACTURER)&&Build.MODEL.toUpperCase(java.util.Locale.ROOT).startsWith("AFT"));}
 private boolean isAdvertisingResource(Uri uri){
  String host=uri.getHost();if(host==null)return false;host=host.toLowerCase(java.util.Locale.ROOT);
  for(String domain:AD_HOSTS)if(host.equals(domain)||host.endsWith("."+domain))return true;
  String path=(uri.getPath()==null?"":uri.getPath()).toLowerCase(java.util.Locale.ROOT);
  return path.matches(".*(?:^|/)(?:popunder|popup|clickunder|adserver|advertisement|adsystem)(?:/|$).*")
    ||path.contains("/banner-ad/")||path.contains("/ads/serve")||path.contains("/tracking/ad");
 }
 private String popupProtectionScript(){
  return "(function(){try{if(window.__mexicoTvPopupGuard)return;window.__mexicoTvPopupGuard=true;"
   +"var deny=function(){return null;};try{Object.defineProperty(window,'open',{value:deny,writable:false,configurable:false});}catch(e){window.open=deny;}"
   +"var stop=function(e){var n=e.target;while(n&&n!==document){if(n.tagName==='A'&&((n.target||'').toLowerCase()==='_blank')){e.preventDefault();e.stopImmediatePropagation();return;}"
   +"if(n.tagName==='FORM'&&((n.target||'').toLowerCase()==='_blank')){e.preventDefault();e.stopImmediatePropagation();return;}n=n.parentNode;}};"
   +"document.addEventListener('click',stop,true);document.addEventListener('submit',stop,true);"
   +"var clean=function(){try{document.querySelectorAll('a[target=_blank],form[target=_blank]').forEach(function(n){n.removeAttribute('target');});}catch(e){}};"
   +"var watch=function(){clean();if(document.documentElement)new MutationObserver(clean).observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['target']});};"
   +"if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',watch,{once:true});else watch();"
   +" }catch(e){}})();";
 }
 private void installPopupProtection(){if(web!=null)web.evaluateJavascript(popupProtectionScript(),null);}
 private void createPointer(){pointer=new View(this);android.graphics.drawable.GradientDrawable ring=new android.graphics.drawable.GradientDrawable();ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);ring.setColor(0x22ffd36a);ring.setStroke(dp(3),0xffffd36a);pointer.setBackground(ring);pointer.setElevation(dp(30));pointer.setVisibility(pointerEnabled?View.VISIBLE:View.GONE);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(28),dp(28));frame.addView(pointer,lp);}
 private void positionPointerAtContentCenter(){if(web==null||pointer==null)return;int[] fl=new int[2],wl=new int[2];frame.getLocationOnScreen(fl);web.getLocationOnScreen(wl);pointerX=wl[0]-fl[0]+web.getWidth()/2f;pointerY=wl[1]-fl[1]+web.getHeight()/2f;updatePointer();}
 private void updatePointer(){if(pointer==null||web==null)return;int[] fl=new int[2],wl=new int[2];frame.getLocationOnScreen(fl);web.getLocationOnScreen(wl);float left=wl[0]-fl[0],top=wl[1]-fl[1];pointerX=Math.max(left+dp(14),Math.min(left+web.getWidth()-dp(14),pointerX));pointerY=Math.max(top+dp(14),Math.min(top+web.getHeight()-dp(14),pointerY));pointer.setX(pointerX-dp(14));pointer.setY(pointerY-dp(14));pointer.setVisibility(pointerEnabled?View.VISIBLE:View.GONE);if(pointerEnabled)dispatchPointerHover();}
 private void dispatchPointerHover(){if(web==null)return;int[] fl=new int[2],wl=new int[2];frame.getLocationOnScreen(fl);web.getLocationOnScreen(wl);float x=pointerX+fl[0]-wl[0],y=pointerY+fl[1]-wl[1];long now=android.os.SystemClock.uptimeMillis();MotionEvent event=MotionEvent.obtain(now,now,MotionEvent.ACTION_HOVER_MOVE,x,y,0);event.setSource(android.view.InputDevice.SOURCE_MOUSE);web.dispatchGenericMotionEvent(event);event.recycle();}
 private void dispatchPointerClick(){if(web==null)return;int[] fl=new int[2],wl=new int[2];frame.getLocationOnScreen(fl);web.getLocationOnScreen(wl);float x=pointerX+fl[0]-wl[0],y=pointerY+fl[1]-wl[1];long down=android.os.SystemClock.uptimeMillis();MotionEvent press=MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,x,y,0);web.dispatchTouchEvent(press);press.recycle();long up=android.os.SystemClock.uptimeMillis();MotionEvent release=MotionEvent.obtain(down,up,MotionEvent.ACTION_UP,x,y,0);web.dispatchTouchEvent(release);release.recycle();}
 private void togglePointer(){pointerEnabled=!pointerEnabled;if(pointerEnabled&&pointer!=null&&web!=null){positionPointerAtContentCenter();pointer.setVisibility(View.VISIBLE);web.requestFocus();}else if(pointer!=null)pointer.setVisibility(View.GONE);if(toolbar.getChildCount()>3)((Button)toolbar.getChildAt(4)).setText(pointerEnabled?"◎  Puntero ON":"◎  Puntero OFF");notice(pointerEnabled?"Puntero activado · Flechas para mover · OK para seleccionar":"Puntero desactivado · Navegación normal");}
 private void scrollPage(int direction){if(web==null)return;int amount=Math.max(dp(180),web.getHeight()*3/4);web.scrollBy(0,direction*amount);if(pointerEnabled)updatePointer();}
 private void exitApp(){if(closing)return;closing=true;getSharedPreferences("radio_playback",MODE_PRIVATE).edit().clear().apply();stopService(new android.content.Intent(this,RadioPlaybackService.class));try{finishAffinity();}catch(RuntimeException ignored){}finish();}
  private void returnToApp(){if(web!=null){web.stopLoading();}finish();}
 @Override public boolean dispatchKeyEvent(android.view.KeyEvent event){int key=event.getKeyCode();if(event.getAction()==android.view.KeyEvent.ACTION_DOWN){if(key==android.view.KeyEvent.KEYCODE_MENU){returnToApp();return true;}if(key==android.view.KeyEvent.KEYCODE_BACK||key==android.view.KeyEvent.KEYCODE_ESCAPE){if(custom!=null){exitVideo();return true;}if(web!=null&&web.canGoBack()){web.goBack();return true;}finish();return true;}if(key==android.view.KeyEvent.KEYCODE_PAGE_UP){scrollPage(-1);return true;}if(key==android.view.KeyEvent.KEYCODE_PAGE_DOWN){scrollPage(1);return true;}if(key==android.view.KeyEvent.KEYCODE_MOVE_HOME&&web!=null){web.scrollTo(0,0);return true;}if(key==android.view.KeyEvent.KEYCODE_MOVE_END&&web!=null){web.scrollTo(0,web.getContentHeight()*Math.round(web.getScale()));return true;}}
  if(pointerEnabled&&web!=null&&getCurrentFocus()==web&&event.getAction()==android.view.KeyEvent.ACTION_DOWN){int step=event.getRepeatCount()>0?dp(18):dp(26);int[] fl=new int[2],wl=new int[2];frame.getLocationOnScreen(fl);web.getLocationOnScreen(wl);float top=wl[1]-fl[1],bottom=top+web.getHeight(),left=wl[0]-fl[0],right=left+web.getWidth();switch(key){case android.view.KeyEvent.KEYCODE_DPAD_UP:if(pointerY<=top+dp(30)){web.scrollBy(0,-step*3);pointerY=top+dp(32);}else pointerY-=step;updatePointer();return true;case android.view.KeyEvent.KEYCODE_DPAD_DOWN:if(pointerY>=bottom-dp(30)){web.scrollBy(0,step*3);pointerY=bottom-dp(32);}else pointerY+=step;updatePointer();return true;case android.view.KeyEvent.KEYCODE_DPAD_LEFT:if(pointerX<=left+dp(30)){web.scrollBy(-step*3,0);pointerX=left+dp(32);}else pointerX-=step;updatePointer();return true;case android.view.KeyEvent.KEYCODE_DPAD_RIGHT:if(pointerX>=right-dp(30)){web.scrollBy(step*3,0);pointerX=right-dp(32);}else pointerX+=step;updatePointer();return true;case android.view.KeyEvent.KEYCODE_DPAD_CENTER:case android.view.KeyEvent.KEYCODE_ENTER:case android.view.KeyEvent.KEYCODE_BUTTON_A:dispatchPointerClick();return true;}}
  return super.dispatchKeyEvent(event);
 }
 private String baseHost(String host){if(host==null)return "";String h=host.toLowerCase(java.util.Locale.ROOT);return h.startsWith("www.")?h.substring(4):h;}
 private boolean allowed(Uri uri){String scheme=uri.getScheme();String host=baseHost(uri.getHost());boolean secure=("https".equalsIgnoreCase(scheme))&&!host.isEmpty()&&uri.getUserInfo()==null&&(uri.getPort()==-1||uri.getPort()==443);boolean sameSite=secure&&(host.equals(allowedHost)||host.endsWith("."+allowedHost));boolean trustedSports=secure&&sports&&trustedSportsHost(host);boolean ok=(sameSite||trustedSports)&&!isAdvertisingResource(uri);if(!ok)notice("Ventana o redirección externa/publicitaria bloqueada");return ok;}
  private boolean trustedSportsHost(String host){String[] domains={"futbollibrehoy.org","futbollibreaqui.org","pelotalibres.si","tarjetarojalive.com","tarjetaroja.mba","pirlotv.la","pirlotv.bar","rojadirecta.cloud","tarjetatv.business","rojadirectaplay.la","fctv33hd.fit","fctv33go.beauty","damitv.pro","futbolparatodos.io","futbol24tv.lol","futbolenvivo-tv.com","tvazteca.com","telemundodeportes.com","telemundo.com","tudn.com","televisa.com","ligamx.net","fifa.com","clarosports.com","record.com.mx","marca.com"};for(String d:domains)if(domain(host,d))return true;return false;}
 private static boolean domain(String host,String base){return host.equals(base)||host.endsWith("."+base);}
 private void notice(String message){if(!closing&&status!=null)status.setText(message);}
 private void exitVideo(){if(custom==null)return;View view=custom;custom=null;frame.removeView(view);layout.setVisibility(View.VISIBLE);WebChromeClient.CustomViewCallback callback=customCallback;customCallback=null;if(callback!=null)callback.onCustomViewHidden();if(Build.VERSION.SDK_INT>=30&&getWindow().getInsetsController()!=null)getWindow().getInsetsController().show(WindowInsets.Type.systemBars());else frame.setSystemUiVisibility(0);}
 private void closeWeb(){exitVideo();WebView view=web;web=null;if(view!=null){view.stopLoading();view.onPause();if(view.getParent() instanceof ViewGroup)((ViewGroup)view.getParent()).removeView(view);view.destroy();}}
 @Override public void onBackPressed(){if(custom!=null)exitVideo();else if(web!=null&&web.canGoBack())web.goBack();else returnToApp();}
 @Override protected void onPause(){super.onPause();}
 @Override protected void onResume(){super.onResume();if(web!=null){web.onResume();web.post(()->{if(pointerEnabled)web.requestFocus();updatePointer();});}}
 @Override protected void onSaveInstanceState(Bundle out){if(web!=null)web.saveState(out);out.putInt("platform",platform);super.onSaveInstanceState(out);}
 @Override protected void onStop(){super.onStop();if(!closing){closeWeb();stopService(new android.content.Intent(this,RadioPlaybackService.class));getSharedPreferences("radio_playback",MODE_PRIVATE).edit().clear().apply();finish();}}
 @Override protected void onDestroy(){closing=true;closeWeb();super.onDestroy();}
}
