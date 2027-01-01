package mx.mexicotv.player;

import android.content.Context;
import android.net.Uri;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Imports private Xtream/M3U catalogs into isolated SQLite partitions.
 * Only one bounded batch is retained by the importer at any time.
 */
@androidx.media3.common.util.UnstableApi
final class PrivateCatalogImporter {
    static final int BATCH_SIZE = 250;
    interface Progress { void update(String label, int committed, String kind); }
    static final class Outcome {
        int liveCount, movieCount, seriesCount, failed;
        boolean liveOk, movieOk, seriesOk, allowHls=true, allowTs=true, incomplete, truncated;
        String diagnostic="";
        String stage="";
    }

    private final Context context;
    private final Xtream.Profile profile;
    private final CatalogDatabase db;
    private final String stage;
    private final Progress progress;
    private final Outcome outcome = new Outcome();
    private final HashMap<String,ArrayList<MainActivity.Channel>> batches = new HashMap<>();
    private final HashMap<String,String> mediaBatch = new HashMap<>();
    private int committed;
    private String currentKind="";

    private PrivateCatalogImporter(Context c, Xtream.Profile p, Progress callback) {
        context=c.getApplicationContext(); profile=p; db=new CatalogDatabase(context);
        stage="stage_"+Long.toHexString(android.os.SystemClock.elapsedRealtimeNanos());
        progress=callback;
        for(String k:new String[]{"live","movie","series"})batches.put(k,new ArrayList<>(BATCH_SIZE));
    }

    static Outcome run(Context c, Xtream.Profile p, JSONObject authorized, Progress callback) throws Exception {
        PrivateCatalogImporter importer=new PrivateCatalogImporter(c,p,callback);
        try {
            if("m3u".equals(p.format)) importer.readM3u(p.server);
            else importer.readXtream(authorized);
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            if(importer.outcome.liveCount+importer.outcome.movieCount+importer.outcome.seriesCount==0)
                throw new PrivateHttp.Failure("La lista no contiene contenido multimedia válido.");
            String[] kinds={"live","movie","series"};
            String[] stages={importer.stage,importer.stage,importer.stage};
            String[] targets={"xtream","xtream","xtream"};
            if(!importer.db.finishCatalogImports(p.id,kinds,stages,targets,new boolean[]{importer.outcome.liveOk,importer.outcome.movieOk,importer.outcome.seriesOk}))
                throw new PrivateHttp.Failure("No se pudo validar el catálogo recibido.");
            importer.db.putSetting("private_catalog_updated_"+p.id,Long.toString(System.currentTimeMillis()));
            importer.db.putSetting("private_catalog_allow_hls_"+p.id,Boolean.toString(importer.outcome.allowHls));
            importer.db.putSetting("private_catalog_allow_ts_"+p.id,Boolean.toString(importer.outcome.allowTs));
            importer.publish("Catálogo guardado",importer.committed,"");
            return importer.outcome;
        } catch(Exception e) {
            importer.db.discardCatalogImport(p.id,new String[]{"live","movie","series"},
                    new String[]{importer.stage,importer.stage,importer.stage});
            importer.db.discardImportMedia(p.id,importer.stage);
            throw e;
        } finally { importer.db.close(); }
    }

