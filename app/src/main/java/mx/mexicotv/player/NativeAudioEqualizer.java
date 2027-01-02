package mx.mexicotv.player;

import android.media.audiofx.Equalizer;

/** Lazy wrapper around Android's native audio equalizer. */
public final class NativeAudioEqualizer implements AutoCloseable {
 private Equalizer effect;
 public NativeAudioEqualizer(int audioSessionId) {
  if(audioSessionId<=0)throw new IllegalArgumentException("Audio session unavailable");
  effect=new Equalizer(0,audioSessionId);
 }
 public short bands(){return effect==null?0:effect.getNumberOfBands();}
 public short[] levelRange(){return effect==null?new short[]{0,0}:effect.getBandLevelRange();}
 public void setEnabled(boolean enabled){if(effect!=null)effect.setEnabled(enabled);}
 public void setBand(short band,short level){if(effect!=null&&band>=0&&band<effect.getNumberOfBands()){short[] range=effect.getBandLevelRange();effect.setBandLevel(band,(short)Math.max(range[0],Math.min(range[1],level)));}}
 public short centerFrequency(short band){return effect==null?(short)0:(short)effect.getCenterFreq(band);}
 public boolean enabled(){return effect!=null&&effect.getEnabled();}
 @Override public void close(){if(effect!=null){try{effect.setEnabled(false);}catch(RuntimeException ignored){}try{effect.release();}catch(RuntimeException ignored){}effect=null;}}
}