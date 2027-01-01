package mx.mexicotv.player;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;

public final class M3uReaderTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static InputStream input(String text){return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));}
 public static void main(String[] args)throws Exception{
  String body="\uFEFF#EXTM3U\n#EXTINF:-1 tvg-name=\"News\" group-title=\"News, local\",News One\nhttps://example.invalid/live/a/b/123.ts\n#EXTINF:-1 tvg-name=\"Movie\" tvg-logo=\"https://images.example/poster.jpg\",Movie One\n#EXTGRP:Movies\nmedia/movie.mp4\n#EXTINF:-1,Extensionless\nhttps://example.invalid/live/a/b/124\n";
  check(M3uReader.title("#EXTINF:-1 tvg-name='Alt Name' group-title='News, local',Channel, One").equals("Channel, One"),"Quoted commas in channel title");
  check(M3uReader.attr("#EXTINF:-1 tvg-name='Alt Name' group-title='News, local',Channel",M3uReader.GROUP).equals("News, local"),"Single-quoted group metadata");
  check(M3uReader.attr("#EXTINF:-1 tvg-id='canal.mx' tvg-type='series' tvg-language='Spanish',Show",M3uReader.ID).equals("canal.mx"),"Single-quoted tvg-id");
  check(M3uReader.attr("#EXTINF:-1 tvg-id='canal.mx' tvg-type='series' tvg-language='Spanish',Show",M3uReader.TYPE).equals("series"),"Single-quoted tvg-type");
  check(M3uReader.attr("#EXTINF:-1 tvg-id='canal.mx' tvg-type='series' tvg-language='Spanish',Show",M3uReader.LANGUAGE).equals("Spanish"),"Single-quoted tvg-language");
  List<String> entries=new ArrayList<>();M3uReader.Sink collect=(n,g,u,h,logo)->entries.add(n+"|"+g+"|"+u+"|"+h+"|"+logo);
  HttpServer mock=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  mock.createContext("/get.php",e->{ByteArrayOutputStream b=new ByteArrayOutputStream();try(GZIPOutputStream zip=new GZIPOutputStream(b)){zip.write(body.getBytes(StandardCharsets.UTF_8));}byte[] bytes=b.toByteArray();e.getResponseHeaders().set("Content-Encoding","gzip");e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);e.close();});
  mock.start();try{String url="http://127.0.0.1:"+mock.getAddress().getPort()+"/get.php?type=m3u_plus";try(PrivateHttp.Stream response=PrivateHttp.open(url,PrivateHttp.CATALOG_MAX,"*/*")){check(M3uReader.read(response.input,response.finalUrl,"Test",collect)==3,"Three channels imported");}check(entries.get(0).equals("News One|News, local|https://example.invalid/live/a/b/123.ts|false|"),"Quoted group and channel URL");check(entries.get(1).endsWith("|false|https://images.example/poster.jpg"),"M3U tvg-logo preserved for VOD");check(entries.get(1).contains("/media/movie.mp4|false|")&&entries.get(1).contains("|Movies|"),"Relative VOD and EXTGRP");check(entries.get(2).endsWith("/124|false|"),"Extensionless channel");}finally{mock.stop(0);}
  entries.clear();check(M3uReader.read(input("#EXTM3U\n#EXTINF:-1,One\nhttps://example.invalid/1.ts\n#EXTINF:-1,Two\nhttps://example.invalid/2.ts\n#EXTINF:-1,Three\nhttps://example.invalid/3.ts\n"),"https://example.invalid/list.m3u","Bounded",2,collect)==2&&entries.size()==2,"Bounded reader stops at item budget");
  entries.clear();check(M3uReader.read(input("#EXTM3U\n#EXT-X-TARGETDURATION:6\n#EXTINF:6,\nseg.ts\n"),"https://example.invalid/live.m3u8","HLS",collect)==1&&entries.get(0).endsWith("live.m3u8|true|"),"HLS manifest not imported as segment channels");
  entries.clear();String comment="#"+String.join("",Collections.nCopies(1022,"x"))+"\n";List<InputStream> chunks=new ArrayList<>();chunks.add(input("#EXTM3U\n#EXTINF:-1,First\nhttps://example.invalid/1.ts\n"));byte[] padding=comment.getBytes(StandardCharsets.UTF_8);for(int i=0;i<26000;i++)chunks.add(new ByteArrayInputStream(padding));chunks.add(input("#EXTINF:-1,Last\nhttps://example.invalid/2.ts\n"));try(InputStream big=new SequenceInputStream(Collections.enumeration(chunks))){check(M3uReader.read(PrivateHttp.bounded(big,PrivateHttp.CATALOG_MAX),"https://example.invalid/list.m3u","Test",collect)==2,"Import continues beyond prior 24 MiB cap");}check(entries.get(0).startsWith("First|")&&entries.get(1).startsWith("Last|"),"First and last channel retained");
  entries.clear();String longGroup=String.join("",Collections.nCopies(48000,"G"));String longLine="#EXTINF:-1 group-title=\\\""+longGroup+"\\\",Long metadata\\nhttps://example.invalid/long.ts\\n";check(M3uReader.read(input("#EXTM3U\\n"+longLine),"https://example.invalid/list.m3u","Long",collect)==1,"M3U metadata line larger than 16 KiB is accepted");check(entries.get(0).contains(longGroup),"Long M3U category metadata is preserved");
  try{M3uReader.read(input("<html>Forbidden</html>"),"https://example.invalid/","Test",collect);throw new AssertionError("HTML accepted as M3U");}catch(PrivateHttp.Failure expected){}
  System.out.println("M3uReader: importación real desde servidor local gzip, categorías, URL relativa, HLS, lista superior a 24 MiB y rechazo HTML: OK");
 }
}
