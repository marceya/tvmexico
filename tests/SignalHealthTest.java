package mx.mexicotv.player;
import java.util.*;
public final class SignalHealthTest {
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 public static void main(String[] args){
  SignalHealth h=new SignalHealth();String free="https://example.invalid/a.m3u8",priv="xtream://00000000-0000-0000-0000-000000000001/live/1.ts";
  h.record(free,1000);h.record(priv,1001);check(h.hidden(free,1100)&&h.hidden(priv,1100),"both sources hidden");
  check(!h.reoffer(Arrays.asList(free),999),"refresh started before failure must not clear it");
  check(h.reoffer(Arrays.asList(free),1100)&&!h.hidden(free,1200)&&h.hidden(priv,1200),"source isolation");
  check(!h.hidden(priv,1001+SignalHealth.RETRY_MS),"expiry");
  h.record(priv,2000);check(h.success(priv)&&!h.hidden(priv,2001),"successful playback restores");
  h.record(priv,3000);check(h.removeScope("00000000-0000-0000-0000-000000000001"),"delete profile");
  check(!SignalHealth.channelHttpFailure(401)&&!SignalHealth.channelHttpFailure(403)&&!SignalHealth.channelHttpFailure(429)&&SignalHealth.channelHttpFailure(404),"error distinction");
  check(!SignalHealth.key("https://example.invalid/private-password").contains("private-password"),"no secret URL in stored key");
  System.out.println("SignalHealth: ocultación, actualización, expiración y aislamiento OK");
 }
}