    static boolean restoreLegacySnapshot(Context context,Xtream.Profile profile,PrivateCatalog.Snapshot snapshot) {
        if(snapshot==null||profile==null)return false;
        CatalogDatabase db=new CatalogDatabase(context.getApplicationContext());
        String stage="legacy_"+Long.toHexString(android.os.SystemClock.elapsedRealtimeNanos());
        try {
            ArrayList<MainActivity.Channel> batch=new ArrayList<>(BATCH_SIZE);
            for(MainActivity.Channel c:snapshot.result.live) {
                batch.add(c);
                if(batch.size()==BATCH_SIZE){if(!db.appendImportBatch("live",profile.id,stage,batch))return false;batch.clear();}
            }
            if(!batch.isEmpty()&&!db.appendImportBatch("live",profile.id,stage,batch))return false;
            batch.clear();
            for(MainActivity.Channel c:snapshot.result.vod)if(c!=null&&"movie".equals(c.kind)) {
                batch.add(c);
                if(batch.size()==BATCH_SIZE){if(!db.appendImportBatch("movie",profile.id,stage,batch))return false;batch.clear();}
            }
            if(!batch.isEmpty()&&!db.appendImportBatch("movie",profile.id,stage,batch))return false;
            batch.clear();
            for(MainActivity.Channel c:snapshot.result.vod)if(c!=null&&"series".equals(c.kind)) {
                batch.add(c);
                if(batch.size()==BATCH_SIZE){if(!db.appendImportBatch("series",profile.id,stage,batch))return false;batch.clear();}
            }
            if(!batch.isEmpty()&&!db.appendImportBatch("series",profile.id,stage,batch))return false;
            HashMap<String,String> mediaBatch=new HashMap<>();
            for(Map.Entry<String,String> entry:snapshot.result.media.entrySet()) {
                mediaBatch.put(entry.getKey(),entry.getValue());
                if(mediaBatch.size()==BATCH_SIZE){if(!db.appendImportMediaBatch(profile.id,stage,mediaBatch))return false;mediaBatch.clear();}
            }
            if(!mediaBatch.isEmpty()&&!db.appendImportMediaBatch(profile.id,stage,mediaBatch))return false;
            return db.finishCatalogImports(profile.id,new String[]{"live","movie","series"},
                    new String[]{stage,stage,stage},new String[]{"xtream","xtream","xtream"},new boolean[]{snapshot.result.liveOk,snapshot.result.movieOk,snapshot.result.seriesOk});
        } catch(RuntimeException error) { return false; }
        finally { db.discardCatalogImport(profile.id,new String[]{"live","movie","series"},new String[]{stage,stage,stage});db.discardImportMedia(profile.id,stage);db.close(); }
    }

    private void publish(String label,int count,String kind) {
        if(progress!=null)progress.update(label,count,kind);
    }

    private void add(String kind, MainActivity.Channel channel, String mediaUrl) throws Exception {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        ArrayList<MainActivity.Channel> batch=batches.get(kind);
        if(batch==null)return;
        int count=kind.equals("live")?outcome.liveCount:kind.equals("movie")?outcome.movieCount:outcome.seriesCount;
        if(count>=Xtream.MAX_ITEMS){outcome.truncated=true;return;}
        batch.add(channel);
        if(mediaUrl!=null&&!mediaUrl.isEmpty()){
            mediaBatch.put(channel.url,mediaUrl);
            if(mediaBatch.size()>=BATCH_SIZE){
                if(!db.appendImportMediaBatch(profile.id,stage,mediaBatch))
                    throw new IllegalStateException("No se pudieron guardar referencias multimedia.");
                mediaBatch.clear();
            }
        }
        if(kind.equals("live"))outcome.liveCount++;
        else if(kind.equals("movie"))outcome.movieCount++;
        else outcome.seriesCount++;
        if(batch.size()>=BATCH_SIZE)flush(kind);
    }

    private void flush(String kind) throws Exception {
        ArrayList<MainActivity.Channel> batch=batches.get(kind);
        if(batch==null||batch.isEmpty())return;
        int size=batch.size();
        if(!db.appendImportBatch(kind,profile.id,stage,batch))
            throw new PrivateHttp.Failure("No se pudo guardar un bloque del catálogo.");
        batch.clear();
        flushMediaIfNeeded();
        committed+=size;currentKind=kind;
        publish("Guardando catálogo · "+kindLabel(kind)+": "+committed,committed,kind);
    }

    private void flushMediaIfNeeded() {
        if(mediaBatch.size()<BATCH_SIZE)return;
        if(!db.appendImportMediaBatch(profile.id,stage,mediaBatch))
            throw new IllegalStateException("No se pudieron guardar referencias multimedia.");
        mediaBatch.clear();
    }

