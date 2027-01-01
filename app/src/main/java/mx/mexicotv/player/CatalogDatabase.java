package mx.mexicotv.player;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Locale;

/**
 * Local catalog store. Account credentials and account backups intentionally remain
 * in Xtream's existing encrypted SharedPreferences/backup implementation.
 */
@androidx.media3.common.util.UnstableApi
final class CatalogDatabase extends SQLiteOpenHelper {
    private static final String DB_NAME = "mexicogold_catalog.db";
    private static final int DB_VERSION = 7;
    private static final int MAX_LIVE = 70000;
    private static final int MAX_VOD = 35000;

    CatalogDatabase(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE catalog_items (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "kind TEXT NOT NULL," +
                "scope TEXT NOT NULL DEFAULT ''," +
                "source TEXT NOT NULL DEFAULT ''," +
                "name TEXT NOT NULL," +
                "url TEXT NOT NULL," +
                "category TEXT NOT NULL DEFAULT ''," +
                "category_original TEXT NOT NULL DEFAULT ''," +
                "country TEXT NOT NULL DEFAULT ''," +
                "language TEXT NOT NULL DEFAULT ''," +
                "description TEXT NOT NULL DEFAULT ''," +
                "subtitle TEXT NOT NULL DEFAULT ''," +
                "state TEXT NOT NULL DEFAULT ''," +
                "city TEXT NOT NULL DEFAULT ''," +
                "poster TEXT NOT NULL DEFAULT ''," +
                "search_text TEXT NOT NULL DEFAULT ''," +
                "UNIQUE(kind,scope,source,url))");
        db.execSQL("CREATE INDEX idx_catalog_kind_name ON catalog_items(kind,scope,name COLLATE NOCASE)");
        db.execSQL("CREATE INDEX idx_catalog_kind_category ON catalog_items(kind,scope,category COLLATE NOCASE)");
        db.execSQL("CREATE INDEX idx_catalog_url ON catalog_items(url)");
        db.execSQL("CREATE TABLE app_favorites (identity TEXT PRIMARY KEY, url TEXT NOT NULL DEFAULT '', kind TEXT NOT NULL DEFAULT '')");
        db.execSQL("CREATE INDEX idx_favorites_url ON app_favorites(url)");
        db.execSQL("CREATE TABLE app_settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
        db.execSQL("CREATE TABLE private_media (scope TEXT NOT NULL,ref_url TEXT NOT NULL,media_url TEXT NOT NULL,PRIMARY KEY(scope,ref_url))");
        db.execSQL("CREATE TABLE private_media_staging (scope TEXT NOT NULL,stage TEXT NOT NULL,ref_url TEXT NOT NULL,media_url TEXT NOT NULL,PRIMARY KEY(scope,stage,ref_url))");
        db.execSQL("CREATE TABLE catalog_meta (key TEXT PRIMARY KEY,value TEXT NOT NULL)");
        db.execSQL("INSERT INTO catalog_meta(key,value) VALUES('catalog_schema','4')");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Never drop catalog data during an upgrade. Future schema changes must be additive.
        if (oldVersion < 2 && newVersion >= 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS app_favorites (identity TEXT PRIMARY KEY, url TEXT NOT NULL DEFAULT '', kind TEXT NOT NULL DEFAULT '')");
            db.execSQL("CREATE TABLE IF NOT EXISTS app_settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
        }
        if (oldVersion < 3 && newVersion >= 3) {
            db.execSQL("CREATE TABLE catalog_items_v3 (id INTEGER PRIMARY KEY AUTOINCREMENT,kind TEXT NOT NULL,scope TEXT NOT NULL DEFAULT '',source TEXT NOT NULL DEFAULT '',name TEXT NOT NULL,url TEXT NOT NULL,category TEXT NOT NULL DEFAULT '',country TEXT NOT NULL DEFAULT '',language TEXT NOT NULL DEFAULT '',description TEXT NOT NULL DEFAULT '',subtitle TEXT NOT NULL DEFAULT '',state TEXT NOT NULL DEFAULT '',city TEXT NOT NULL DEFAULT '',poster TEXT NOT NULL DEFAULT '',search_text TEXT NOT NULL DEFAULT '',UNIQUE(kind,scope,source,url))");
            db.execSQL("INSERT INTO catalog_items_v3(id,kind,scope,source,name,url,category,country,language,description,subtitle,state,city,poster,search_text) SELECT id,kind,'','',name,url,category,country,language,description,subtitle,state,city,poster,search_text FROM catalog_items");
            db.execSQL("DROP TABLE catalog_items");
            db.execSQL("ALTER TABLE catalog_items_v3 RENAME TO catalog_items");
            db.execSQL("CREATE INDEX idx_catalog_kind_name ON catalog_items(kind,scope,name COLLATE NOCASE)");
            db.execSQL("CREATE INDEX idx_catalog_kind_category ON catalog_items(kind,scope,category COLLATE NOCASE)");
            db.execSQL("CREATE INDEX idx_catalog_url ON catalog_items(url)");
            db.execSQL("INSERT OR REPLACE INTO catalog_meta(key,value) VALUES('catalog_schema','3')");
        }
        if (oldVersion < 4 && newVersion >= 4) {
            db.execSQL("CREATE TABLE IF NOT EXISTS private_media (scope TEXT NOT NULL,ref_url TEXT NOT NULL,media_url TEXT NOT NULL,PRIMARY KEY(scope,ref_url))");
            db.execSQL("INSERT OR REPLACE INTO catalog_meta(key,value) VALUES('catalog_schema','4')");
        }
        if (oldVersion < 7 && newVersion >= 7) {
            db.execSQL("ALTER TABLE catalog_items ADD COLUMN category_original TEXT NOT NULL DEFAULT ''");
            db.execSQL("UPDATE catalog_items SET category_original=category WHERE category_original=''");
        }
        if (oldVersion < 6 && newVersion >= 6) {
            db.execSQL("CREATE TABLE IF NOT EXISTS private_media_staging (scope TEXT NOT NULL,stage TEXT NOT NULL,ref_url TEXT NOT NULL,media_url TEXT NOT NULL,PRIMARY KEY(scope,stage,ref_url))");
        }
        if (oldVersion < 5 && newVersion >= 5) {
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_favorites_url ON app_favorites(url)");
            db.execSQL("CREATE TABLE IF NOT EXISTS catalog_meta (key TEXT PRIMARY KEY,value TEXT NOT NULL)");
            db.execSQL("INSERT OR REPLACE INTO catalog_meta(key,value) VALUES('catalog_schema','5')");
        }
    }

    static String normalize(String value) {
        String raw = value == null ? "" : value;
        return Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).trim();
    }

    /**
     * Atomically replaces one catalog kind. Empty snapshots are rejected so a
     * failed/partial source refresh cannot erase the last valid local catalog.
     */
    /**
     * Merge a partial in-memory snapshot without deleting rows already persisted.
     * Startup hydration and paged UI data are intentionally incomplete snapshots.
     */
    synchronized boolean mergeKind(String kind, ArrayList<MainActivity.Channel> items) {
        if (!validKind(kind) || items == null || items.isEmpty()) return false;
        int cap = kind.equals("live") || kind.equals("radio") ? MAX_LIVE : MAX_VOD;
        if (items.size() > cap) return false;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            int written = 0;
            for (MainActivity.Channel channel : items) {
                if (channel == null || channel.name == null || channel.name.trim().isEmpty()
                        || channel.url == null || channel.url.trim().isEmpty()) continue;
                ContentValues row = new ContentValues();
                row.put("kind", kind); row.put("scope", ""); row.put("source", "");
                row.put("name", channel.name); row.put("url", channel.url);
                row.put("category_original", channel.category); row.put("category", CatalogTaxonomy.classify(kind, channel.category, channel.name)); row.put("country", channel.country);
                row.put("language", channel.language); row.put("description", channel.description);
                row.put("subtitle", channel.subtitle); row.put("state", channel.state);
                row.put("city", channel.city); row.put("poster", channel.poster);
                row.put("search_text", normalize(channel.name + " " + channel.category + " "
                        + channel.description + " " + channel.state + " " + channel.city
                        + " " + channel.country));
                db.delete("catalog_items", "kind=? AND scope='' AND source='' AND url=?", new String[]{kind, channel.url});
                db.insert("catalog_items", null, row);
                written++;
            }
            if (written == 0) return false;
            ContentValues meta = new ContentValues();
            meta.put("key", "last_merge_" + kind);
            meta.put("value", Long.toString(System.currentTimeMillis()));
            db.insertWithOnConflict("catalog_meta", null, meta, SQLiteDatabase.CONFLICT_REPLACE);
            db.setTransactionSuccessful();
            return true;
        } catch (RuntimeException error) {
            return false;
        } finally {
            db.endTransaction();
        }
    }

