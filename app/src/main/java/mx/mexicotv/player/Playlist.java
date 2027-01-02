package mx.mexicotv.player;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import java.security.MessageDigest;

@androidx.media3.common.util.UnstableApi
final class Playlist {
 static boolean network(String raw){try{URI u=new URI(raw);return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))&&u.getHost()!=null&&u.getRawUserInfo()==null;}catch(Exception e){return false;}}
 static final Map<String,Pattern> ATTRIBUTES=new HashMap<>();
 static synchronized Pattern pattern(String key){Pattern p=ATTRIBUTES.get(key);if(p==null){p=Pattern.compile("(?:^|\\s)"+Pattern.quote(key)+"\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))",Pattern.CASE_INSENSITIVE);ATTRIBUTES.put(key,p);}return p;}
 static String attribute(String line,String key){Matcher m=pattern(key).matcher(line);if(!m.find())return "";return m.group(1)!=null?m.group(1):m.group(2)!=null?m.group(2):m.group(3);}
 static String title(String line){boolean q=false;char quote=0;for(int i=0;i<line.length();i++){char c=line.charAt(i);if(q){if(c==quote)q=false;}else if(c=='"'||c=='\''){q=true;quote=c;}else if(c==',')return line.substring(i+1).trim();}return "";}
 static final ThreadLocal<MessageDigest> DIGEST=ThreadLocal.withInitial(()->{try{return MessageDigest.getInstance("SHA-256");}catch(Exception e){throw new IllegalStateException(e);}});
 static String token(String value)throws Exception{MessageDigest digest=DIGEST.get();digest.reset();byte[] b=digest.digest(value.getBytes("UTF-8"));char[] hex="0123456789abcdef".toCharArray(),out=new char[b.length*2];for(int i=0;i<b.length;i++){int x=b[i]&255;out[i*2]=hex[x>>>4];out[i*2+1]=hex[x&15];}return new String(out);}
 static boolean media(String url){if(!network(url))return false;Uri u=Uri.parse(url);String host=u.getHost(),path=u.getPath();if(host==null||path==null)return false;String p=path.toLowerCase(Locale.ROOT),h=host.toLowerCase(Locale.ROOT);return !h.equals("youtube.com")&&!h.endsWith(".youtube.com")&&!h.equals("youtu.be")&&!p.matches(".*\\.(jpg|jpeg|png|gif|svg|html|htm|pdf|txt|xml)$");}
 static void add(Xtream.Profile p,Xtream.Result r,Set<String> seen,String name,String group,String url,boolean hls,String logo)throws Exception{
  if(!media(url)||!seen.add(url))return;
  String path=Uri.parse(url).getPath().toLowerCase(Locale.ROOT),groupKey=group.toLowerCase(Locale.ROOT);
  boolean seriesGroup=groupKey.contains("series")||groupKey.contains("serie")||groupKey.contains("episod")||groupKey.contains("season")||groupKey.contains("temporada");
  boolean movieGroup=groupKey.contains("movie")||groupKey.contains("pel")||groupKey.contains("cine")||groupKey.contains("film");
  String kind=path.contains("/series/")||seriesGroup?"series":path.contains("/movie/")||movieGroup||path.matches(".*\\.(mp4|mkv|webm|mov|avi|m4v)$")?"movie":"live";
  // Las listas planas no agrupan temporadas, pero sí conservan las series en su sección.
  if((seen.size()&63)==0&&!Xtream.memoryAvailable()){r.truncated=true;r.incomplete=true;r.diagnostic="Catálogo parcial: carga pausada para proteger la memoria disponible.";throw new IOException("Carga M3U pausada para proteger la memoria del dispositivo");}if(name.isEmpty())name="Señal "+(seen.size());if(group.isEmpty())group="General";
  String ref="xtream://"+p.id+"/playlist/"+token(url)+(hls||path.endsWith(".m3u8")?".m3u8":path.endsWith(".mpd")?".mpd":".media");r.media.put(ref,url);
  String poster=logo;if(poster.length()>2048||!network(poster))poster="";MainActivity.Channel c=new MainActivity.Channel(name,ref,group,"Otros",kind,"other","M3U · "+p.name,"","",poster);
  if(kind.equals("live"))r.live.add(c);else r.vod.add(c);
 }
 static Xtream.Result load(Context ctx,Xtream.Profile p)throws Exception{return load(ctx,p,p.server,null);}
 static Xtream.Result load(Context ctx,Xtream.Profile p,String source,Xtream.Progress progress)throws Exception{
  Xtream.Result r=new Xtream.Result();r.allowHls=false;r.allowTs=false;Set<String> seen=new HashSet<>();int[] published={0};long[] time={System.currentTimeMillis()};
  M3uReader.Sink sink=(name,group,url,hls,logo)->{String poster=M3uReader.resolve(source,logo);add(p,r,seen,name,group,url,hls,poster);int count=r.live.size()+r.vod.size();if(progress!=null&&count>published[0]&&(published[0]==0||count-published[0]>=1000&&System.currentTimeMillis()-time[0]>=900)){published[0]=count;time[0]=System.currentTimeMillis();Xtream.Result partial=Xtream.copy(r);partial.liveOk=true;partial.movieOk=true;partial.seriesOk=true;partial.incomplete=true;progress.update(partial,"Importando M3U: "+count+" señales…");}};
  try{
   if(source.startsWith("content://")){try(InputStream raw=ctx.getContentResolver().openInputStream(Uri.parse(source))){if(raw==null)throw new PrivateHttp.Failure("Archivo no disponible");M3uReader.read(PrivateHttp.bounded(raw,PrivateHttp.CATALOG_MAX),source,p.name,sink);}}
   else{if(!network(source))throw new PrivateHttp.Failure("URL inválida");try(PrivateHttp.Stream response=PrivateHttp.open(source,PrivateHttp.CATALOG_MAX,"*/*")){M3uReader.read(response.input,response.finalUrl,p.name,sink);}}
  }catch(Exception e){if(r.media.isEmpty()||Thread.currentThread().isInterrupted())throw e;r.failed++;r.incomplete=true;r.diagnostic="M3U parcial: "+PrivateHttp.safeError(e);}
  if(r.media.isEmpty())throw new PrivateHttp.Failure("Lista M3U recibida, pero no contiene señales HTTP/HTTPS compatibles");r.liveOk=true;r.movieOk=true;r.seriesOk=true;if(r.truncated){r.failed++;if(r.diagnostic.isEmpty())r.diagnostic="Catálogo parcial por protección dinámica de memoria.";}return r;
 }
 static void verifyPlayableSample(String url)throws Exception{
  if(!media(url))throw new PrivateHttp.Failure("La señal no tiene una URL HTTP/HTTPS compatible");
  try(PrivateHttp.Stream response=PrivateHttp.open(url,256*1024,"video/*,application/vnd.apple.mpegurl,application/x-mpegURL,application/dash+xml,*/*")){
   byte[] head=new byte[4096];int used=0,n;while(used<head.length&&(n=response.input.read(head,used,head.length-used))>0)used+=n;
   if(used==0)throw new PrivateHttp.Failure("El servidor entregó una señal vacía");
   String prefix=new String(head,0,Math.min(used,512),"UTF-8").trim().toLowerCase(Locale.ROOT);
   String type=response.conn.getContentType();String contentType=type==null?"":type.toLowerCase(Locale.ROOT);
   boolean manifest=prefix.startsWith("#extm3u")||prefix.contains("#ext-x-");
   if(contentType.contains("text/html")||prefix.startsWith("<!doctype html")||prefix.startsWith("<html")||prefix.startsWith("<head")||prefix.startsWith("{")||prefix.startsWith("<?xml")&&!manifest)
    throw new PrivateHttp.Failure("El enlace devuelve una página de error, publicidad o respuesta no multimedia");
   if(used<8&&!manifest)throw new PrivateHttp.Failure("La respuesta multimedia está incompleta");
  }
 }

}
