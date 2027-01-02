package mx.mexicotv.player;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

@androidx.media3.common.util.UnstableApi
final class PrivateCatalog {
 static final int MAX=48*1024*1024;
 static int maxBytes(){return (int)Math.min(MAX,Math.max(8L*1024L*1024L,Runtime.getRuntime().maxMemory()/6L));}
 static boolean heapRoom(long required){Runtime r=Runtime.getRuntime();long headroom=r.maxMemory()-(r.totalMemory()-r.freeMemory());return headroom>required+Math.max(16L*1024L*1024L,r.maxMemory()/10L);}
 static final class Snapshot {
  long updated;
  final Xtream.Result result=new Xtream.Result();
 }
 static File directory(Context c){return new File(c.getNoBackupFilesDir(),"private_catalogs");}
 static AtomicFile file(Context c,String id)throws IOException{if(!id.matches("[a-fA-F0-9-]{36}"))throw new IOException("Perfil inválido");File dir=directory(c);if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Almacenamiento no disponible");return new AtomicFile(new File(dir,id+".enc"));}
 static byte[] aad(Xtream.Profile p)throws Exception{return ("catalog-v1:"+p.id+":"+p.server+":"+p.user+":"+p.password+":"+p.format).getBytes("UTF-8");}
 static JSONArray encode(List<MainActivity.Channel> list)throws JSONException{JSONArray a=new JSONArray();for(MainActivity.Channel c:list)a.put(new JSONObject().put("n",c.name).put("u",c.url).put("g",c.category).put("k",c.kind).put("p",c.poster));return a;}
 static void decode(JSONArray a,ArrayList<MainActivity.Channel> out,Xtream.Profile p,String kind)throws Exception{if(a==null)return;for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);String n=x.getString("n"),u=x.getString("u"),k=x.getString("k");if(!u.startsWith("xtream://"+p.id+"/")||n.isEmpty()||(!k.equals(kind)&&!(kind.equals("movie")&&k.equals("series"))))continue;String poster=x.optString("p","");if(!Playlist.network(poster))poster="";out.add(new MainActivity.Channel(n,u,x.optString("g","General"),"Otros",k,"other",(p.format.equals("m3u")?"M3U":"Xtream")+" · "+p.name,"","",poster));}}
 static void write(Context ctx,Xtream.Profile p,Snapshot snap)throws Exception{
  if(!heapRoom(24L*1024L*1024L))throw new IOException("Memoria insuficiente para guardar el catálogo; se conserva la sesión actual.");
  long estimate=0;for(MainActivity.Channel c:snap.result.live){if(c.url.length()>8192||c.poster.length()>2048)throw new IOException("Registro de catálogo demasiado grande");estimate+=c.name.length()+c.url.length()+c.category.length()+c.poster.length()+96L;}
  for(MainActivity.Channel c:snap.result.vod){if(c.url.length()>8192||c.poster.length()>2048)throw new IOException("Registro VOD demasiado grande");estimate+=c.name.length()+c.url.length()+c.category.length()+c.poster.length()+96L;}
  for(Map.Entry<String,String> e:snap.result.media.entrySet()){if(e.getKey().length()>8192||e.getValue().length()>8192)throw new IOException("Enlace de lista demasiado grande");estimate+=e.getKey().length()+e.getValue().length()+16L;}
  if(estimate>maxBytes()/2||!heapRoom(estimate*3L+8L*1024L*1024L))throw new IOException("Catálogo demasiado grande para la memoria disponible; se conserva la sesión actual.");
  JSONObject root=new JSONObject().put("updated",snap.updated).put("hls",snap.result.allowHls).put("ts",snap.result.allowTs).put("live",encode(snap.result.live)).put("vod",encode(snap.result.vod)).put("media",new JSONObject(snap.result.media));
  byte[] data=root.toString().getBytes("UTF-8");if(data.length>maxBytes()||!heapRoom(data.length*2L+8L*1024L*1024L))throw new IOException("Catálogo demasiado grande para el presupuesto de memoria disponible");
  Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,Xtream.key());cipher.updateAAD(aad(p));byte[] iv=cipher.getIV();if(iv.length!=12)throw new IOException("IV inválido");
  AtomicFile f=file(ctx,p.id);FileOutputStream out=f.startWrite();try{out.write(1);out.write(iv);out.write(cipher.doFinal(data));f.finishWrite(out);}catch(Exception e){f.failWrite(out);throw e;}
 }
 static Snapshot read(Context ctx,Xtream.Profile p)throws Exception{
  AtomicFile f=file(ctx,p.id);if(!f.getBaseFile().exists())return null;long fileLength=f.getBaseFile().length();if(fileLength>maxBytes()+29L||!heapRoom(fileLength*4L+8L*1024L*1024L))throw new IOException("Catálogo guardado supera el presupuesto de memoria actual");byte[] bytes;
  try(FileInputStream in=f.openRead();ByteArrayOutputStream buf=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(buf.size()+n>maxBytes()+29)throw new IOException("Catálogo demasiado grande");buf.write(b,0,n);}bytes=buf.toByteArray();}
  if(bytes.length<29||bytes[0]!=1)throw new IOException("Formato inválido");Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,Xtream.key(),new GCMParameterSpec(128,Arrays.copyOfRange(bytes,1,13)));cipher.updateAAD(aad(p));JSONObject x=new JSONObject(new String(cipher.doFinal(Arrays.copyOfRange(bytes,13,bytes.length)),"UTF-8"));
  Snapshot s=new Snapshot();s.updated=x.optLong("updated",0);s.result.allowHls=x.optBoolean("hls",true);s.result.allowTs=x.optBoolean("ts",true);s.result.liveOk=true;s.result.movieOk=true;s.result.seriesOk=true;decode(x.optJSONArray("live"),s.result.live,p,"live");decode(x.optJSONArray("vod"),s.result.vod,p,"movie");
  {JSONObject m=x.optJSONObject("media");if(m!=null){Iterator<String> keys=m.keys();while(keys.hasNext()){String k=keys.next(),u=m.optString(k);if(k.length()<=8192&&u.length()<=8192&&k.startsWith("xtream://"+p.id+"/playlist/")&&Playlist.media(u))s.result.media.put(k,u);}}}
  return s;
 }
 static void delete(Context c,String id){try{file(c,id).delete();}catch(Exception ignored){}}
 static void clear(Context c){File[] files=directory(c).listFiles();if(files!=null)for(File f:files)if(f.isFile())f.delete();}
}
