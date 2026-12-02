package mx.mexicotv.player;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;

public final class CineWebActivity extends Activity {
 private String start,name;
 private static final String[] NAMES={"GNULA","Pluto TV","ViX","Plex","Tubi","Canela.TV","RTVE Play"};
 private static final String[] LABELS={"GNULA · Navegador web","Pluto TV · TV y películas","ViX · Cine y series","Plex · Cine online","Tubi · Cine gratis en México","Canela.TV · Cine y series en español","RTVE Play · Acceso internacional limitado"};
 static String[] menuLabels(){return LABELS.clone();}
 private static final String[] URLS={"https://ver.gnula.one/","https://pluto.tv/","https://vix.com/","https://watch.plex.tv/","https://tubitv.com/es-mx/","https://canela.tv/","https://www.rtve.es/play/"};
 private int platform;
 private FrameLayout frame;
 private LinearLayout layout,toolbar;
 private WebView web;
 private View custom;
 private WebChromeClient.CustomViewCallback customCallback;
 private TextView status;
 private boolean closing;
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private Button control(String label,Runnable task){
  Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setTextSize(14);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(6),0,dp(6),0);b.setSingleLine(true);
  android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(0xff28213c);bg.setCornerRadius(dp(10));b.setBackground(bg);
  b.setOnFocusChangeListener((v,focused)->{android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(focused?0xff7545a6:0xff28213c);d.setCornerRadius(dp(10));if(focused)d.setStroke(dp(2),0xffeadcff);b.setBackground(d);});
  b.setOnClickListener(v->task.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);lp.setMargins(dp(2),0,dp(2),0);toolbar.addView(b,lp);return b;
 }
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  platform=getIntent().getIntExtra("platform",0);if(platform<0||platform>=URLS.length)platform=0;start=URLS[platform];name=NAMES[platform];
  frame=new FrameLayout(this);frame.setBackgroundColor(Color.BLACK);layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setBackgroundColor(0xff100c20);frame.addView(layout,new FrameLayout.LayoutParams(-1,-1));setContentView(frame);
  if(Build.VERSION.SDK_INT>=30)frame.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(x.left,x.top,x.right,x.bottom);return i;});
  toolbar=new LinearLayout(this);toolbar.setPadding(dp(4),dp(4),dp(4),dp(4));layout.addView(toolbar,new LinearLayout.LayoutParams(-1,-2));
  control("‹ Atrás",()->{if(web!=null&&web.canGoBack())web.goBack();else finish();});
  control("Inicio",()->{if(web!=null)web.loadUrl(start);});
  control("Recargar",()->{if(web!=null)web.reload();});
  control("Cerrar",this::finish);
  status=new TextView(this);status.setTextColor(0xffe1d9f5);status.setTextSize(12);status.setSingleLine(true);status.setPadding(dp(8),dp(3),dp(8),dp(3));status.setText("Cine online · "+name+" · Cargando…");layout.addView(status,new LinearLayout.LayoutParams(-1,-2));
  try{
   web=new WebView(this);web.setBackgroundColor(Color.BLACK);web.setFocusable(true);web.setFocusableInTouchMode(true);
   WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);s.setGeolocationEnabled(false);s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setSupportZoom(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
   if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
   CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
   web.setDownloadListener((url,ua,disposition,mime,length)->notice("Descarga bloqueada por seguridad"));
   web.setWebViewClient(new WebViewClient(){
    @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){if(!request.isForMainFrame())return false;return !allowed(request.getUrl());}
    @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return !allowed(Uri.parse(url));}
    @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap icon){if(!allowed(Uri.parse(url))){view.stopLoading();notice("Redirección externa bloqueada");return;}status.setText("Cine online · Cargando…");}
    @Override public void onPageFinished(WebView view,String url){status.setText("Cine online · "+(Uri.parse(url).getHost()==null?name:Uri.parse(url).getHost()));}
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
   layout.addView(web,new LinearLayout.LayoutParams(-1,0,1));if(platform==6){TextView info=new TextView(this);info.setText("RTVE Play: algunos contenidos no están disponibles fuera de España. RTVE Play+ requiere suscripción.");info.setTextColor(0xffe1d9f5);info.setPadding(dp(8),dp(4),dp(8),dp(4));layout.addView(info,2,new LinearLayout.LayoutParams(-1,-2));}web.loadUrl(start);
   if(getPackageManager().hasSystemFeature("android.software.leanback"))toolbar.getChildAt(1).requestFocus();
  }catch(RuntimeException e){closeWeb();status.setText("Navegador no disponible en este dispositivo");}
 }
 private boolean allowed(Uri uri){String h=uri.getHost();h=h==null?"":h.toLowerCase(java.util.Locale.ROOT);boolean host;switch(platform){case 1:host=h.equals("pluto.tv")||h.endsWith(".pluto.tv")||h.equals("plutotv.com.mx")||h.endsWith(".plutotv.com.mx");break;case 2:host=h.equals("vix.com")||h.endsWith(".vix.com");break;case 3:host=h.equals("plex.tv")||h.endsWith(".plex.tv");break;case 4:host=domain(h,"tubitv.com");break;case 5:host=domain(h,"canela.tv");break;case 6:host=domain(h,"rtve.es");break;default:host=h.equals("ver.gnula.one");}boolean ok=host&&"https".equalsIgnoreCase(uri.getScheme())&&uri.getUserInfo()==null&&(uri.getPort()==-1||uri.getPort()==443);if(!ok)notice("Redirección externa bloqueada");return ok;}
 private static boolean domain(String host,String base){return host.equals(base)||host.endsWith("."+base);}
 private void notice(String message){if(!closing&&status!=null)status.setText(message);}
 private void exitVideo(){if(custom==null)return;View view=custom;custom=null;frame.removeView(view);layout.setVisibility(View.VISIBLE);WebChromeClient.CustomViewCallback callback=customCallback;customCallback=null;if(callback!=null)callback.onCustomViewHidden();if(Build.VERSION.SDK_INT>=30&&getWindow().getInsetsController()!=null)getWindow().getInsetsController().show(WindowInsets.Type.systemBars());else frame.setSystemUiVisibility(0);}
 private void closeWeb(){exitVideo();WebView view=web;web=null;if(view!=null){view.stopLoading();view.onPause();if(view.getParent() instanceof ViewGroup)((ViewGroup)view.getParent()).removeView(view);view.destroy();}}
 @Override public void onBackPressed(){if(custom!=null)exitVideo();else if(web!=null&&web.canGoBack())web.goBack();else finish();}
 @Override protected void onPause(){super.onPause();if(web!=null)web.onPause();}
 @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();}
 @Override protected void onStop(){super.onStop();if(!isChangingConfigurations())finish();}
 @Override protected void onDestroy(){closing=true;closeWeb();super.onDestroy();}
}
