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
  InetAddress group=InetAddress.getByName("239.255.255.250");try(MulticastSocket socket=new MulticastSocket(null)){socket.setReuseAddress(true);socket.bind(new InetSocketAddress(0));socket.setSoTimeout(350);socket.setTimeToLive(2);String msg="M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: ssdp:all\r\n\r\n";byte[] bytes=msg.getBytes("UTF-8");socket.send(new DatagramPacket(bytes,bytes.length,group,1900));long until=System.currentTimeMillis()+3500;HashSet<String> locations=new HashSet<>();while(!closed&&System.currentTimeMillis()<until){try{byte[] data=new byte[8192];DatagramPacket packet=new DatagramPacket(data,data.length);socket.receive(packet);String response=new String(packet.getData(),0,packet.getLength(),"UTF-8");for(String line:response.split("\\r?\\n"))if(line.toLowerCase(Locale.ROOT).startsWith("location:")){String loc=line.substring(9).trim();if(loc.startsWith("http")&&locations.add(loc)){Device d=readDevice(loc);if(d!=null)found.add(d);}}}catch(SocketTimeoutException ignored){}}}
 }catch(Exception ignored){}finally{if(lock!=null&&lock.isHeld())try{lock.release();}catch(Exception ignored){}}
  final List<Device> result=Collections.unmodifiableList(found);if(!closed)post(()->listener.onDevices(result));
 });}
 private Device readDevice(String location){HttpURLConnection c=null;try{c=(HttpURLConnection)new URL(location).openConnection();c.setConnectTimeout(2500);c.setReadTimeout(2500);c.setRequestProperty("User-Agent","MexicoTV/2.9.7");try(InputStream in=c.getInputStream()){DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);f.setFeature("http://xml.org/sax/features/external-general-entities",false);f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);Document doc=f.newDocumentBuilder().parse(in);NodeList services=doc.getElementsByTagNameNS("*","service");for(int i=0;i<services.getLength();i++){Element e=(Element)services.item(i);String type=child(e,"serviceType"),control=child(e,"controlURL");if(type.contains("AVTransport")&&!control.isEmpty()){NodeList names=doc.getElementsByTagNameNS("*","friendlyName");String name=names.getLength()>0?names.item(0).getTextContent():"Reproductor DLNA";return new Device(name,new URL(new URL(location),control).toString());}}}}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}return null;}
 private String child(Element e,String name){NodeList n=e.getElementsByTagNameNS("*",name);return n.getLength()==0?"":n.item(0).getTextContent().trim();}
 public void play(Device device,String mediaUrl,String title,Listener listener){worker.execute(()->{boolean ok=false;String message="No se pudo enviar la reproducción al dispositivo.";try{soap(device.controlUrl,"SetAVTransportURI","<InstanceID>0</InstanceID><CurrentURI>"+xml(mediaUrl)+"</CurrentURI><CurrentURIMetaData></CurrentURIMetaData>");soap(device.controlUrl,"Play","<InstanceID>0</InstanceID><Speed>1</Speed>");ok=true;message="Enviando contenido a "+device.name;}catch(Exception e){message="El dispositivo rechazó la señal. Puede no admitir su formato o URL.";}final boolean success=ok;final String result=message;if(!closed)post(()->listener.onResult(success,result));});}
 private void soap(String endpoint,String action,String args)throws Exception{String service="urn:schemas-upnp-org:service:AVTransport:1";String body="<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:"+action+" xmlns:u=\""+service+"\">"+args+"</u:"+action+"></s:Body></s:Envelope>";HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();try{c.setRequestMethod("POST");c.setConnectTimeout(5000);c.setReadTimeout(8000);c.setDoOutput(true);c.setRequestProperty("Content-Type","text/xml; charset=\"utf-8\"");c.setRequestProperty("SOAPACTION","\""+service+"#"+action+"\"");byte[] b=body.getBytes("UTF-8");c.setFixedLengthStreamingMode(b.length);try(OutputStream out=c.getOutputStream()){out.write(b);}int code=c.getResponseCode();if(code<200||code>=300)throw new IOException("UPnP HTTP "+code);}finally{c.disconnect();}}
 private String xml(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");}
 private void post(Runnable r){new android.os.Handler(android.os.Looper.getMainLooper()).post(r);}
 public void close(){closed=true;worker.shutdownNow();}
}
