package mx.mexicotv.player;

import android.content.Context;
import android.net.Uri;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

final class Xtream {
 static final String ALIAS="MexicoTV_Xtream_v1", PREF="xtream_encrypted";
 static final int MAX_ITEMS=15000, MAX_BYTES=24*1024*1024;
 static final class Profile {
  final String id,name,server,user,password,format;
  Profile(String id,String name,String server,String user,String password,String format){this.id=id;this.name=name;this.server=server;this.user=user;this.password=password;this.format=format;}
  JSONObject json() throws JSONException{return new JSONObject().put("id",id).put("name",name).put("server",server).put("user",user).put("password",password).put("format",format);}
 }
 static String normalizeServer(String raw)throws Exception{return PrivateHttp.server(raw);}
 static javax.crypto.SecretKey key()throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(!ks.containsAlias(ALIAS)){KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");kg.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());return kg.generateKey();}
  return (javax.crypto.SecretKey)ks.getKey(ALIAS,null);
 }
 static ArrayList<Profile> read(Context c)throws Exception{
  ArrayList<Profile> list=new ArrayList<>();String stored=c.getSharedPreferences("xtream",0).getString(PREF,"");if(stored.isEmpty())return list;
  byte[] bytes=Base64.decode(stored,Base64.NO_WRAP);if(bytes.length<29||bytes[0]!=1)throw new IOException("Formato inválido");Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOfRange(bytes,1,13)));JSONArray a=new JSONArray(new String(cipher.doFinal(Arrays.copyOfRange(bytes,13,bytes.length)),"UTF-8"));
  for(int i=0;i<a.length()&&i<20;i++){JSONObject o=a.getJSONObject(i);list.add(new Profile(o.getString("id"),o.getString("name"),"m3u".equals(o.optString("format"))?o.getString("server"):normalizeServer(o.getString("server")),o.getString("user"),o.getString("password"),o.optString("format","m3u8")));}return list;
 }
 static void save(Context c,List<Profile> profiles)throws Exception{
  JSONArray a=new JSONArray();for(Profile p:profiles)a.put(p.json());Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());byte[] iv=cipher.getIV();if(iv.length!=12)throw new IOException("IV inválido");ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(1);out.write(iv);out.write(cipher.doFinal(a.toString().getBytes("UTF-8")));if(!c.getSharedPreferences("xtream",0).edit().putString(PREF,Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP)).commit())throw new IOException("No se pudo guardar");
 }
 static String ref(Profile p,String type,String id,String ext){return "xtream://"+p.id+"/"+type+"/"+id+"."+ext;}
 static boolean isRef(String s){return s!=null&&s.startsWith("xtream://");}
 static String extension(String raw,String fallback){String e=raw.toLowerCase(Locale.ROOT);return e.matches("m3u8|ts|mp4|mkv|webm|mov|avi|m4v|mpg|mpeg|mpd")?e:fallback;}
 static String streamUrl(Profile p,String ref)throws Exception{return streamUrl(p,ref,"");}
 static String streamUrl(Profile p,String ref,String format)throws Exception{
  Uri u=Uri.parse(ref);List<String> parts=u.getPathSegments();if(!p.id.equals(u.getHost())||parts.size()!=2||!Arrays.asList("live","movie","series").contains(parts.get(0))||!parts.get(1).matches("[0-9]+\\.[a-z0-9]+"))throw new IOException("Señal inválida");
  String file=parts.get(1);if(parts.get(0).equals("live")&&(format.equals("ts")||format.equals("m3u8")))file=file.substring(0,file.lastIndexOf('.'))+"."+format;return p.server+"/"+parts.get(0)+"/"+Uri.encode(p.user)+"/"+Uri.encode(p.password)+"/"+file;
 }
 static Object request(Profile p,String action,String extra)throws Exception{
  String url=p.server+"/player_api.php?username="+PrivateHttp.encode(p.user)+"&password="+PrivateHttp.encode(p.password)+(action.isEmpty()?"":"&action="+action)+extra;
  PrivateHttp.Response response=PrivateHttp.get(url,MAX_BYTES,"application/json");try{return new JSONTokener(new String(response.bytes,"UTF-8").replaceFirst("^\\uFEFF","").trim()).nextValue();}catch(JSONException e){throw new PrivateHttp.Failure("La API no devolvió JSON válido");}
 }
 static JSONObject auth(Profile p)throws Exception{Object raw=request(p,"","");if(!(raw instanceof JSONObject))throw new PrivateHttp.Failure("Respuesta de autenticación incompatible");JSONObject info=((JSONObject)raw).optJSONObject("user_info");if(info==null)throw new PrivateHttp.Failure("El servidor no devolvió información de la cuenta");if(!("1".equals(info.optString("auth"))||"true".equalsIgnoreCase(info.optString("auth"))))throw new PrivateHttp.Failure("Usuario o contraseña rechazados");String status=info.optString("status","Active").trim();if(!status.isEmpty()&&!status.equalsIgnoreCase("Active")){if(status.equalsIgnoreCase("Expired"))throw new PrivateHttp.Failure("Cuenta vencida");if(status.equalsIgnoreCase("Disabled")||status.equalsIgnoreCase("Banned"))throw new PrivateHttp.Failure("Cuenta deshabilitada");throw new PrivateHttp.Failure("Cuenta no activa");}return info;}
 static final class Result{final ArrayList<MainActivity.Channel> live=new ArrayList<>(),vod=new ArrayList<>();int failed=0;boolean liveOk,movieOk,seriesOk;boolean allowHls=true,allowTs=true;final HashMap<String,String> media=new HashMap<>();}
 static HashMap<String,String> categories(Profile p,String type){HashMap<String,String> map=new HashMap<>();try{Object obj=request(p,"get_"+type+"_categories","");if(obj instanceof JSONArray){JSONArray a=(JSONArray)obj;for(int i=0;i<a.length()&&i<5000;i++){JSONObject o=a.optJSONObject(i);if(o!=null)map.put(o.optString("category_id"),o.optString("category_name","General"));}}}catch(Exception ignored){}return map;}
 static void collect(Profile p,String type,String action,String field,String kind,ArrayList<MainActivity.Channel> out,String liveFormat)throws Exception{
  HashMap<String,String> groups=categories(p,type);Object obj=request(p,action,"");if(!(obj instanceof JSONArray))throw new IOException("Catálogo inválido");JSONArray a=(JSONArray)obj;HashSet<String> seen=new HashSet<>();
  int start=out.size();for(int i=0;i<a.length()&&out.size()-start<MAX_ITEMS;i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String id=o.optString(field),name=o.optString("name").trim();if(!id.matches("[0-9]+")||name.isEmpty()||!seen.add(id))continue;
   String category=groups.get(o.optString("category_id"));if(category==null||category.trim().isEmpty())category="General";
   String ext=kind.equals("live")?liveFormat:kind.equals("series")?"list":extension(o.optString("container_extension"),"mp4");String route=kind.equals("series")?"show":kind;
   out.add(new MainActivity.Channel(name,ref(p,route,id,ext),category,"Otros",kind,"other","Xtream · "+p.name,""));
  }
 }
 interface Progress {void update(Result result,String stage);}
 static Result load(Profile p)throws Exception{return load(p,null,null);}
 static Result load(Profile p,JSONObject authorized,Progress progress)throws Exception{
  JSONObject info=authorized==null?auth(p):authorized;boolean allowHls=true,allowTs=true;String format=p.format.equals("ts")?"ts":"m3u8";JSONArray allowed=info.optJSONArray("allowed_output_formats");if(allowed!=null&&allowed.length()>0){boolean ts=false,hls=false;for(int i=0;i<allowed.length();i++){ts|=allowed.optString(i).equals("ts");hls|=allowed.optString(i).equals("m3u8");}allowHls=hls;allowTs=ts;if(format.equals("m3u8")&&!hls&&ts)format="ts";if(format.equals("ts")&&!ts&&hls)format="m3u8";}
  Result r=new Result();r.allowHls=allowHls;r.allowTs=allowTs;try{collect(p,"live","get_live_streams","stream_id","live",r.live,format);r.liveOk=true;}catch(Exception e){r.failed++;}if(progress!=null)progress.update(copy(r),"Consultando películas…");if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();try{collect(p,"vod","get_vod_streams","stream_id","movie",r.vod,format);r.movieOk=true;}catch(Exception e){r.failed++;}if(progress!=null)progress.update(copy(r),"Consultando series…");if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();try{collect(p,"series","get_series","series_id","series",r.vod,format);r.seriesOk=true;}catch(Exception e){r.failed++;}if(r.failed==3)throw new PrivateHttp.Failure("Cuenta aceptada, pero ninguna consulta de catálogo respondió correctamente");return r;
 }
 static Result copy(Result source){Result r=new Result();r.live.addAll(source.live);r.vod.addAll(source.vod);r.liveOk=source.liveOk;r.movieOk=source.movieOk;r.seriesOk=source.seriesOk;r.failed=source.failed;r.allowHls=source.allowHls;r.allowTs=source.allowTs;r.media.putAll(source.media);return r;}
 static ArrayList<MainActivity.Channel> episodes(Profile p,MainActivity.Channel show)throws Exception{
  Uri u=Uri.parse(show.url);List<String> path=u.getPathSegments();if(!p.id.equals(u.getHost())||path.size()!=2||!path.get(0).equals("show")||!path.get(1).matches("[0-9]+\\.list"))throw new IOException("Serie inválida");String id=path.get(1).split("\\.")[0];Object result=request(p,"get_series_info","&series_id="+id);if(!(result instanceof JSONObject))throw new IOException("Serie no disponible");
  Object episodes=((JSONObject)result).opt("episodes");ArrayList<MainActivity.Channel> out=new ArrayList<>();if(episodes instanceof JSONObject){JSONObject seasons=(JSONObject)episodes;Iterator<String> keys=seasons.keys();while(keys.hasNext()){String key=keys.next();addEpisodes(p,show,key,seasons.optJSONArray(key),out);}}else if(episodes instanceof JSONArray){JSONArray seasons=(JSONArray)episodes;for(int i=0;i<seasons.length();i++){JSONArray a=seasons.optJSONArray(i);if(a!=null)addEpisodes(p,show,String.valueOf(i+1),a,out);else if(seasons.optJSONObject(i)!=null){addEpisodes(p,show,"1",seasons,out);break;}}}return out;
 }
 static void addEpisodes(Profile p,MainActivity.Channel show,String season,JSONArray a,ArrayList<MainActivity.Channel> out){if(a==null)return;for(int i=0;i<a.length()&&out.size()<3000;i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String id=o.optString("id");if(!id.matches("[0-9]+"))continue;String title=o.optString("title","Episodio");String label="T"+season+" · E"+o.optString("episode_num",String.valueOf(i+1))+" · "+title;out.add(new MainActivity.Channel(label,ref(p,"series",id,extension(o.optString("container_extension"),"mp4")),show.category,"Otros","episode","other","Xtream · "+p.name,""));}}
}
