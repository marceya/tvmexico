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
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.SecretKeyFactory;
import org.json.*;

@androidx.media3.common.util.UnstableApi
final class Xtream {
 static final String ALIAS="MexicoTV_Xtream_v1", PREF="xtream_encrypted";
 static final int MAX_ITEMS=35000, MAX_BYTES=12*1024*1024;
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
  ArrayList<Profile> list=new ArrayList<>();String stored="";try{CatalogDatabase db=new CatalogDatabase(c);try{stored=db.getSetting("xtream_profiles_encrypted","");}finally{db.close();}}catch(RuntimeException ignored){}
  boolean legacy=stored.isEmpty();if(legacy)stored=c.getSharedPreferences("xtream",0).getString(PREF,"");if(stored.isEmpty())return list;
  byte[] bytes=Base64.decode(stored,Base64.NO_WRAP);if(bytes.length<29||bytes[0]!=1)throw new IOException("Formato inválido");Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOfRange(bytes,1,13)));JSONArray a=new JSONArray(new String(cipher.doFinal(Arrays.copyOfRange(bytes,13,bytes.length)),"UTF-8"));
  for(int i=0;i<a.length()&&i<20;i++){JSONObject o=a.getJSONObject(i);list.add(new Profile(o.getString("id"),o.getString("name"),"m3u".equals(o.optString("format"))?o.getString("server"):normalizeServer(o.getString("server")),o.getString("user"),o.getString("password"),o.optString("format","m3u8")));}
  if(legacy){try{CatalogDatabase migrate=new CatalogDatabase(c);try{migrate.putSetting("xtream_profiles_encrypted",stored);}finally{migrate.close();}}catch(RuntimeException ignored){}}return list;
 }
 static void save(Context c,List<Profile> profiles)throws Exception{
  JSONArray a=new JSONArray();for(Profile p:profiles)a.put(p.json());Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());byte[] iv=cipher.getIV();if(iv.length!=12)throw new IOException("IV inválido");ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(1);out.write(iv);out.write(cipher.doFinal(a.toString().getBytes("UTF-8")));String encrypted=Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);CatalogDatabase db=new CatalogDatabase(c);try{db.putSetting("xtream_profiles_encrypted",encrypted);}finally{db.close();}if(!c.getSharedPreferences("xtream",0).edit().putString(PREF,encrypted).commit())throw new IOException("No se pudo guardar la copia compatible de cuentas");
 }
 static byte[] exportBackup(List<Profile> profiles,char[] password)throws Exception{
  if(password==null||password.length<8)throw new IOException("La contraseña debe tener al menos 8 caracteres");
  if(profiles==null||profiles.size()>20)throw new IOException("Cantidad de cuentas no válida");
  JSONArray data=new JSONArray();for(Profile p:profiles)data.put(p.json());
  byte[] salt=new byte[16];byte[] iv=new byte[12];java.security.SecureRandom random=new java.security.SecureRandom();random.nextBytes(salt);random.nextBytes(iv);
  PBEKeySpec spec=new PBEKeySpec(password,salt,150000,256);byte[] key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();spec.clearPassword();
  Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,new javax.crypto.spec.SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));cipher.updateAAD("MEXICOTV-ACCOUNTS-1".getBytes("UTF-8"));byte[] encrypted=cipher.doFinal(data.toString().getBytes("UTF-8"));
  JSONObject envelope=new JSONObject().put("format","MEXICOTV-ACCOUNTS-1").put("kdf","PBKDF2WithHmacSHA1").put("iterations",150000).put("salt",Base64.encodeToString(salt,Base64.NO_WRAP)).put("iv",Base64.encodeToString(iv,Base64.NO_WRAP)).put("data",Base64.encodeToString(encrypted,Base64.NO_WRAP));
  Arrays.fill(key,(byte)0);return envelope.toString().getBytes("UTF-8");
 }
 static ArrayList<Profile> importBackup(InputStream input,char[] password)throws Exception{
  if(password==null||password.length<8)throw new IOException("Contraseña no válida");
  ByteArrayOutputStream buffer=new ByteArrayOutputStream();byte[] chunk=new byte[8192];int n,total=0;while((n=input.read(chunk))!=-1){total+=n;if(total>1024*1024)throw new IOException("El respaldo excede el tamaño permitido");buffer.write(chunk,0,n);}
  JSONObject envelope=new JSONObject(new String(buffer.toByteArray(),"UTF-8"));if(!"MEXICOTV-ACCOUNTS-1".equals(envelope.optString("format"))||envelope.optInt("iterations")!=150000)throw new IOException("Formato de respaldo no compatible");
  byte[] salt=Base64.decode(envelope.getString("salt"),Base64.NO_WRAP),iv=Base64.decode(envelope.getString("iv"),Base64.NO_WRAP),encrypted=Base64.decode(envelope.getString("data"),Base64.NO_WRAP);if(salt.length!=16||iv.length!=12||encrypted.length>512*1024)throw new IOException("Respaldo inválido");
  PBEKeySpec spec=new PBEKeySpec(password,salt,150000,256);byte[] key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();spec.clearPassword();
  byte[] plain;try{Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,new javax.crypto.spec.SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));cipher.updateAAD("MEXICOTV-ACCOUNTS-1".getBytes("UTF-8"));plain=cipher.doFinal(encrypted);}finally{Arrays.fill(key,(byte)0);}
  JSONArray data=new JSONArray(new String(plain,"UTF-8"));if(data.length()>20)throw new IOException("El respaldo supera el límite de 20 cuentas");ArrayList<Profile> profiles=new ArrayList<>();HashSet<String> ids=new HashSet<>();
  for(int i=0;i<data.length();i++){JSONObject o=data.getJSONObject(i);String id=o.getString("id"),name=o.getString("name"),server=o.getString("server"),format=o.optString("format","m3u8"),user=o.optString("user"),pass=o.optString("password");if(id.trim().isEmpty()||name.trim().isEmpty()||!ids.add(id)||(!format.equals("m3u")&&!format.equals("m3u8")&&!format.equals("ts")))throw new IOException("Perfil inválido en el respaldo");if(format.equals("m3u")){if(!server.startsWith("http://")&&!server.startsWith("https://")&&!server.startsWith("content://"))throw new IOException("URL M3U inválida");}else server=normalizeServer(server);profiles.add(new Profile(id,name,server,user,pass,format));}
  Arrays.fill(plain,(byte)0);return profiles;
 }
 static byte[] exportPlainBackup(List<Profile> profiles)throws Exception{
  if(profiles==null||profiles.size()>20)throw new IOException("Cantidad de cuentas no válida");
  JSONArray accounts=new JSONArray();for(Profile p:profiles)accounts.put(p.json());
  JSONObject root=new JSONObject().put("format","MEXICOTV-ACCOUNTS-PLAIN-1").put("version",1).put("accounts",accounts);
  return root.toString(2).getBytes("UTF-8");
 }
 static ArrayList<Profile> importPlainBackup(InputStream input)throws Exception{
  ByteArrayOutputStream buffer=new ByteArrayOutputStream();byte[] chunk=new byte[8192];int n,total=0;
  while((n=input.read(chunk))!=-1){total+=n;if(total>1024*1024)throw new IOException("El respaldo excede el tamaño permitido");buffer.write(chunk,0,n);}
  JSONObject root=new JSONObject(new String(buffer.toByteArray(),"UTF-8"));
  if(!"MEXICOTV-ACCOUNTS-PLAIN-1".equals(root.optString("format"))||root.optInt("version")!=1)throw new IOException("Formato de respaldo no compatible");
  JSONArray data=root.getJSONArray("accounts");if(data.length()>20)throw new IOException("El respaldo supera el límite de 20 cuentas");
  ArrayList<Profile> profiles=new ArrayList<>();HashSet<String> ids=new HashSet<>();
  for(int i=0;i<data.length();i++){JSONObject o=data.getJSONObject(i);String id=o.getString("id"),name=o.getString("name"),server=o.getString("server"),format=o.optString("format","m3u8"),user=o.optString("user"),pass=o.optString("password");
   if(id.trim().isEmpty()||name.trim().isEmpty()||!ids.add(id)||(!format.equals("m3u")&&!format.equals("m3u8")&&!format.equals("ts")))throw new IOException("Perfil inválido en el respaldo");
   if(format.equals("m3u")){if(!server.startsWith("http://")&&!server.startsWith("https://")&&!server.startsWith("content://"))throw new IOException("URL M3U inválida");}else server=normalizeServer(server);
   profiles.add(new Profile(id,name,server,user,pass,format));
  }
  return profiles;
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
 static final class Result{final ArrayList<MainActivity.Channel> live=new ArrayList<>(),vod=new ArrayList<>();int failed=0,movieCount=0,seriesCount=0;boolean liveOk,movieOk,seriesOk;boolean allowHls=true,allowTs=true,truncated=false,incomplete=false;String diagnostic="";final HashMap<String,String> media=new HashMap<>();}
 interface RowSink{void accept(Map<String,String> row)throws Exception;}
 static void rows(Profile p,String action,Set<String> fields,RowSink sink)throws Exception{
  String url=p.server+"/player_api.php?username="+PrivateHttp.encode(p.user)+"&password="+PrivateHttp.encode(p.password)+"&action="+action;
  try(PrivateHttp.Stream response=PrivateHttp.open(url,PrivateHttp.CATALOG_MAX,"application/json");android.util.JsonReader reader=new android.util.JsonReader(new InputStreamReader(response.input,"UTF-8"))){
   if(reader.peek()!=android.util.JsonToken.BEGIN_ARRAY)throw new PrivateHttp.Failure("La API no devolvió un catálogo JSON en forma de lista");
   reader.beginArray();while(reader.hasNext()){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(reader.peek()!=android.util.JsonToken.BEGIN_OBJECT){reader.skipValue();continue;}Map<String,String> row=new HashMap<>();reader.beginObject();while(reader.hasNext()){String key=reader.nextName();android.util.JsonToken token=reader.peek();if(fields.contains(key)&&(token==android.util.JsonToken.STRING||token==android.util.JsonToken.NUMBER))row.put(key,reader.nextString());else reader.skipValue();}reader.endObject();sink.accept(row);}reader.endArray();
  }
 }
 static String value(Map<String,String> row,String key,String fallback){String v=row.get(key);return v==null?fallback:v;}
 static HashMap<String,String> categories(Profile p,String type){HashMap<String,String> map=new HashMap<>();try{rows(p,"get_"+type+"_categories",new HashSet<>(Arrays.asList("category_id","category_name")),o->{if(map.size()<5000)map.put(value(o,"category_id",""),value(o,"category_name","General"));});}catch(Exception ignored){}return map;}
 static void collect(Profile p,String type,String action,String field,String kind,ArrayList<MainActivity.Channel> out,String liveFormat,Result result,Progress progress)throws Exception{
  HashMap<String,String> groups=categories(p,type);HashSet<String> seen=new HashSet<>();int start=out.size();final int[] published={0};final long[] last={0};
  rows(p,action,new HashSet<>(Arrays.asList(field,"name","title","category_id","container_extension","stream_icon","cover","cover_big")),o->{if(out.size()-start>=MAX_ITEMS){result.truncated=true;return;}String id=value(o,field,"").replaceFirst("\\.0+$",""),name=value(o,"name",value(o,"title","")).trim();if(!numericId(id)||name.isEmpty())return;if(!seen.add(id))return;
   String category=groups.get(value(o,"category_id",""));if(category==null||category.trim().isEmpty())category="General";
   String ext=kind.equals("live")?liveFormat:kind.equals("series")?"list":extension(value(o,"container_extension",""),"mp4");String route=kind.equals("series")?"show":kind;
   String poster=value(o,"cover_big",value(o,"cover",value(o,"stream_icon","")));if(poster.length()>2048||!Playlist.network(poster))poster="";out.add(new MainActivity.Channel(name,ref(p,route,id,ext),category,"Otros",kind,"other","Xtream · "+p.name,"","",poster));if(kind.equals("movie"))result.movieCount++;else if(kind.equals("series"))result.seriesCount++;int count=out.size()-start;long now=android.os.SystemClock.elapsedRealtime();if(progress!=null&&(count==5000||count-published[0]>=5000&&now-last[0]>=1800)){published[0]=count;last[0]=now;String label=kind.equals("live")?"TV":kind.equals("movie")?"Películas":"Series";progress.update(new Result(),label+" disponibles: "+count+" · Preparando más contenido…");}});
 }
 static boolean numericId(String id){if(id.isEmpty())return false;for(int i=0;i<id.length();i++)if(id.charAt(i)<'0'||id.charAt(i)>'9')return false;return true;}
 static String issue(String stage,Exception e){return stage+": "+PrivateHttp.safeError(e);}
 interface Progress {void update(Result result,String stage);}
 static Result load(Context context,Profile p,JSONObject authorized,Progress progress)throws Exception{
  JSONObject info=authorized==null?auth(p):authorized;boolean allowHls=true,allowTs=true;String format=p.format.equals("ts")?"ts":"m3u8";JSONArray allowed=info.optJSONArray("allowed_output_formats");if(allowed!=null&&allowed.length()>0){boolean ts=false,hls=false;for(int i=0;i<allowed.length();i++){ts|=allowed.optString(i).equals("ts");hls|=allowed.optString(i).equals("m3u8");}allowHls=hls;allowTs=ts;if(format.equals("m3u8")&&!hls&&ts)format="ts";if(format.equals("ts")&&!ts&&hls)format="m3u8";}
  Result r=new Result();r.allowHls=allowHls;r.allowTs=allowTs;String tvError="";
  try{collect(p,"live","get_live_streams","stream_id","live",r.live,format,r,progress);r.liveOk=true;}catch(Exception e){r.failed++;tvError=issue("TV",e);r.diagnostic=tvError;if(!r.live.isEmpty()){r.liveOk=true;r.incomplete=true;}}
  if(r.live.isEmpty()&&!Thread.currentThread().isInterrupted()&&!tvError.contains("HTTP 401")&&!tvError.contains("HTTP 403")&&!tvError.contains("HTTP 429")&&!tvError.contains("Redirección")){
   if(progress!=null)progress.update(new Result(),"No se recibieron canales; consultando otra fuente…");
   try{String url=p.server+"/get.php?username="+PrivateHttp.encode(p.user)+"&password="+PrivateHttp.encode(p.password)+"&type=m3u_plus&output="+format;Result m=Playlist.load(context,p,url,progress);if(!m.live.isEmpty()){r.live.addAll(m.live);for(MainActivity.Channel ch:m.live)r.media.put(ch.url,m.media.get(ch.url));r.liveOk=true;r.incomplete|=m.incomplete;r.diagnostic+=" TV recuperada mediante M3U Plus.";}}catch(Exception e){r.liveOk=false;r.failed++;r.diagnostic+=" | "+issue("M3U Plus",e);}
  }
  if(progress!=null)progress.update(new Result(),"Consultando películas…");if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
  try{collect(p,"vod","get_vod_streams","stream_id","movie",r.vod,format,r,null);r.movieOk=true;}catch(Exception e){r.failed++;r.diagnostic+=" | "+issue("Películas",e);}
  if(progress!=null)progress.update(new Result(),"Consultando series…");if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
  try{collect(p,"series","get_series","series_id","series",r.vod,format,r,null);r.seriesOk=true;}catch(Exception e){r.failed++;r.diagnostic+=" | "+issue("Series",e);}
  if(r.live.isEmpty()&&r.vod.isEmpty())throw new PrivateHttp.Failure("Cuenta aceptada, pero no se recibieron canales ni contenido. "+r.diagnostic);
  if(r.truncated){r.failed++;r.diagnostic+=" Límite de "+MAX_ITEMS+" elementos por tipo alcanzado.";}return r;
 }
 static Result copy(Result source){Result r=new Result();int liveCount=Math.min(source.live.size(),MAX_ITEMS),vodCount=Math.min(source.vod.size(),2*MAX_ITEMS);r.live.addAll(source.live.subList(0,liveCount));r.vod.addAll(source.vod.subList(0,vodCount));r.liveOk=source.liveOk;r.movieOk=source.movieOk;r.seriesOk=source.seriesOk;r.movieCount=source.movieCount;r.seriesCount=source.seriesCount;r.failed=source.failed;r.allowHls=source.allowHls;r.allowTs=source.allowTs;r.truncated=source.truncated;r.incomplete=source.incomplete;r.diagnostic=source.diagnostic;r.media.putAll(source.media);return r;}
 static ArrayList<MainActivity.Channel> episodes(Profile p,MainActivity.Channel show)throws Exception{
  Uri u=Uri.parse(show.url);List<String> path=u.getPathSegments();if(!p.id.equals(u.getHost())||path.size()!=2||!path.get(0).equals("show")||!path.get(1).matches("[0-9]+\\.list"))throw new IOException("Serie inválida");String id=path.get(1).split("\\.")[0];Object result=request(p,"get_series_info","&series_id="+id);if(!(result instanceof JSONObject))throw new IOException("Serie no disponible");
  Object episodes=((JSONObject)result).opt("episodes");ArrayList<MainActivity.Channel> out=new ArrayList<>();if(episodes instanceof JSONObject){JSONObject seasons=(JSONObject)episodes;Iterator<String> keys=seasons.keys();while(keys.hasNext()){String key=keys.next();addEpisodes(p,show,key,seasons.optJSONArray(key),out);}}else if(episodes instanceof JSONArray){JSONArray seasons=(JSONArray)episodes;for(int i=0;i<seasons.length();i++){JSONArray a=seasons.optJSONArray(i);if(a!=null)addEpisodes(p,show,String.valueOf(i+1),a,out);else if(seasons.optJSONObject(i)!=null){addEpisodes(p,show,"1",seasons,out);break;}}}return out;
 }
 static void addEpisodes(Profile p,MainActivity.Channel show,String season,JSONArray a,ArrayList<MainActivity.Channel> out){if(a==null)return;for(int i=0;i<a.length()&&out.size()<3000;i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String id=o.optString("id");if(!id.matches("[0-9]+"))continue;String title=o.optString("title","Episodio");String label="T"+season+" · E"+o.optString("episode_num",String.valueOf(i+1))+" · "+title;out.add(new MainActivity.Channel(label,ref(p,"series",id,extension(o.optString("container_extension"),"mp4")),show.category,"Otros","episode","other","Xtream · "+p.name,"","",show.poster));}}
}
