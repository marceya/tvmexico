package mx.mexicotv.player;

import android.content.Context;
import android.net.wifi.WifiManager;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

public final class DlnaManager {
 public static final class Device { public final String name,controlUrl; Device(String n,String u){name=n;controlUrl=u;} public String toString(){return name;} }
 public interface Listener { void onDevices(List<Device> devices); void onResult(boolean ok,String message); }
 private final Context context; private final ExecutorService worker=Executors.newSingleThreadExecutor(); private volatile boolean closed;
 public DlnaManager(Context c){context=c.getApplicationContext();}
 public void discover(Listener listener){worker.execute(()->{ArrayList<Device> found=new ArrayList<>();WifiManager.MulticastLock lock=null;try{
  WifiManager wifi=(WifiManager)context.getSystemService(Context.WIFI_SERVICE);if(wifi!=null){lock=wifi.createMulticastLock("MexicoTV-DLNA");lock.setReferenceCounted(false);lock.acquire();}
  InetAddress group=InetAddress.getByName("239.255.255.250");try(MulticastSocket socket=new MulticastSocket(null)){socket.setReuseAddress(true);socket.bind(new InetSocketAddress(0));socket.setSoTimeout(350);socket.setTimeToLive(2);String msg="M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: ssdp:all\r\n\r\n";byte[] bytes=msg.getBytes("UTF-8");socket.send(new DatagramPacket(bytes,bytes.length,group,1900));long until=System.currentTimeMillis()+3500;HashSet<String> locations=new HashSet<>();while(!closed&&System.currentTimeMillis()<until){try{byte[] data=new byte[8192];DatagramPacket packet=new DatagramPacket(data,data.length);socket.receive(packet);String response=new String(packet.getData(),0,packet.getLength(),"UTF-8");for(String line:response.split("\\r?\\n"))if(line.toLowerCase(Locale.ROOT).startsWith("location:")){String loc=line.substring(9).trim();if(loc.startsWith("http")&&locations.add(loc)){Device d=readDevice(loc,packet.getAddress());if(d!=null)found.add(d);}}}catch(SocketTimeoutException ignored){}}}
 }catch(Exception ignored){}finally{if(lock!=null&&lock.isHeld())try{lock.release();}catch(Exception ignored){}}
  final List<Device> result=Collections.unmodifiableList(found);if(!closed)post(()->listener.onDevices(result));
 });}
 private boolean sameLocalDevice(URL url,InetAddress sender){
  try{
   if(sender==null||sender.isLoopbackAddress()||sender.isAnyLocalAddress()||sender.isMulticastAddress()||!(sender.isSiteLocalAddress()||sender.isLinkLocalAddress()))return false;
   String protocol=url.getProtocol();if(!("http".equalsIgnoreCase(protocol)||"https".equalsIgnoreCase(protocol))||url.getHost()==null||url.getUserInfo()!=null||url.getRef()!=null)return false;
   InetAddress[] resolved=InetAddress.getAllByName(url.getHost());if(resolved.length==0)return false;for(InetAddress address:resolved)if(!sender.equals(address))return false;return true;
  }catch(Exception ignored){}
  return false;
 }
 private byte[] readBounded(InputStream input,int max)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n,total=0;
  while((n=input.read(buffer))!=-1){total+=n;if(total>max)throw new IOException("Descripción DLNA demasiado grande");out.write(buffer,0,n);}
  return out.toByteArray();
 }
 private Device readDevice(String location,InetAddress sender){
  HttpURLConnection c=null;
  try{
   URL description=new URL(location);if(!sameLocalDevice(description,sender))return null;
   c=(HttpURLConnection)description.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(2500);c.setReadTimeout(2500);c.setRequestProperty("User-Agent","MexicoTV/3.15");
   int status=c.getResponseCode();if(status<200||status>=300)return null;long length=c.getContentLengthLong();if(length>524288)return null;
   byte[] xml;try(InputStream in=c.getInputStream()){xml=readBounded(in,524288);}
   DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);f.setXIncludeAware(false);f.setExpandEntityReferences(false);f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);f.setFeature("http://xml.org/sax/features/external-general-entities",false);f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
   Document doc=f.newDocumentBuilder().parse(new ByteArrayInputStream(xml));NodeList services=doc.getElementsByTagNameNS("*","service");
   for(int i=0;i<services.getLength();i++){Element e=(Element)services.item(i);String type=child(e,"serviceType"),control=child(e,"controlURL");if(type.contains("AVTransport")&&!control.isEmpty()){URL endpoint=new URL(description,control);if(!sameLocalDevice(endpoint,sender))continue;NodeList names=doc.getElementsByTagNameNS("*","friendlyName");String name=names.getLength()>0?names.item(0).getTextContent():"Reproductor DLNA";return new Device(name,endpoint.toString());}}
  }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
  return null;
 }
 private String child(Element e,String name){NodeList n=e.getElementsByTagNameNS("*",name);return n.getLength()==0?"":n.item(0).getTextContent().trim();}
 public void play(Device device,String mediaUrl,String title,Listener listener){worker.execute(()->{boolean ok=false;String message="No se pudo confirmar la reproducción en el dispositivo.";try{soap(device.controlUrl,"SetAVTransportURI","<InstanceID>0</InstanceID><CurrentURI>"+xml(mediaUrl)+"</CurrentURI><CurrentURIMetaData></CurrentURIMetaData>");soap(device.controlUrl,"Play","<InstanceID>0</InstanceID><Speed>1</Speed>");String state="";for(int attempt=0;attempt<4&&!closed;attempt++){if(attempt>0)Thread.sleep(1000);String response=soap(device.controlUrl,"GetTransportInfo","<InstanceID>0</InstanceID>");state=transportState(response);if("PLAYING".equals(state)){ok=true;message="Reproducción confirmada en "+device.name;break;}if("NO_MEDIA_PRESENT".equals(state))break;}if(!ok)message="El dispositivo recibió la orden, pero no confirmó reproducción (estado: "+(state.isEmpty()?"desconocido":state)+").";}catch(InterruptedException e){Thread.currentThread().interrupt();message="Comprobación DLNA cancelada.";}catch(Exception e){message="El dispositivo rechazó la señal o no admite su formato/URL.";}final boolean success=ok;final String result=message;if(!closed)post(()->listener.onResult(success,result));});}
 private String soap(String endpoint,String action,String args)throws Exception{String service="urn:schemas-upnp-org:service:AVTransport:1";String body="<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:"+action+" xmlns:u=\""+service+"\">"+args+"</u:"+action+"></s:Body></s:Envelope>";HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();try{c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setConnectTimeout(5000);c.setReadTimeout(8000);c.setDoOutput(true);c.setRequestProperty("Content-Type","text/xml; charset=\"utf-8\"");c.setRequestProperty("SOAPACTION","\""+service+"#"+action+"\"");byte[] b=body.getBytes("UTF-8");c.setFixedLengthStreamingMode(b.length);try(OutputStream out=c.getOutputStream()){out.write(b);}int code=c.getResponseCode();if(code<200||code>=300)throw new IOException("UPnP HTTP "+code);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n,total=0;while((n=in.read(buf))!=-1){total+=n;if(total>262144)throw new IOException("Respuesta UPnP demasiado grande");out.write(buf,0,n);}return new String(out.toByteArray(),"UTF-8");}}finally{c.disconnect();}}
 private String transportState(String response){try{DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);f.setFeature("http://xml.org/sax/features/external-general-entities",false);f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);Document doc=f.newDocumentBuilder().parse(new org.xml.sax.InputSource(new StringReader(response)));NodeList nodes=doc.getElementsByTagNameNS("*","CurrentTransportState");return nodes.getLength()==0?"":nodes.item(0).getTextContent().trim().toUpperCase(Locale.ROOT);}catch(Exception e){return "";}}
 private String xml(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");}
 private void post(Runnable r){new android.os.Handler(android.os.Looper.getMainLooper()).post(r);}
 public void close(){closed=true;worker.shutdownNow();}
}