    private void flushAll() throws Exception {
        for(String kind:new String[]{"live","movie","series"})flush(kind);
        if(!mediaBatch.isEmpty()) {
            if(!db.appendImportMediaBatch(profile.id,stage,mediaBatch))
                throw new PrivateHttp.Failure("No se pudieron guardar las referencias multimedia.");
            mediaBatch.clear();
        }
    }

    private String kindLabel(String kind) {
        return "live".equals(kind)?"TV":"movie".equals(kind)?"películas":"series";
    }

    private void readXtream(JSONObject authorized) throws Exception {
        JSONObject info=authorized==null?Xtream.auth(profile):authorized;
        String format=profile.format.equals("ts")?"ts":"m3u8";
        JSONArray allowed=info.optJSONArray("allowed_output_formats");
        if(allowed!=null&&allowed.length()>0) {
            boolean ts=false,hls=false;
            for(int i=0;i<allowed.length();i++){ts|="ts".equals(allowed.optString(i));hls|="m3u8".equals(allowed.optString(i));}
            outcome.allowHls=hls;outcome.allowTs=ts;
            if(format.equals("m3u8")&&!hls&&ts)format="ts";
            if(format.equals("ts")&&!ts&&hls)format="m3u8";
        }
        String tvError="";
        try { readXtreamKind("live","get_live_streams","stream_id","live",format);outcome.liveOk=true; }
        catch(Exception e){outcome.failed++;tvError=Xtream.issue("TV",e);outcome.diagnostic=tvError;if(outcome.liveCount>0)outcome.incomplete=true;}
        if(outcome.liveCount==0&&!Thread.currentThread().isInterrupted()
                &&!tvError.contains("HTTP 401")&&!tvError.contains("HTTP 403")
                &&!tvError.contains("HTTP 429")&&!tvError.contains("Redirección")) {
            try {
                String url=profile.server+"/get.php?username="+PrivateHttp.encode(profile.user)
                        +"&password="+PrivateHttp.encode(profile.password)+"&type=m3u_plus&output="+format;
                readM3u(url);
                outcome.liveOk=outcome.liveCount>0;
                if(outcome.liveOk)outcome.diagnostic+=" TV recuperada mediante M3U Plus.";
            } catch(Exception e){outcome.failed++;outcome.diagnostic+=" | "+Xtream.issue("M3U Plus",e);}
        }
        publish("Consultando películas…",committed,"movie");
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        try{readXtreamKind("vod","get_vod_streams","stream_id","movie",format);outcome.movieOk=true;}
        catch(Exception e){outcome.failed++;outcome.diagnostic+=" | "+Xtream.issue("Películas",e);if(outcome.movieCount>0)outcome.incomplete=true;}
        publish("Consultando series…",committed,"series");
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        try{readXtreamKind("series","get_series","series_id","series",format);outcome.seriesOk=true;}
        catch(Exception e){outcome.failed++;outcome.diagnostic+=" | "+Xtream.issue("Series",e);if(outcome.seriesCount>0)outcome.incomplete=true;}
        if(outcome.liveCount+outcome.movieCount+outcome.seriesCount==0)
            throw new PrivateHttp.Failure("La cuenta respondió, pero no entregó contenido. "+outcome.diagnostic);
        flushAll();
        if(outcome.truncated){outcome.failed++;outcome.diagnostic+=" Se alcanzó el límite de "+Xtream.MAX_ITEMS+" elementos por tipo.";}
    }

