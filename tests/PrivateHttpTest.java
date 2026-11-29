package mx.mexicotv.player;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class PrivateHttpTest {
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 interface Task{void run()throws Exception;}
 static void fails(Task t,String fragment)throws Exception{try{t.run();throw new AssertionError("Expected failure: "+fragment);}catch(PrivateHttp.Failure e){check(e.getMessage().contains(fragment),"Wrong safe error");}}
 public static void main(String[] args)throws Exception{
  check(PrivateHttp.server(" https://example.com:8443/player_api.php?username=test&password=secret ").equals("https://example.com:8443"),"API normalization");
  check(PrivateHttp.server("http://example.com/sub/get.php?type=m3u_plus").equals("http://example.com/sub"),"M3U normalization");
  check(PrivateHttp.encode("a+b &ñ").equals("a%2Bb%20%26%C3%B1"),"Credential encoding");
  check(!PrivateHttp.allowed(new URL("https://example.com/a"),new URL("http://example.com/a")),"No downgrade");
  check(!PrivateHttp.allowed(new URL("https://example.com/a"),new URL("https://other.example/a")),"No cross-host redirect");
  check(PrivateHttp.allowed(new URL("http://example.com/a"),new URL("https://example.com/a")),"Same-host HTTPS upgrade");
  HttpServer mock=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  AtomicInteger hit=new AtomicInteger();
  mock.createContext("/player_api.php",e->{String q=e.getRequestURI().getRawQuery();byte[] data="{\"user_info\":{\"auth\":1,\"status\":\"Active\"}}".getBytes(StandardCharsets.UTF_8);if(q==null||!q.contains("username=a%2Bb")||!q.contains("password=x%26y")){e.sendResponseHeaders(401,-1);}else{e.sendResponseHeaders(200,data.length);e.getResponseBody().write(data);}e.close();});
  mock.createContext("/redirect",e->{e.getResponseHeaders().add("Location","/player_api.php?username=a%2Bb&password=x%26y");e.sendResponseHeaders(302,-1);e.close();});
  mock.createContext("/blocked",e->{e.getResponseHeaders().add("Location","http://localhost:"+mock.getAddress().getPort()+"/secret");e.sendResponseHeaders(302,-1);e.close();});
  mock.createContext("/secret",e->{hit.incrementAndGet();e.sendResponseHeaders(200,-1);e.close();});
  mock.createContext("/bad",e->{e.sendResponseHeaders(403,-1);e.close();});
  mock.createContext("/large",e->{byte[] b=new byte[64];e.sendResponseHeaders(200,b.length);e.getResponseBody().write(b);e.close();});
  mock.start();try{
   String base="http://127.0.0.1:"+mock.getAddress().getPort();
   String response=new String(PrivateHttp.get(base+"/redirect",1024,"application/json").bytes,StandardCharsets.UTF_8);check(response.contains("\"auth\":1"),"Mock authorized response");
   fails(()->PrivateHttp.get(base+"/player_api.php?username=no",1024,"application/json"),"HTTP 401");
   fails(()->PrivateHttp.get(base+"/bad",1024,"application/json"),"HTTP 403");
   fails(()->PrivateHttp.get(base+"/blocked",1024,"application/json"),"Redirección");
   check(hit.get()==0,"Cross-host destination must not receive request");
   fails(()->PrivateHttp.get(base+"/large",16,"*/*"),"límite");
  }finally{mock.stop(0);}
  System.out.println("PrivateHttp: pruebas de normalización, codificación, autenticación HTTP simulada, redirecciones y límites aprobadas.");
 }
}
