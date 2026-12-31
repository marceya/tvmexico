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
    private static final String DB_NAME = "mexicotv_catalog.db";
    private static final int DB_VERSION = 1;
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
                "name TEXT NOT NULL," +
                "url TEXT NOT NULL," +
                "category TEXT NOT NULL DEFAULT ''," +
                "country TEXT NOT NULL DEFAULT ''," +
                "language TEXT NOT NULL DEFAULT ''," +
                "description TEXT NOT NULL DEFAULT ''," +
                "subtitle TEXT NOT NULL DEFAULT ''," +
                "state TEXT NOT NULL DEFAULT ''," +
                "city TEXT NOT NULL DEFAULT ''," +
                "poster TEXT NOT NULL DEFAULT ''," +
                "search_text TEXT NOT NULL DEFAULT ''," +
                "UNIQUE(kind,url))");
        db.execSQL("CREATE INDEX idx_catalog_kind_name ON catalog_items(kind,name COLLATE NOCASE)");
        db.execSQL("CREATE INDEX idx_catalog_kind_category ON catalog_items(kind,category COLLATE NOCASE)");
        db.execSQL("CREATE INDEX idx_catalog_url ON catalog_items(url)");
        db.execSQL("CREATE TABLE catalog_meta (key TEXT PRIMARY KEY,value TEXT NOT NULL)");
        db.execSQL("INSERT INTO catalog_meta(key,value) VALUES('catalog_schema','1')");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Never drop catalog data during an upgrade. Future schema changes must be additive.
        if (oldVersion < 2 && newVersion >= 2) {
            // Reserved for a non-destructive future migration.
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
    synchronized boolean replaceKind(String kind, ArrayList<MainActivity.Channel> items) {
        if (!validKind(kind) || items == null || items.isEmpty()) return false;
        int cap = kind.equals("live") ? MAX_LIVE : MAX_VOD;
        if (items.size() > cap) return false;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("catalog_items", "kind=?", new String[]{kind});
            int inserted = 0;
            for (MainActivity.Channel channel : items) {
                if (channel == null || channel.name == null || channel.name.trim().isEmpty()
                        || channel.url == null || channel.url.trim().isEmpty()) continue;
                ContentValues row = new ContentValues();
                row.put("kind", kind);
                row.put("name", channel.name);
                row.put("url", channel.url);
                row.put("category", channel.category);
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
                    "SELECT COUNT(*) FROM catalog_items WHERE kind=?", new String[]{kind})) {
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

    synchronized ArrayList<MainActivity.Channel> readKind(String kind, int limit) {
        ArrayList<MainActivity.Channel> result = new ArrayList<>();
        if (!validKind(kind) || limit <= 0) return result;
        int cap = Math.min(limit, kind.equals("live") ? MAX_LIVE : MAX_VOD);
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("catalog_items",
                new String[]{"name","url","category","country","kind","language",
                        "description","subtitle","state","city","poster"},
                "kind=?", new String[]{kind}, null, null, "name COLLATE NOCASE", Integer.toString(cap))) {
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

    private boolean validKind(String kind) {
        return "live".equals(kind) || "movie".equals(kind) || "series".equals(kind);
    }
}