    private void readXtreamKind(String categoryType,String action,String idField,String kind,String liveFormat) throws Exception {
        HashMap<String,String> categories=Xtream.categories(profile,categoryType);
        HashSet<String> seen=new HashSet<>();
        currentKind=kind;
        Xtream.rows(profile,action,new HashSet<>(Arrays.asList(idField,"name","title","category_id",
                "container_extension","stream_icon","cover","cover_big")),row->{
            String id=Xtream.value(row,idField,"").replaceFirst("\\.0+$","");
            String name=Xtream.value(row,"name",Xtream.value(row,"title","")).trim();
            if(!Xtream.numericId(id)||name.isEmpty()||!seen.add(id))return;
            int count=kind.equals("live")?outcome.liveCount:kind.equals("movie")?outcome.movieCount:outcome.seriesCount;
            if(count>=Xtream.MAX_ITEMS){outcome.truncated=true;return;}
            String category=categories.get(Xtream.value(row,"category_id",""));
            if(category==null||category.trim().isEmpty())category="General";
            String ext=kind.equals("live")?liveFormat:kind.equals("series")?"list":Xtream.extension(Xtream.value(row,"container_extension",""),"mp4");
            String route=kind.equals("series")?"show":kind;
            String poster=Xtream.value(row,"cover_big",Xtream.value(row,"cover",Xtream.value(row,"stream_icon","")));
            if(poster.length()>2048||!Playlist.network(poster))poster="";
            add(kind,new MainActivity.Channel(name,Xtream.ref(profile,route,id,ext),category,"Otros",
                    kind,"other","Xtream · "+profile.name,"","",poster),null);
        });
        flush(kind);
        if(kind.equals("live"))outcome.liveOk=true;
        if(kind.equals("movie"))outcome.movieOk=true;
        if(kind.equals("series"))outcome.seriesOk=true;
    }

    private void readM3u(String source) throws Exception {
        currentKind="live";
        M3uReader.Sink sink=(name,group,url,hls,logo)->{
            if(!Playlist.media(url))return;
            String path=Uri.parse(url).getPath();path=path==null?"":path.toLowerCase(Locale.ROOT);
            String groupKey=group==null?"":group.toLowerCase(Locale.ROOT);
            boolean series=path.contains("/series/")||groupKey.contains("series")||groupKey.contains("serie")
                    ||groupKey.contains("episod")||groupKey.contains("season")||groupKey.contains("temporada");
            boolean movie=!series&&(path.contains("/movie/")||groupKey.contains("movie")||groupKey.contains("pel")
                    ||groupKey.contains("cine")||groupKey.contains("film")||path.matches(".*\\.(mp4|mkv|webm|mov|avi|m4v)$"));
            String kind=series?"series":movie?"movie":"live";
            String label=name==null||name.trim().isEmpty()?"Señal "+(outcome.liveCount+outcome.movieCount+outcome.seriesCount+1):name.trim();
            String category=group==null||group.trim().isEmpty()?"General":group.trim();
            String ref="xtream://"+profile.id+"/playlist/"+Playlist.token(url)
                    +(hls||path.endsWith(".m3u8")?".m3u8":path.endsWith(".mpd")?".mpd":".media");
            String poster=M3uReader.resolve(source,logo);
            if(poster.length()>2048||!Playlist.network(poster))poster="";
            String classification=((profile.name==null?"":profile.name)+" "+category+" "+label).toLowerCase(Locale.ROOT);
            String country=Playlist.playlistCountry(classification);
            String language=Playlist.playlistLanguage(classification,country,profile.name);
            add(kind,new MainActivity.Channel(label,ref,category,country,kind,language,"M3U · "+profile.name,"","","",poster),url);
        };
        if(source.startsWith("content://")) {
            try(InputStream raw=context.getContentResolver().openInputStream(Uri.parse(source))) {
                if(raw==null)throw new PrivateHttp.Failure("Archivo no disponible");
                M3uReader.read(PrivateHttp.bounded(raw,PrivateHttp.CATALOG_MAX),source,profile.name,100000,sink);
            }
        } else {
            if(!Playlist.network(source))throw new PrivateHttp.Failure("URL inválida");
            try(PrivateHttp.Stream response=PrivateHttp.open(source,PrivateHttp.CATALOG_MAX,"*/*")) {
                M3uReader.read(response.input,response.finalUrl,profile.name,100000,sink);
            }
        }
        flushAll();
        outcome.liveOk=true;outcome.movieOk=true;outcome.seriesOk=true;
        if(outcome.liveCount+outcome.movieCount+outcome.seriesCount==0)
            throw new PrivateHttp.Failure("La lista no contiene señales multimedia compatibles.");
        if(outcome.truncated){outcome.failed++;outcome.diagnostic+=" Se alcanzó el límite de "+Xtream.MAX_ITEMS+" elementos por tipo.";}
    }
}
