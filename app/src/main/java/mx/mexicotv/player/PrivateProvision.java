package mx.mexicotv.player;
import java.io.*;
import java.util.*;
import org.json.*;

// Only reads a local file or an explicitly supplied private-build asset.
@androidx.media3.common.util.UnstableApi
final class PrivateProvision {
 static final String ASSET="private-accounts.json";
 static List<Xtream.Profile> read(InputStream raw)throws Exception{
  ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=PrivateHttp.bounded(raw,65536)){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
  JSONObject root=new JSONObject(out.toString("UTF-8"));if(root.optInt("schema")!=1)throw new IOException("Formato de cuentas incompatible");JSONArray items=root.getJSONArray("accounts");if(items.length()<1||items.length()>20)throw new IOException("Cantidad de cuentas inválida");
  ArrayList<Xtream.Profile> profiles=new ArrayList<>();HashSet<String> seen=new HashSet<>();
  for(int i=0;i<items.length();i++){JSONObject item=items.getJSONObject(i);String name=item.getString("name").trim(),server=Xtream.normalizeServer(item.getString("server")),user=item.getString("username"),pass=item.getString("password"),format=item.optString("format","m3u8");if(name.isEmpty()||name.length()>120||user.isEmpty()||pass.isEmpty()||user.length()>512||pass.length()>512||!Arrays.asList("m3u8","ts").contains(format))throw new IOException("Datos de cuenta incompletos");String identity=server+"\n"+user;if(!seen.add(identity))continue;profiles.add(new Xtream.Profile(UUID.randomUUID().toString(),name,server,user,pass,format));}
  return profiles;
 }
 static ArrayList<Xtream.Profile> merge(List<Xtream.Profile> existing,List<Xtream.Profile> incoming)throws IOException{ArrayList<Xtream.Profile> next=new ArrayList<>(existing);for(Xtream.Profile p:incoming){boolean exists=false;for(Xtream.Profile e:next)if(!e.format.equals("m3u")&&e.server.equals(p.server)&&e.user.equals(p.user)){exists=true;break;}if(!exists)next.add(p);}if(next.size()>20)throw new IOException("Máximo de 20 listas");return next;}
}
