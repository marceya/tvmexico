package mx.mexicotv.player;
import java.net.*;
import java.io.*;
import java.util.*;
import javax.net.ssl.SSLException;

final class PrivateHttp {
 static final class Failure extends IOException{Failure(String safe){super(safe);}}
 static String encode(String text)throws IOException{return URLEncoder.encode(text,"UTF-8").replace("+","%20");}
 static String server(String raw)throws Exception{
  String value=raw.trim();if(!value.contains("://"))throw new Failure("Indica http:// o https:// al inicio del servidor");
  URI u;try{u=new URI(value);}catch(URISyntaxException e){throw new Failure("Dirección del servidor inválida");}
  String scheme=u.getScheme();if(!("https".equalsIgnoreCase(scheme)||"http".equalsIgnoreCase(scheme))||u.getHost()==null||u.getRawUserInfo()!=null||u.getRawFragment()!=null)throw new Failure("Dirección del servidor inválida");
  String path=u.getRawPath();if(path==null)path="";while(path.endsWith("/"))path=path.substring(0,path.length()-1);
  for(String suffix:new String[]{"/player_api.php","/get.php","/xmltv.php"})if(path.endsWith(suffix)){path=path.substring(0,path.length()-suffix.length());break;}
  if(path.contains(".."))throw new Failure("Ruta del servidor inválida");
  return scheme.toLowerCase(Locale.ROOT)+"://"+u.getRawAuthority()+path;
 }
 static int port(URL u){return u.getPort()==-1?u.getDefaultPort():u.getPort();}
 static boolean allowed(URL from,URL to){if(!from.getHost().equalsIgnoreCase(to.getHost())||to.getUserInfo()!=null)return false;return from.getProtocol().equals(to.getProtocol())&&port(from)==port(to)||from.getProtocol().equals("http")&&to.getProtocol().equals("https")&&(port(from)==port(to)||port(from)==80&&port(to)==443);}
 static String status(int code){switch(code){case 401:return "HTTP 401: autenticación rechazada";case 403:return "HTTP 403: acceso rechazado por el servidor";case 404:return "HTTP 404: dirección o recurso no encontrado";case 429:return "HTTP 429: límite de solicitudes";default:return "HTTP "+code+": el servidor no completó la solicitud";}}
 static String safeError(Throwable e){if(e instanceof Failure)return e.getMessage();if(e instanceof UnknownHostException)return "No se encontró el servidor (DNS)";if(e instanceof SocketTimeoutException)return "Tiempo de espera agotado";if(e instanceof SSLException)return "Error de certificado o conexión HTTPS";if(e instanceof ConnectException)return "No se pudo conectar al servidor";if(e instanceof InterruptedIOException)return "Consulta interrumpida";if(e instanceof SecurityException)return "Permiso de archivo o conexión denegado";return "Respuesta incompatible o error de conexión";}
 static final class Response{final byte[] bytes;final String finalUrl;Response(byte[] b,String url){bytes=b;finalUrl=url;}}
 static Response get(String raw,int max,String accept)throws Exception{
  URL url=new URL(raw);for(int i=0;i<5;i++){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();HttpURLConnection conn=(HttpURLConnection)url.openConnection();try{conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(15000);conn.setReadTimeout(25000);conn.setUseCaches(false);conn.setRequestProperty("Accept",accept);conn.setRequestProperty("User-Agent","MexicoTV/2.8.1");int code=conn.getResponseCode();
   if(code==301||code==302||code==303||code==307||code==308){String location=conn.getHeaderField("Location");if(location==null)throw new Failure("Redirección sin destino");URL target=new URL(url,location);if(!allowed(url,target))throw new Failure("Redirección a otro servidor o conexión insegura; usa la dirección oficial final");url=target;continue;}
   if(code!=200)throw new Failure(status(code));ByteArrayOutputStream buf=new ByteArrayOutputStream();try(InputStream in=conn.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(buf.size()+n>max)throw new Failure("La lista supera el límite de 24 MB");buf.write(b,0,n);}}return new Response(buf.toByteArray(),url.toString());
  }finally{conn.disconnect();}}throw new Failure("Demasiadas redirecciones");
 }
}
