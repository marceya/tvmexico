package mx.mexicotv.player;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import java.security.MessageDigest;

final class Playlist {
 static boolean network(String raw){try{URI u=new URI(raw);return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))&&u.getHost()!=null&&u.getRawUserInfo()==null;}catch(Exception e){return false;}}
 static String attribute(String line,String key){Matcher m=Pattern.compile("(?:^|\\s)"+Pattern.quote(key)+"\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))",Pattern.CASE_INSENSITIVE).matcher(line);if(!m.find())return "";return m.group(1)!=null?m.group(1):m.group(2)!=null?m.group(2):m.group(3);}
 static String title(String line){boolean q=false;char quote=0;for(int i=0;i<line.length();i++){char c=line.charAt(i);if(q){if(c==quote)q=false;}else if(c=='"'||c=='\''){q=true;quote=c;}else if(c==',')return line.substring(i+1).trim();}return "";}
 static String token(String value)throws Exception{byte[] b=MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
 static boolean media(String url){if(!network(url))return false;Uri u=Uri.parse(url);String host=u.getHost(),path=u.getPath();if(host==null||path==null)return false;String p=path.toLowerCase(Locale.ROOT),h=host.toLowerCase(Locale.ROOT);return !h.equals("youtube.com")&&!h.endsWith(".youtube.com")&&!h.equals("youtu.be")&&!p.matches(".*\\.(jpg|jpeg|png|gif|svg|html|htm|pdf|txt|xml)$");}
 static void add(Xtream.Profile p,Xtream.Result r,Set<String> seen,String name,String group,String url,boolean hls)throws Exception{
  if(!media(url)||!seen.add(url)||r.live.size()+r.vod.size()>=Xtream.MAX_ITEMS)return;
  String path=Uri.parse(url).getPath().toLowerCase(Locale.ROOT),kind=path.matches(".*\\.(mp4|mkv|webm|mov|avi|m4v)$")?"movie":"live";
  if(path.contains("/movie/"))kind="movie";else if(path.contains("/series/"))kind="episode";
  if(kind.equals("episode"))kind="movie"; // Flat M3U items have no reliable series/episode hierarchy.
  if(name.isEmpty())name="Señal "+(seen.size());if(group.isEmpty())group="General";
  String ref="xtream://"+p.id+"/playlist/"+token(url)+(hls||path.endsWith(".m3u8")?".m3u8":path.endsWith(".mpd")?".mpd":".media");r.media.put(ref,url);
  MainActivity.Channel c=new MainActivity.Channel(name,ref,group,"Otros",kind,"other","M3U · "+p.name,"");
  if(kind.equals("live"))r.live.add(c);else r.vod.add(c);
 }
 static Xtream.Result load(Context ctx,Xtream.Profile p)throws Exception{
  Xtream.Result r=new Xtream.Result();r.allowHls=false;r.allowTs=false;HttpURLConnection conn=null;InputStream input=null;
  try{
   if(p.server.startsWith("content://"))input=ctx.getContentResolver().openInputStream(Uri.parse(p.server));
   else{if(!network(p.server))throw new IOException("URL inválida");conn=(HttpURLConnection)new URL(p.server).openConnection();conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(15000);conn.setReadTimeout(20000);conn.setUseCaches(false);conn.setRequestProperty("User-Agent","MexicoTV/2.8");if(conn.getResponseCode()!=200)throw new IOException("Lista no disponible");input=conn.getInputStream();}
   if(input==null)throw new IOException("Archivo no disponible");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=input.read(b))!=-1){if(Thread.currentThread().isInterrupted()||out.size()+n>Xtream.MAX_BYTES)throw new IOException("Lista demasiado grande");out.write(b,0,n);}
   String body=out.toString("UTF-8").replaceFirst("^\\uFEFF","").trim();if(!body.startsWith("#EXTM3U")&&!body.startsWith("#EXTINF"))throw new IOException("No es una lista M3U");
   Set<String> seen=new HashSet<>();if(body.contains("#EXT-X-TARGETDURATION:")||body.contains("#EXT-X-STREAM-INF:")||body.contains("#EXT-X-MEDIA-SEQUENCE:")){if(network(p.server))add(p,r,seen,p.name,"General",p.server,true);}
   else{String name="",group="";boolean pending=false;for(String raw:body.split("\\r?\\n")){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();String line=raw.trim();if(line.startsWith("#EXTINF:")){name=title(line);if(name.isEmpty())name=attribute(line,"tvg-name");group=attribute(line,"group-title");pending=true;}else if(line.startsWith("#EXTGRP:")&&pending){group=line.substring(8).trim();}else if(!line.isEmpty()&&!line.startsWith("#")){String url=line;if(!network(url)&&network(p.server)){try{url=new URI(p.server).resolve(url).toString();}catch(Exception ignored){}}if(pending||network(url))add(p,r,seen,name,group,url,false);pending=false;name="";group="";}if(r.live.size()+r.vod.size()>=Xtream.MAX_ITEMS)break;}}
   if(r.media.isEmpty())throw new IOException("Sin señales compatibles");r.liveOk=true;r.movieOk=true;r.seriesOk=true;return r;
  }finally{if(input!=null)try{input.close();}catch(IOException ignored){}if(conn!=null)conn.disconnect();}
 }
}
