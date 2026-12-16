package mx.mexicotv.player;
import java.io.*;
import java.net.URI;
import java.util.*;
import java.util.regex.*;

final class M3uReader {
 interface Sink {void accept(String name,String group,String url,boolean hls,String logo)throws Exception;}
 static final Pattern GROUP=Pattern.compile("(?:^|\\s)group-title\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))",Pattern.CASE_INSENSITIVE);
 static final Pattern NAME=Pattern.compile("(?:^|\\s)tvg-name\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))",Pattern.CASE_INSENSITIVE);
 static final Pattern ID=Pattern.compile("(?:^|\\s)tvg-id\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))",Pattern.CASE_INSENSITIVE);
 static final Pattern TYPE=Pattern.compile("(?:^|\\s)tvg-type\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))",Pattern.CASE_INSENSITIVE);
 static final Pattern LANGUAGE=Pattern.compile("(?:^|\\s)tvg-language\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))",Pattern.CASE_INSENSITIVE);
 static String attr(String line,Pattern p){Matcher m=p.matcher(line);if(!m.find())return "";return m.group(1)!=null?m.group(1):m.group(2)!=null?m.group(2):m.group(3);}
 // Extract the tvg-logo value while accepting both quote styles.
 static String logo(String line){String lower=line.toLowerCase(Locale.ROOT);int i=lower.indexOf("tvg-logo");if(i<0)return "";int eq=line.indexOf('=',i);if(eq<0)return "";int start=eq+1;while(start<line.length()&&Character.isWhitespace(line.charAt(start)))start++;if(start>=line.length())return "";char q=line.charAt(start);if(q=='"'||q=='\''){int end=line.indexOf(q,start+1);return end>start?line.substring(start+1,end):"";}int end=start;while(end<line.length()&&!Character.isWhitespace(line.charAt(end))&&line.charAt(end)!=',')end++;return line.substring(start,end);}
 static String title(String line){char quote=0;for(int i=0;i<line.length();i++){char c=line.charAt(i);if(quote!=0){if(c==quote)quote=0;}else if(c=='"'||c=='\'')quote=c;else if(c==',')return line.substring(i+1).trim();}return "";}
 static boolean network(String raw){try{URI u=new URI(raw);return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))&&u.getHost()!=null&&u.getRawUserInfo()==null;}catch(Exception e){return false;}}
 static String resolve(String base,String raw){String url=raw.trim().replace(" ","%20");if(network(url))return url;try{if(network(base)){URI resolved=new URI(base).resolve(url);if(network(resolved.toString()))return resolved.toString();}}catch(Exception ignored){}return "";}
 static int read(InputStream input,String base,String fallback,Sink sink)throws Exception{
  BufferedReader reader=new BufferedReader(new InputStreamReader(input,"UTF-8"),32768);
  String name="",group="",logo="",line;boolean header=false,pending=false,firstEntry=false;int count=0;
  while((line=reader.readLine())!=null){
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   line=line.trim();if(line.startsWith("\uFEFF"))line=line.substring(1).trim();if(line.isEmpty())continue;
   if(!header){if(!(line.regionMatches(true,0,"#EXTM3U",0,7)||line.regionMatches(true,0,"#EXTINF:",0,8)))throw new PrivateHttp.Failure("El servidor no devolvió una lista M3U válida");header=true;}
   if(line.startsWith("#EXT-X-TARGETDURATION:")||line.startsWith("#EXT-X-STREAM-INF:")||line.startsWith("#EXT-X-MEDIA-SEQUENCE:")){if(!firstEntry&&network(base)){sink.accept(fallback,"General",base,true,"");return 1;}continue;}
   if(line.regionMatches(true,0,"#EXTINF:",0,8)){name=title(line);if(name.isEmpty())name=attr(line,NAME);group=attr(line,GROUP);logo=logo(line);pending=true;continue;}
   if(line.regionMatches(true,0,"#EXTGRP:",0,8)&&pending){group=line.substring(8).trim();continue;}
   if(line.startsWith("#"))continue;
   if(pending||network(line)){String url=resolve(base,line);if(!url.isEmpty()){sink.accept(name,group,url,false,logo);firstEntry=true;count++;}}
   pending=false;name="";group="";logo="";
  }
  if(!header)throw new PrivateHttp.Failure("Lista M3U vacía");
  return count;
 }
}
