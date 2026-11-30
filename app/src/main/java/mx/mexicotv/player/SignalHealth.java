package mx.mexicotv.player;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

final class SignalHealth {
 static final long RETRY_MS=3*60*60*1000L;
 static final int MAX=2000;
 final LinkedHashMap<String,Long> failures=new LinkedHashMap<>();
 static String scope(String url){if(url.startsWith("xtream://")){int slash=url.indexOf('/',9);if(slash>9)return url.substring(9,slash);}return "free";}
 static String key(String url){try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder(scope(url)).append(':');for(byte b:digest){int n=b&255;s.append(Character.forDigit(n>>>4,16)).append(Character.forDigit(n&15,16));}return s.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 void record(String url,long now){String k=key(url);failures.remove(k);failures.put(k,now);while(failures.size()>MAX)failures.remove(failures.keySet().iterator().next());}
 boolean hidden(String url,long now){Long time=failures.get(key(url));return time!=null&&now>=time&&now-time<RETRY_MS;}
 boolean success(String url){return failures.remove(key(url))!=null;}
 boolean reoffer(Collection<String> urls,long started){boolean changed=false;for(String url:urls){String k=key(url);Long time=failures.get(k);if(time!=null&&time<started){failures.remove(k);changed=true;}}return changed;}
 boolean removeScope(String scope){boolean changed=false;Iterator<String> it=failures.keySet().iterator();while(it.hasNext())if(it.next().startsWith(scope+":")){it.remove();changed=true;}return changed;}
 void prune(long now){Iterator<Long> it=failures.values().iterator();while(it.hasNext()){long time=it.next();if(time>now||now-time>=RETRY_MS)it.remove();}}
 // Authentication, connection limits and network-wide failures do not identify a dead channel.
 static boolean channelHttpFailure(int code){return code==404||code==410||code==415||code==422||code==500||code==502||code==503||code==504;}
}