    synchronized boolean replaceKind(String kind, ArrayList<MainActivity.Channel> items) {
        if (!validKind(kind) || items == null || items.isEmpty()) return false;
        int cap = kind.equals("live") || kind.equals("radio") ? MAX_LIVE : MAX_VOD;
        if (items.size() > cap) return false;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("catalog_items", "kind=? AND scope='' AND source=''", new String[]{kind});
            int inserted = 0;
            for (MainActivity.Channel channel : items) {
                if (channel == null || channel.name == null || channel.name.trim().isEmpty()
                        || channel.url == null || channel.url.trim().isEmpty()) continue;
                ContentValues row = new ContentValues();
                row.put("kind", kind);
                row.put("name", channel.name);
                row.put("url", channel.url);
                row.put("category_original", channel.category); row.put("category", CatalogTaxonomy.classify(kind, channel.category, channel.name));
                row.put("country", channel.country);
                row.put("language", channel.language);
                row.put("description", channel.description);
                row.put("subtitle", channel.subtitle);
                row.put("state", channel.state);
                row.put("city", channel.city);
                row.put("poster", channel.poster);
                row.put("search_text", normalize(channel.name + " " + channel.category + " "
                        + channel.description + " " + channel.state + " " + channel.city
                        + " " + channel.country));
                db.insertOrThrow("catalog_items", null, row);
                inserted++;
            }
            if (inserted == 0) return false;
            try (Cursor verify = db.rawQuery(
                    "SELECT COUNT(DISTINCT url) FROM catalog_items WHERE kind=? AND scope=''", new String[]{kind})) {
                if (!verify.moveToFirst() || verify.getInt(0) != inserted) return false;
            }
            ContentValues meta = new ContentValues();
            meta.put("key", "last_write_" + kind);
            meta.put("value", Long.toString(System.currentTimeMillis()));
            db.insertWithOnConflict("catalog_meta", null, meta, SQLiteDatabase.CONFLICT_REPLACE);
            db.setTransactionSuccessful();
            return true;
        } catch (RuntimeException error) {
            return false;
        } finally {
            db.endTransaction();
        }
    }

    /** Append a bounded batch into an isolated staging source. Existing live rows are untouched. */
    synchronized boolean appendImportBatch(String kind,String scope,String stagingSource,java.util.List<MainActivity.Channel> items) {
        if(!validKind(kind)||scope==null||stagingSource==null||stagingSource.isEmpty()||items==null||items.isEmpty()||items.size()>250)return false;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            int written=0;
            for(MainActivity.Channel c:items){
                if(c==null||c.name==null||c.name.trim().isEmpty()||c.url==null||c.url.trim().isEmpty())continue;
                ContentValues v=new ContentValues();v.put("kind",kind);v.put("scope",scope);v.put("source",stagingSource);
                v.put("name",c.name);v.put("url",c.url);v.put("category_original",c.category);v.put("category",CatalogTaxonomy.classify(kind,c.category,c.name));v.put("country",c.country);
                v.put("language",c.language);v.put("description",c.description);v.put("subtitle",c.subtitle);
                v.put("state",c.state);v.put("city",c.city);v.put("poster",c.poster);
                v.put("search_text",normalize(c.name+" "+c.category+" "+c.description+" "+c.state+" "+c.city+" "+c.country));
                db.insertWithOnConflict("catalog_items",null,v,SQLiteDatabase.CONFLICT_REPLACE);written++;
            }
            db.setTransactionSuccessful();return written>0;
        }catch(RuntimeException e){return false;}finally{db.endTransaction();}
    }

    /** Atomically swaps all non-empty staged kinds into their permanent source partitions. */
    synchronized boolean finishCatalogImports(String scope,String[] kinds,String[] stagingSources,String[] targetSources) {
        return finishCatalogImports(scope,kinds,stagingSources,targetSources,new boolean[]{false,false,false});
    }

    synchronized boolean finishCatalogImports(String scope,String[] kinds,String[] stagingSources,String[] targetSources,boolean[] replaceEmpty) {
        if(scope==null||kinds==null||stagingSources==null||targetSources==null||replaceEmpty==null||kinds.length==0||kinds.length!=stagingSources.length||kinds.length!=targetSources.length||kinds.length!=replaceEmpty.length)return false;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            int active=0;
            for(int i=0;i<kinds.length;i++){
                String kind=kinds[i],stage=stagingSources[i],target=targetSources[i];
                if(!validKind(kind)||stage==null||stage.isEmpty()||target==null||target.isEmpty())throw new IllegalArgumentException("Importación inválida");
                if(!replaceEmpty[i]){db.delete("catalog_items","kind=? AND scope=? AND source=?",new String[]{kind,scope,stage});continue;}
                int count=0;
                try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM catalog_items WHERE kind=? AND scope=? AND source=?",new String[]{kind,scope,stage})){if(c.moveToFirst())count=c.getInt(0);}
                if(count==0){
                    db.delete("catalog_items","kind=? AND scope=? AND source=?",new String[]{kind,scope,stage});
                    if(replaceEmpty[i]){db.delete("catalog_items","kind=? AND scope=? AND source=?",new String[]{kind,scope,target});active++;}
                    continue;
                }
                db.delete("catalog_items","kind=? AND scope=? AND source=?",new String[]{kind,scope,target});
                db.execSQL("INSERT INTO catalog_items(kind,scope,source,name,url,category,category_original,country,language,description,subtitle,state,city,poster,search_text) SELECT kind,scope,?,name,url,category,category_original,country,language,description,subtitle,state,city,poster,search_text FROM catalog_items WHERE kind=? AND scope=? AND source=?",new Object[]{target,kind,scope,stage});
                int copied=0;
                try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM catalog_items WHERE kind=? AND scope=? AND source=?",new String[]{kind,scope,target})){if(c.moveToFirst())copied=c.getInt(0);}
                if(copied!=count)throw new IllegalStateException("Verificación de importación fallida: "+kind);
                db.delete("catalog_items","kind=? AND scope=? AND source=?",new String[]{kind,scope,stage});active++;
            }
            if(active==0)return false;
            String mediaStage=stagingSources[0];
            try(Cursor mediaCount=db.rawQuery("SELECT COUNT(*) FROM private_media_staging WHERE scope=? AND stage=?",new String[]{scope,mediaStage})) {
                if(mediaCount.moveToFirst()&&mediaCount.getInt(0)>0) {
                    db.delete("private_media","scope=?",new String[]{scope});
                    db.execSQL("INSERT INTO private_media(scope,ref_url,media_url) SELECT scope,ref_url,media_url FROM private_media_staging WHERE scope=? AND stage=?",new Object[]{scope,mediaStage});
                }
            }
            db.delete("private_media_staging","scope=? AND stage=?",new String[]{scope,mediaStage});
            db.setTransactionSuccessful();return true;
        }catch(RuntimeException e){return false;}finally{db.endTransaction();}
    }

    synchronized void discardCatalogImport(String scope,String[] kinds,String[] stagingSources) {
        if(scope==null||kinds==null||stagingSources==null||kinds.length!=stagingSources.length)return;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{for(int i=0;i<kinds.length;i++)if(validKind(kinds[i])&&stagingSources[i]!=null)db.delete("catalog_items","kind=? AND scope=? AND source=?",new String[]{kinds[i],scope,stagingSources[i]});if(stagingSources.length>0&&stagingSources[0]!=null)db.delete("private_media_staging","scope=? AND stage=?",new String[]{scope,stagingSources[0]});db.setTransactionSuccessful();}finally{db.endTransaction();}
    }

    synchronized boolean replaceScopedKind(String kind,String scope,String source,ArrayList<MainActivity.Channel> items) {
        if(!validKind(kind)||scope==null||items==null||items.isEmpty())return false;
        int cap=kind.equals("live")||kind.equals("radio")?MAX_LIVE:MAX_VOD;if(items.size()>cap)return false;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{db.delete("catalog_items","kind=? AND scope=? AND source=?",new String[]{kind,scope,source==null?"":source});int inserted=0;
            for(MainActivity.Channel c:items){if(c==null||c.name==null||c.name.trim().isEmpty()||c.url==null||c.url.trim().isEmpty())continue;
                ContentValues v=new ContentValues();v.put("kind",kind);v.put("scope",scope);v.put("source",source==null?"":source);v.put("name",c.name);v.put("url",c.url);v.put("category_original",c.category);v.put("category",CatalogTaxonomy.classify(kind,c.category,c.name));v.put("country",c.country);v.put("language",c.language);v.put("description",c.description);v.put("subtitle",c.subtitle);v.put("state",c.state);v.put("city",c.city);v.put("poster",c.poster);v.put("search_text",normalize(c.name+" "+c.category+" "+c.description+" "+c.state+" "+c.city+" "+c.country));db.insertOrThrow("catalog_items",null,v);inserted++;}
            if(inserted==0)return false;try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM catalog_items WHERE kind=? AND scope=? AND source=?",new String[]{kind,scope,source==null?"":source})){if(!c.moveToFirst()||c.getInt(0)!=inserted)return false;}
            db.setTransactionSuccessful();return true;
        }catch(RuntimeException e){return false;}finally{db.endTransaction();}
    }

    /** Persist M3U playback references in bounded batches during private catalog imports. */
    synchronized boolean appendImportMediaBatch(String scope,String stage,java.util.Map<String,String> media) {
        if(scope==null||scope.isEmpty()||stage==null||stage.isEmpty()||media==null||media.isEmpty()||media.size()>250)return false;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try {
            int written=0;
            for(java.util.Map.Entry<String,String> e:media.entrySet()) {
                if(e.getKey()==null||e.getValue()==null||e.getKey().isEmpty()||e.getValue().isEmpty())continue;
                ContentValues v=new ContentValues();v.put("scope",scope);v.put("stage",stage);v.put("ref_url",e.getKey());v.put("media_url",e.getValue());
                db.insertWithOnConflict("private_media_staging",null,v,SQLiteDatabase.CONFLICT_REPLACE);written++;
            }
            db.setTransactionSuccessful();return written>0;
        }catch(RuntimeException e){return false;}finally{db.endTransaction();}
    }

    synchronized String readScopedMediaUrl(String scope,String ref) {
        if(scope==null||scope.isEmpty()||ref==null||ref.isEmpty())return null;
        try(Cursor c=getReadableDatabase().rawQuery("SELECT media_url FROM private_media WHERE scope=? AND ref_url=? LIMIT 1",new String[]{scope,ref})){
            return c.moveToFirst()?c.getString(0):null;
        }catch(RuntimeException ignored){return null;}
    }

    synchronized void discardImportMedia(String scope,String stage) {
        if(scope==null||stage==null)return;
        getWritableDatabase().delete("private_media_staging","scope=? AND stage=?",new String[]{scope,stage});
    }

    synchronized void replaceScopedMedia(String scope,java.util.Map<String,String> media) {
        if(scope==null||scope.isEmpty()||media==null||media.isEmpty())return;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{db.delete("private_media","scope=?",new String[]{scope});for(java.util.Map.Entry<String,String> e:media.entrySet()){
            if(e.getKey()==null||e.getValue()==null||e.getKey().isEmpty()||e.getValue().isEmpty())continue;
            ContentValues v=new ContentValues();v.put("scope",scope);v.put("ref_url",e.getKey());v.put("media_url",e.getValue());db.insertWithOnConflict("private_media",null,v,SQLiteDatabase.CONFLICT_REPLACE);
        }db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    synchronized java.util.HashMap<String,String> readScopedMedia(String scope) {
        java.util.HashMap<String,String> out=new java.util.HashMap<>();if(scope==null||scope.isEmpty())return out;
        try(Cursor c=getReadableDatabase().rawQuery("SELECT ref_url,media_url FROM private_media WHERE scope=?",new String[]{scope})){while(c.moveToNext())out.put(c.getString(0),c.getString(1));}catch(RuntimeException ignored){out.clear();}return out;
    }
    synchronized void updateScopedPoster(String kind,String scope,String url,String poster) {
        if(!validKind(kind)||scope==null||url==null||url.isEmpty()||poster==null||poster.isEmpty())return;
        try{ContentValues values=new ContentValues();values.put("poster",poster);getWritableDatabase().update("catalog_items",values,"kind=? AND scope=? AND url=?",new String[]{kind,scope,url});}catch(RuntimeException ignored){}
    }

    synchronized int countAllCatalogItems() {
        try (Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM catalog_items",null)) {
            return c.moveToFirst()?c.getInt(0):0;
        } catch (RuntimeException error) { return 0; }
    }

    synchronized void deleteScopedKind(String kind,String scope,String source) {
        if(!validKind(kind)||scope==null)return;
        getWritableDatabase().delete("catalog_items","kind=? AND scope=? AND source=?",new String[]{kind,scope,source==null?"":source});
    }

    synchronized void deleteScoped(String scope) {
        if(scope==null||scope.isEmpty())return;SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{db.delete("catalog_items","scope=?",new String[]{scope});db.delete("private_media","scope=?",new String[]{scope});db.delete("private_media_staging","scope=?",new String[]{scope});db.setTransactionSuccessful();}finally{db.endTransaction();}
    }

    synchronized ArrayList<MainActivity.Channel> readScopedKind(String kind,String scope,int limit) {
        ArrayList<MainActivity.Channel> out=new ArrayList<>();if(!validKind(kind)||scope==null||limit<=0)return out;
        int cap=Math.min(limit,kind.equals("live")||kind.equals("radio")?MAX_LIVE:MAX_VOD);
        try(Cursor c=getReadableDatabase().rawQuery("SELECT name,url,category,country,kind,language,description,subtitle,state,city,poster FROM catalog_items WHERE kind=? AND scope=? ORDER BY name COLLATE NOCASE LIMIT ?",new String[]{kind,scope,Integer.toString(cap)})){
            while(c.moveToNext())out.add(new MainActivity.Channel(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.getString(7),c.getString(8),c.getString(9),c.getString(10)));
        }catch(RuntimeException ignored){out.clear();}return out;
    }

    synchronized ArrayList<MainActivity.Channel> readKind(String kind, int limit) {
        ArrayList<MainActivity.Channel> result = new ArrayList<>();
        if (!validKind(kind) || limit <= 0) return result;
        int cap = Math.min(limit, kind.equals("live") || kind.equals("radio") ? MAX_LIVE : MAX_VOD);
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("catalog_items",
                new String[]{"name","url","category","country","kind","language",
                        "description","subtitle","state","city","poster"},
                "kind=? AND scope=''", new String[]{kind}, null, null, "name COLLATE NOCASE", Integer.toString(cap))) {
            while (c.moveToNext()) {
                result.add(new MainActivity.Channel(
                        c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                        c.getString(4), c.getString(5), c.getString(6), c.getString(7),
                        c.getString(8), c.getString(9), c.getString(10)));
            }
        } catch (RuntimeException ignored) {
            result.clear();
        }
        return result;
    }

    synchronized int countKind(String kind) {
        if (!validKind(kind)) return 0;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM catalog_items WHERE kind=?", new String[]{kind})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    synchronized boolean integrityCheck() {
        try (Cursor c = getReadableDatabase().rawQuery("PRAGMA quick_check", null)) {
            return c.moveToFirst() && "ok".equalsIgnoreCase(c.getString(0));
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /** SQL-backed filtering and real LIMIT/OFFSET paging. */
    synchronized ArrayList<MainActivity.Channel> queryPage(String kind,String search,String country,String category,String state,String city,boolean favoritesOnly,boolean spanishOnly,boolean otherLanguages,int limit,int offset) {
        return queryScopedPage(kind,"",search,country,category,state,city,favoritesOnly,spanishOnly,otherLanguages,limit,offset);
    }

    synchronized ArrayList<MainActivity.Channel> queryScopedPage(String kind,String scope,String search,
            String country, String category, String state, String city, boolean favoritesOnly,
            boolean spanishOnly, boolean otherLanguages, int limit, int offset) {
        ArrayList<MainActivity.Channel> result = new ArrayList<>();
        if (!validKind(kind) || limit <= 0 || offset < 0) return result;
        StringBuilder where = new StringBuilder("kind=? AND scope=?");
        ArrayList<String> args = new ArrayList<>(); args.add(kind); args.add(scope==null?"":scope);
        if (search != null && !search.trim().isEmpty()) { where.append(" AND search_text LIKE ?"); args.add("%" + normalize(search) + "%"); }
        if (country != null && !country.isEmpty() && !"Todos".equals(country)) { where.append(" AND country=?"); args.add(country); }
        if (category != null && !category.isEmpty() && !"Todos".equals(category)) { where.append(" AND category=? COLLATE NOCASE"); args.add(category); }
        if (state != null && !state.isEmpty() && !"Todos".equals(state)) { where.append(" AND state=? COLLATE NOCASE"); args.add(state); }
        if (city != null && !city.isEmpty() && !"Todos".equals(city)) { where.append(" AND city=? COLLATE NOCASE"); args.add(city); }
        if (spanishOnly) where.append(" AND (language='es' OR language LIKE 'es-%' OR language='sub-es')");
        if (otherLanguages) where.append(" AND NOT (language='es' OR language LIKE 'es-%' OR language='sub-es')");
        if (favoritesOnly) where.append(" AND EXISTS (SELECT 1 FROM app_favorites f WHERE f.url=catalog_items.url)");
        String sql = "SELECT name,url,category,country,kind,language,description,subtitle,state,city,poster FROM catalog_items WHERE " + where + " GROUP BY url ORDER BY name COLLATE NOCASE,id LIMIT ? OFFSET ?";
        args.add(Integer.toString(limit)); args.add(Integer.toString(offset));
        try (Cursor c = getReadableDatabase().rawQuery(sql, args.toArray(new String[0]))) {
            while (c.moveToNext()) result.add(new MainActivity.Channel(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.getString(7),c.getString(8),c.getString(9),c.getString(10)));
        } catch (RuntimeException ignored) { result.clear(); }
        return result;
    }

    synchronized int countQuery(String kind,String search,String country,String category,String state,String city,boolean favoritesOnly,boolean spanishOnly,boolean otherLanguages) {
        return countScopedQuery(kind,"",search,country,category,state,city,favoritesOnly,spanishOnly,otherLanguages);
    }

    synchronized int countScopedQuery(String kind,String scope,String search, String country, String category,
            String state, String city, boolean favoritesOnly, boolean spanishOnly, boolean otherLanguages) {
        if (!validKind(kind)) return 0;
        StringBuilder where = new StringBuilder("kind=? AND scope=?"); ArrayList<String> args = new ArrayList<>(); args.add(kind); args.add(scope==null?"":scope);
        if (search != null && !search.trim().isEmpty()) { where.append(" AND search_text LIKE ?"); args.add("%"+normalize(search)+"%"); }
        if (country != null && !country.isEmpty() && !"Todos".equals(country)) { where.append(" AND country=?"); args.add(country); }
        if (category != null && !category.isEmpty() && !"Todos".equals(category)) { where.append(" AND category=? COLLATE NOCASE"); args.add(category); }
        if (state != null && !state.isEmpty() && !"Todos".equals(state)) { where.append(" AND state=? COLLATE NOCASE"); args.add(state); }
        if (city != null && !city.isEmpty() && !"Todos".equals(city)) { where.append(" AND city=? COLLATE NOCASE"); args.add(city); }
        if (spanishOnly) where.append(" AND (language='es' OR language LIKE 'es-%' OR language='sub-es')");
        if (otherLanguages) where.append(" AND NOT (language='es' OR language LIKE 'es-%' OR language='sub-es')");
        if (favoritesOnly) where.append(" AND EXISTS (SELECT 1 FROM app_favorites f WHERE f.url=catalog_items.url)");
        try (Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(DISTINCT url) FROM catalog_items WHERE "+where,args.toArray(new String[0]))) { return c.moveToFirst()?c.getInt(0):0; }
        catch(RuntimeException ignored){return 0;}
    }

    synchronized java.util.TreeMap<String,Integer> categoryCounts(String kind,String search,String country,String state,String city,boolean favoritesOnly,boolean spanishOnly,boolean otherLanguages) {
        return categoryCountsScoped(kind,"",search,country,state,city,favoritesOnly,spanishOnly,otherLanguages);
    }

    synchronized java.util.TreeMap<String,Integer> categoryCountsScoped(String kind,String scope,String search,String country,
            String state,String city,boolean favoritesOnly,boolean spanishOnly,boolean otherLanguages) {
        java.util.TreeMap<String,Integer> out=new java.util.TreeMap<>((a,b)->{
            int c=java.text.Collator.getInstance(new Locale("es","MX")).compare(a,b);
            return c!=0?c:a.compareToIgnoreCase(b);
        });
        if(!validKind(kind))return out;
        StringBuilder where=new StringBuilder("kind=? AND scope=?");ArrayList<String> args=new ArrayList<>();args.add(kind);args.add(scope==null?"":scope);
        if(search!=null&&!search.trim().isEmpty()){where.append(" AND search_text LIKE ?");args.add("%"+normalize(search)+"%");}
        if(country!=null&&!country.isEmpty()&&!"Todos".equals(country)){where.append(" AND country=?");args.add(country);}
        if(state!=null&&!state.isEmpty()&&!"Todos".equals(state)){where.append(" AND state=? COLLATE NOCASE");args.add(state);}
        if(city!=null&&!city.isEmpty()&&!"Todos".equals(city)){where.append(" AND city=? COLLATE NOCASE");args.add(city);}
        if(spanishOnly)where.append(" AND (language='es' OR language LIKE 'es-%' OR language='sub-es')");
        if(otherLanguages)where.append(" AND NOT (language='es' OR language LIKE 'es-%' OR language='sub-es')");
        if(favoritesOnly)where.append(" AND EXISTS (SELECT 1 FROM app_favorites f WHERE f.url=catalog_items.url)");
        try(Cursor c=getReadableDatabase().rawQuery("SELECT category,COUNT(DISTINCT url) FROM catalog_items WHERE "+where+" GROUP BY category",args.toArray(new String[0]))){
            while(c.moveToNext())out.put(c.getString(0),c.getInt(1));
        }catch(RuntimeException ignored){out.clear();}
        return out;
    }

    synchronized ArrayList<MainActivity.Channel> queryFavoritesPage(String scope,String search,String country,String category,String city,String state,int limit,int offset) {
        ArrayList<MainActivity.Channel> out=new ArrayList<>();if(limit<=0||offset<0)return out;
        StringBuilder where=new StringBuilder("scope IN ('')");if(scope!=null&&!scope.isEmpty()){where.append(" OR scope=?");}
        String scopeClause="("+where+") AND kind IN ('live','movie','series','radio')"+" AND EXISTS(SELECT 1 FROM app_favorites f WHERE f.url=catalog_items.url)";
        ArrayList<String> args=new ArrayList<>();if(scope!=null&&!scope.isEmpty())args.add(scope);
        if(search!=null&&!search.trim().isEmpty()){scopeClause+=" AND search_text LIKE ?";args.add("%"+normalize(search)+"%");}
        if(country!=null&&!country.isEmpty()&&!"Todos".equals(country)){scopeClause+=" AND country=?";args.add(country);}
        if(category!=null&&!category.isEmpty()&&!"Todos".equals(category)){scopeClause+=" AND category=? COLLATE NOCASE";args.add(category);}
        if(city!=null&&!city.isEmpty()&&!"Todos".equals(city)){scopeClause+=" AND city=? COLLATE NOCASE";args.add(city);}
        if(state!=null&&!state.isEmpty()&&!"Todos".equals(state)){scopeClause+=" AND state=? COLLATE NOCASE";args.add(state);}
        args.add(Integer.toString(limit));args.add(Integer.toString(offset));
        try(Cursor c=getReadableDatabase().rawQuery("SELECT name,url,category,country,kind,language,description,subtitle,state,city,poster FROM catalog_items WHERE "+scopeClause+" GROUP BY url ORDER BY name COLLATE NOCASE LIMIT ? OFFSET ?",args.toArray(new String[0]))){
            while(c.moveToNext())out.add(new MainActivity.Channel(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.getString(7),c.getString(8),c.getString(9),c.getString(10)));
        }catch(RuntimeException ignored){out.clear();}return out;
    }
    synchronized int countFavorites(String scope,String search,String country,String category,String city,String state) {
        StringBuilder where=new StringBuilder("scope IN ('')");if(scope!=null&&!scope.isEmpty())where.append(" OR scope=?");
        String clause="("+where+") AND kind IN ('live','movie','series','radio')"+" AND EXISTS(SELECT 1 FROM app_favorites f WHERE f.url=catalog_items.url)";
        ArrayList<String> args=new ArrayList<>();if(scope!=null&&!scope.isEmpty())args.add(scope);
        if(search!=null&&!search.trim().isEmpty()){clause+=" AND search_text LIKE ?";args.add("%"+normalize(search)+"%");}
        if(country!=null&&!country.isEmpty()&&!"Todos".equals(country)){clause+=" AND country=?";args.add(country);}
        if(category!=null&&!category.isEmpty()&&!"Todos".equals(category)){clause+=" AND category=? COLLATE NOCASE";args.add(category);}
        if(city!=null&&!city.isEmpty()&&!"Todos".equals(city)){clause+=" AND city=? COLLATE NOCASE";args.add(city);}
        if(state!=null&&!state.isEmpty()&&!"Todos".equals(state)){clause+=" AND state=? COLLATE NOCASE";args.add(state);}
        try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(DISTINCT url) FROM catalog_items WHERE "+clause,args.toArray(new String[0]))){return c.moveToFirst()?c.getInt(0):0;}catch(RuntimeException ignored){return 0;}
    }

    synchronized java.util.TreeMap<String,Integer> favoriteCategoryCounts(String scope,String search,String country,String city,String state) {
        java.util.TreeMap<String,Integer> out=new java.util.TreeMap<>((a,b)->{int c=java.text.Collator.getInstance(new Locale("es","MX")).compare(a,b);return c!=0?c:a.compareToIgnoreCase(b);});
        StringBuilder where=new StringBuilder("scope IN ('')");if(scope!=null&&!scope.isEmpty())where.append(" OR scope=?");
        String clause="("+where+") AND kind IN ('live','movie','series','radio')"+" AND EXISTS(SELECT 1 FROM app_favorites f WHERE f.url=catalog_items.url)";
        ArrayList<String> args=new ArrayList<>();if(scope!=null&&!scope.isEmpty())args.add(scope);
        if(search!=null&&!search.trim().isEmpty()){clause+=" AND search_text LIKE ?";args.add("%"+normalize(search)+"%");}
        if(country!=null&&!country.isEmpty()&&!"Todos".equals(country)){clause+=" AND country=?";args.add(country);}
        if(city!=null&&!city.isEmpty()&&!"Todos".equals(city)){clause+=" AND city=? COLLATE NOCASE";args.add(city);}
        if(state!=null&&!state.isEmpty()&&!"Todos".equals(state)){clause+=" AND state=? COLLATE NOCASE";args.add(state);}
        try(Cursor c=getReadableDatabase().rawQuery("SELECT category,COUNT(DISTINCT url) FROM catalog_items WHERE "+clause+" GROUP BY category",args.toArray(new String[0]))){while(c.moveToNext())out.put(c.getString(0),c.getInt(1));}catch(RuntimeException ignored){out.clear();}return out;
    }

    synchronized ArrayList<String> distinctValues(String kind,String scope,String column,String country,String category,String state,String city) {
        ArrayList<String> out=new ArrayList<>();if(!validKind(kind)||!("country".equals(column)||"category".equals(column)||"state".equals(column)||"city".equals(column)))return out;
        StringBuilder where=new StringBuilder("kind=? AND scope=?");ArrayList<String> args=new ArrayList<>();args.add(kind);args.add(scope==null?"":scope);
        if(country!=null&&!country.isEmpty()&&!"Todos".equals(country)){where.append(" AND country=? COLLATE NOCASE");args.add(country);}
        if(category!=null&&!category.isEmpty()&&!"Todos".equals(category)){where.append(" AND category=? COLLATE NOCASE");args.add(category);}
        if(state!=null&&!state.isEmpty()&&!"Todos".equals(state)){where.append(" AND state=? COLLATE NOCASE");args.add(state);}
        if(city!=null&&!city.isEmpty()&&!"Todos".equals(city)){where.append(" AND city=? COLLATE NOCASE");args.add(city);}
        try(Cursor c=getReadableDatabase().rawQuery("SELECT DISTINCT "+column+" FROM catalog_items WHERE "+where+" AND "+column+" IS NOT NULL AND TRIM("+column+")<>'' ORDER BY "+column+" COLLATE NOCASE",args.toArray(new String[0]))){while(c.moveToNext())out.add(c.getString(0));}catch(RuntimeException ignored){out.clear();}return out;
    }

    synchronized void setFavorite(String identity, String url, String kind, boolean enabled) {
        if(identity==null||identity.isEmpty())return;
        SQLiteDatabase db=getWritableDatabase();
        if(enabled){ContentValues v=new ContentValues();v.put("identity",identity);v.put("url",url==null?"":url);v.put("kind",kind==null?"":kind);db.insertWithOnConflict("app_favorites",null,v,SQLiteDatabase.CONFLICT_REPLACE);}
        else db.delete("app_favorites","identity=? OR url=?",new String[]{identity,url==null?"":url});
    }
    synchronized void replaceFavoriteKeys(java.util.Collection<String> keys) {
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            db.delete("app_favorites",null,null);
            if(keys!=null)for(String key:keys){if(key==null||key.isEmpty())continue;ContentValues v=new ContentValues();v.put("identity",key);v.put("url",key.startsWith("fav:v1:")?"":key);v.put("kind","");db.insertWithOnConflict("app_favorites",null,v,SQLiteDatabase.CONFLICT_REPLACE);}
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }

    synchronized java.util.HashSet<String> readFavoriteKeys() {
        java.util.HashSet<String> out=new java.util.HashSet<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT identity FROM app_favorites",null)){while(c.moveToNext())out.add(c.getString(0));}catch(RuntimeException ignored){}
        return out;
    }
    synchronized void putSetting(String key,String value) {
        if(key==null||key.isEmpty()||value==null)return;ContentValues v=new ContentValues();v.put("key",key);v.put("value",value);
        getWritableDatabase().insertWithOnConflict("app_settings",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    synchronized java.util.HashMap<String,String> readSettings(String prefix) {
        java.util.HashMap<String,String> out=new java.util.HashMap<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT key,value FROM app_settings WHERE key LIKE ?",new String[]{(prefix==null?"":prefix)+"%"})){while(c.moveToNext())out.put(c.getString(0),c.getString(1));}
        catch(RuntimeException ignored){out.clear();}return out;
    }
    synchronized void removeSetting(String key) {
        if(key==null||key.isEmpty())return;getWritableDatabase().delete("app_settings","key=?",new String[]{key});
    }

    synchronized String getSetting(String key,String fallback) {
        try(Cursor c=getReadableDatabase().rawQuery("SELECT value FROM app_settings WHERE key=?",new String[]{key})){return c.moveToFirst()?c.getString(0):fallback;}catch(RuntimeException ignored){return fallback;}
    }

    private boolean validKind(String kind) {
        return "live".equals(kind) || "movie".equals(kind) || "series".equals(kind) || "radio".equals(kind);
    }
}
