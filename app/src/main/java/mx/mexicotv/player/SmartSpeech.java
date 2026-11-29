package mx.mexicotv.player;

import android.os.*;
import android.app.ActivityManager;
import android.content.Context;
import android.widget.Toast;
import androidx.media3.common.C;
import androidx.media3.exoplayer.audio.TeeAudioProcessor;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.security.MessageDigest;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

@androidx.media3.common.util.UnstableApi
final class SmartSpeech implements TeeAudioProcessor.AudioBufferSink {
 static final int COUNT=16000*6;
 static final String MODEL_URL="https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin";
 static final String HASH="818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7";
 private static volatile boolean nativeLoaded=false,nativeFailed=false;
 private static synchronized boolean loadNative(){if(nativeLoaded)return true;if(nativeFailed)return false;try{System.loadLibrary("mexicotv_speech");nativeLoaded=true;return true;}catch(LinkageError|SecurityException e){nativeFailed=true;return false;}}
 private static boolean supportedAbi(){for(String abi:Build.SUPPORTED_ABIS)if("arm64-v8a".equals(abi)||"armeabi-v7a".equals(abi)||"x86_64".equals(abi))return true;return false;}
 private static native long nativeOpen(String path);
 private static native void nativeClose(long handle);
 private static native byte[] nativeRecognize(long handle,float[] samples,int threads);
 final MainActivity a;final File model,partial;final ExecutorService worker=Executors.newSingleThreadExecutor();
 final AtomicBoolean busy=new AtomicBoolean(false);
 volatile boolean capture=false,closed=false,downloading=false;volatile int epoch=0;volatile HttpURLConnection connection;
 private float[] samples;private int size,rate,channels,encoding,phase;private float total;private int n;private double energy;private long handle;private long nextChunk;
 SmartSpeech(MainActivity a){this.a=a;model=new File(a.getFilesDir(),"whisper-tiny-q5_1.bin");partial=new File(a.getFilesDir(),"whisper-tiny.part");if(partial.exists())partial.delete();}
 boolean installed(){return model.isFile()&&model.length()>30_000_000&&model.length()<35_000_000;}
 boolean capable(){ActivityManager am=(ActivityManager)a.getSystemService(Context.ACTIVITY_SERVICE);return !nativeFailed&&supportedAbi()&&am!=null&&!am.isLowRamDevice();}
 String status(){return (nativeFailed||!supportedAbi())?"Motor de voz no incluido para esta arquitectura":!capable()?"Dispositivo con memoria limitada":downloading?"Descargando modelo":installed()?"Modelo de voz instalado (32 MB)":"Modelo de voz no instalado";}
 void download(){
  if(closed||downloading||installed()||!capable())return;
  if(a.getFilesDir().getUsableSpace()<48_000_000){Toast.makeText(a,"Espacio insuficiente para el modelo",Toast.LENGTH_LONG).show();return;}
  downloading=true;worker.execute(()->{boolean ok=false;try{
   HttpURLConnection c=(HttpURLConnection)new URL(MODEL_URL).openConnection();connection=c;c.setConnectTimeout(15000);c.setReadTimeout(20000);MessageDigest digest=MessageDigest.getInstance("SHA-256");long length=0;
   try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(partial)){byte[] buf=new byte[32768];int count;while(!closed&&downloading&&(count=in.read(buf))!=-1){length+=count;if(length>35_000_000)throw new IOException("Modelo demasiado grande");digest.update(buf,0,count);out.write(buf,0,count);}}
   StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
   if(!closed&&downloading&&HASH.equals(hex.toString()))ok=partial.renameTo(model);
  }catch(Exception ignored){}finally{HttpURLConnection c=connection;if(c!=null)c.disconnect();connection=null;partial.delete();downloading=false;}
  final boolean success=ok;a.runOnUiThread(()->{if(!closed){Toast.makeText(a,success?"Modelo de voz listo":"No se pudo descargar el modelo",Toast.LENGTH_LONG).show();a.updateSpeech();}});
  });
 }
 synchronized void enable(boolean on){
  on=on&&!closed&&installed()&&capable();
  if(capture==on)return;capture=on;if(on&&samples==null)samples=new float[COUNT];if(!on)samples=null;epoch++;size=0;phase=0;total=0;n=0;energy=0;nextChunk=0;
  if(!on&&!closed)worker.execute(this::free);
 }
 synchronized void reset(){epoch++;size=0;phase=0;n=0;total=0;energy=0;nextChunk=0;}
 @Override public synchronized void flush(int sampleRateHz,int channelCount,int pcmEncoding){rate=sampleRateHz;channels=channelCount;encoding=pcmEncoding;reset();}
 @Override public void handleBuffer(ByteBuffer buffer){
  if(!capture)return;
  synchronized(this){
   if(!capture||samples==null||encoding!=C.ENCODING_PCM_16BIT||rate<16000||channels<1||channels>8||busy.get()||SystemClock.elapsedRealtime()<nextChunk)return;
   ByteBuffer b=buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN);
   while(b.remaining()>=channels*2&&capture&&!busy.get()){
    float sample=0;for(int j=0;j<channels;j++)sample+=b.getShort()/32768f;sample/=channels;total+=sample;n++;phase+=16000;
    if(phase>=rate){phase-=rate;float v=total/n;total=0;n=0;samples[size++]=v;energy+=v*v;}
    if(size==COUNT){if(energy/COUNT>0.000035&&busy.compareAndSet(false,true)){
      float[] chunk=samples.clone();final int token=epoch;
      try{worker.execute(()->recognize(chunk,token));}catch(RejectedExecutionException e){busy.set(false);}
     }size=0;energy=0;}
   }
  }
 }
 private void recognize(float[] chunk,int token){
  long start=SystemClock.elapsedRealtime();
  try{if(!capture||closed||token!=epoch)return;if(!loadNative()){a.runOnUiThread(()->{if(!closed){enable(false);Toast.makeText(a,"Motor de voz no compatible con este dispositivo",Toast.LENGTH_SHORT).show();}});return;}if(handle==0)handle=nativeOpen(model.getAbsolutePath());if(handle==0){a.runOnUiThread(()->{if(!closed){enable(false);Toast.makeText(a,"No se pudo iniciar el modelo de voz",Toast.LENGTH_SHORT).show();}});return;}byte[] result=nativeRecognize(handle,chunk,Math.max(1,Math.min(2,Runtime.getRuntime().availableProcessors()/2)));
   if(result!=null){String value=new String(result,java.nio.charset.StandardCharsets.UTF_8);int sep=value.indexOf('\n');if(sep>0){String language=value.substring(0,sep),words=value.substring(sep+1).trim();if(!words.isEmpty())a.runOnUiThread(()->{if(!closed&&capture&&token==epoch&&a.translator!=null)a.translator.generated(language,words);});}}
  }catch(RuntimeException|LinkageError ignored){}finally{synchronized(this){nextChunk=SystemClock.elapsedRealtime()+Math.max(1500,Math.min(12000,SystemClock.elapsedRealtime()-start));busy.set(false);}}
 }
 private void free(){if(handle!=0){nativeClose(handle);handle=0;}}
 void delete(){enable(false);downloading=false;HttpURLConnection c=connection;if(c!=null)c.disconnect();if(!closed)worker.execute(()->{free();model.delete();partial.delete();a.runOnUiThread(()->{if(!closed)Toast.makeText(a,"Modelo de voz eliminado",Toast.LENGTH_SHORT).show();});});}
 void close(){if(closed)return;enable(false);closed=true;downloading=false;HttpURLConnection c=connection;if(c!=null)c.disconnect();worker.execute(()->{free();partial.delete();});worker.shutdown();}
}
