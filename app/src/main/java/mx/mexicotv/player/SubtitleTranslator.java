package mx.mexicotv.player;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.media3.common.C;
import androidx.media3.common.Tracks;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.text.Cue;
import androidx.media3.common.text.CueGroup;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.languageid.LanguageIdentifier;

@androidx.media3.common.util.UnstableApi
final class SubtitleTranslator {
 private final MainActivity activity;
 private final PlayerView video;
 private final ExoPlayer player;
 private final TextView overlay;
 private final SharedPreferences prefs;
 private LanguageIdentifier identifier;
 private Translator model;
 private String modelLanguage="",failedLanguage="",lastText="",trackLanguage="";
 private boolean enabled,eligible,closed,downloading,ready,selecting,hasText,spanishAudio;
 private int font,opacity,position,serial,modelSerial,mode; private boolean suspended;
 private boolean translating;
 SubtitleTranslator(MainActivity a,FrameLayout stage,PlayerView v,ExoPlayer p){
  activity=a;video=v;player=p;prefs=a.getPreferences(0);
  mode=prefs.getInt("cc_mode",0);enabled=prefs.getBoolean("cc_translate",false);font=prefs.getInt("cc_size",1);opacity=prefs.getInt("cc_opacity",1);position=prefs.getInt("cc_position",0);
  overlay=new TextView(a);overlay.setTextColor(Color.WHITE);overlay.setTypeface(null,Typeface.BOLD);overlay.setGravity(Gravity.CENTER);overlay.setMaxLines(2);overlay.setEllipsize(android.text.TextUtils.TruncateAt.END);overlay.setPadding(a.dp(8),a.dp(4),a.dp(8),a.dp(4));overlay.setVisibility(View.GONE);stage.addView(overlay,new FrameLayout.LayoutParams(-2,-2));a.bar.bringToFront();appearance();
 }
 boolean isEnabled(){return enabled;}
 private boolean active(){return !closed&&enabled&&eligible&&!spanishAudio&&!suspended;}
 private void appearance(){
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_HORIZONTAL|(position==0?Gravity.BOTTOM:Gravity.TOP));
  lp.setMargins(activity.dp(12),activity.dp(position==1?48:4),activity.dp(12),activity.dp(12));overlay.setLayoutParams(lp);
  overlay.setTextSize((font==0?12:font==2?20:16)+(activity.tvMode()?3:0));overlay.setBackgroundColor(opacity==0?0x55000000:opacity==2?0xe6000000:0xa6000000);
 }
 private void clear(){serial++;lastText="";overlay.setText("");overlay.setVisibility(View.GONE);if(video.getSubtitleView()!=null)video.getSubtitleView().setVisibility(View.VISIBLE);}
 private void display(String s){overlay.setText(s);overlay.setVisibility(s.isEmpty()?View.GONE:View.VISIBLE);if(video.getSubtitleView()!=null)video.getSubtitleView().setVisibility(s.isEmpty()?View.VISIBLE:View.INVISIBLE);}
 private String language(String tag){if(tag==null||tag.isEmpty()||tag.equals("und"))return null;String code=tag.toLowerCase(java.util.Locale.ROOT).split("[-_]",2)[0];if(code.equals("spa"))code="es";else if(code.equals("eng"))code="en";else if(code.equals("fra")||code.equals("fre"))code="fr";else if(code.equals("deu")||code.equals("ger"))code="de";else if(code.equals("ita"))code="it";else if(code.equals("por"))code="pt";else if(code.equals("rus"))code="ru";return TranslateLanguage.fromLanguageTag(code);}
 boolean wantsSpeech(){return active()&&mode!=1&&(mode==2||!hasText);}
 void suspend(boolean value){if(suspended==value)return;suspended=value;if(value){clear();releaseModel();}else if(!closed){tracksChanged(player.getCurrentTracks());cuesChanged(player.getCurrentCues());}}
 void generated(String source,String words){if(!wantsSpeech())return;String code=language(source);if(code==null)return;clear();lastText=words;final int token=serial;if("es".equals(code))display(words);else translate(words,code,token);activity.catalogHandler.postDelayed(()->{if(valid(token))clear();},10000);}
 void setChannel(boolean international){
  eligible=international;spanishAudio=false;hasText=false;trackLanguage="";failedLanguage="";clear();releaseModel();
  if(!closed)player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT,false).setPreferredTextLanguage("es").setSelectUndeterminedTextLanguage(false).build());
 }
 void tracksChanged(Tracks tracks){
  if(closed||selecting)return;
  boolean esAudio=false;String selectedText=null;boolean foundSelected=false;Tracks.Group best=null;int bestIndex=0;int priority=-1;hasText=false;
  for(Tracks.Group g:tracks.getGroups()){
   if(g.getType()==C.TRACK_TYPE_AUDIO){for(int i=0;i<g.length;i++)if(g.isTrackSelected(i)&&"es".equals(language(g.getTrackFormat(i).language)))esAudio=true;}
   if(g.getType()!=C.TRACK_TYPE_TEXT)continue;
   for(int i=0;i<g.length;i++){
    if(!g.isTrackSupported(i))continue;hasText=true;String code=language(g.getTrackFormat(i).language);
    if(g.isTrackSelected(i)){foundSelected=true;selectedText=code;}
    int rank="es".equals(code)?3:code!=null?2:1;
    if(rank>priority){best=g;bestIndex=i;priority=rank;}
   }
  }
  spanishAudio=esAudio;activity.updateSpeech();String next=selectedText==null?"":selectedText;
  if(!next.equals(trackLanguage)){trackLanguage=next;clear();}
  if(!active()){clear();return;}
  if(best!=null&&(!foundSelected||("es".equals(language(best.getTrackFormat(bestIndex).language))&&!"es".equals(selectedText)))){
   selecting=true;
   try{TrackSelectionParameters nextParams=player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT,false).setOverrideForType(new TrackSelectionOverride(best.getMediaTrackGroup(),bestIndex)).build();player.setTrackSelectionParameters(nextParams);}finally{selecting=false;}
  }
 }
 void cuesChanged(CueGroup group){
  if(!active()){clear();return;}
  if(mode==2){if(video.getSubtitleView()!=null)video.getSubtitleView().setVisibility(View.INVISIBLE);return;}
  StringBuilder b=new StringBuilder();for(Cue c:group.cues)if(c.text!=null){if(b.length()>0)b.append("\n");b.append(c.text);}
  String input=b.toString().trim();if(input.equals(lastText))return;
  clear();lastText=input;if(input.isEmpty())return;
  final int token=serial;
  if("es".equals(trackLanguage))return;
  if(!trackLanguage.isEmpty()){translate(input,trackLanguage,token);return;}
  try{if(identifier==null)identifier=LanguageIdentification.getClient();identifier.identifyLanguage(input).addOnSuccessListener(code->{if(valid(token)){String source=language(code);if(source!=null&&!"es".equals(source))translate(input,source,token);}}).addOnFailureListener(e->{});}catch(RuntimeException ignored){}
 }
 private boolean valid(int token){return active()&&token==serial;}
 private void translate(String input,String source,int token){
  if(!valid(token)||source.equals(failedLanguage))return;
  if(!source.equals(modelLanguage)){releaseModel();try{model=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(TranslateLanguage.SPANISH).build());modelLanguage=source;}catch(RuntimeException e){failedLanguage=source;return;}}
  if(!ready){
   if(downloading)return;downloading=true;final int ms=modelSerial;
   Toast.makeText(activity,"Preparando modelo de traducción",Toast.LENGTH_SHORT).show();
   model.downloadModelIfNeeded().addOnSuccessListener(v->{if(closed||ms!=modelSerial)return;downloading=false;ready=true;if(active()&&!lastText.isEmpty())translate(lastText,source,serial);}).addOnFailureListener(e->{if(closed||ms!=modelSerial)return;downloading=false;failedLanguage=source;Toast.makeText(activity,"Modelo de traducción no disponible; se conservan los subtítulos originales",Toast.LENGTH_SHORT).show();});
   return;
  }
  if(translating)return;translating=true;final int ms=modelSerial;
  model.translate(input).addOnSuccessListener(result->{if(closed||ms!=modelSerial)return;translating=false;if(valid(token))display(result);else if(active()&&!lastText.isEmpty())translate(lastText,source,serial);}).addOnFailureListener(e->{if(closed||ms!=modelSerial)return;translating=false;});
 }
 private void releaseModel(){modelSerial++;if(model!=null){model.close();model=null;}modelLanguage="";downloading=false;ready=false;translating=false;}
 void settings(Runnable onChange){
  String[] options={enabled?"Desactivar traducción":"Activar traducción","Tamaño del texto","Fondo de subtítulos","Posición","Estado de la señal","Modo de subtítulos","Descargar modelo de voz","Eliminar modelos"};
  activity.sortedMenu(new AlertDialog.Builder(activity).setTitle("Subtítulos inteligentes"),options,(d,i)->{
   if(i==0){enabled=!enabled;prefs.edit().putBoolean("cc_translate",enabled).apply();failedLanguage="";clear();if(!enabled){releaseModel();player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT).setPreferredTextLanguage("es").build());}else {tracksChanged(player.getCurrentTracks());cuesChanged(player.getCurrentCues());}activity.updateSpeech();onChange.run();}
   else if(i==1)choice("Tamaño",new String[]{"Pequeño","Mediano","Grande"},font,n->{font=n;prefs.edit().putInt("cc_size",n).apply();appearance();});
   else if(i==2)choice("Fondo",new String[]{"Suave","Medio","Oscuro"},opacity,n->{opacity=n;prefs.edit().putInt("cc_opacity",n).apply();appearance();});
   else if(i==3)choice("Posición",new String[]{"Inferior","Superior"},position,n->{position=n;prefs.edit().putInt("cc_position",n).apply();appearance();});
   else if(i==5)choice("Modo de subtítulos",new String[]{"Automático (pistas o voz)","Ligero (solo pistas)","Inteligente (voz)"},mode,n->{mode=n;prefs.edit().putInt("cc_mode",n).apply();clear();activity.updateSpeech();});
   else if(i==6)activity.downloadSpeechModel();
   else if(i==7)activity.storageDialog();
   else new AlertDialog.Builder(activity).setTitle("Estado de subtítulos").setMessage(!eligible?"Disponible solo en canales internacionales.":spanishAudio?"La pista de audio seleccionada está en español.":!hasText?"Sin pistas de subtítulos. Voz experimental: "+activity.speech.status():"Hay pistas de subtítulos. Se traducen las pistas de texto compatibles al español. Voz: "+activity.speech.status()).setPositiveButton("Cerrar",null).show();
  }).setNegativeButton("Cerrar",null).show();
 }
 private interface Choice{void apply(int n);}
 private void choice(String title,String[] items,int current,Choice cb){AlertDialog.Builder b=new AlertDialog.Builder(activity).setTitle(title);android.content.DialogInterface.OnClickListener listener=(d,n)->{cb.apply(n);d.dismiss();};if(title.equals("Modo de subtítulos"))activity.sortedChoice(b,items,current,listener);else b.setSingleChoiceItems(items,current,listener);b.setNegativeButton("Cancelar",null).show();}
 void deleteTranslationModels(){enabled=false;prefs.edit().putBoolean("cc_translate",false).apply();activity.updateSpeech();activity.styleButton(activity.ccButton,false);clear();releaseModel();com.google.mlkit.common.model.RemoteModelManager mgr=com.google.mlkit.common.model.RemoteModelManager.getInstance();mgr.getDownloadedModels(com.google.mlkit.nl.translate.TranslateRemoteModel.class).addOnSuccessListener(models->{for(com.google.mlkit.nl.translate.TranslateRemoteModel m:models)mgr.deleteDownloadedModel(m);Toast.makeText(activity,"Se solicitó eliminar los modelos de traducción",Toast.LENGTH_SHORT).show();});}
 void close(){closed=true;clear();releaseModel();if(identifier!=null){identifier.close();identifier=null;}}
}
