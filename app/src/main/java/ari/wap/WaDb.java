package ari.wap;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.util.Base64;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

// hook-side contact lookup using the SQLite databases WhatsApp already uses
final class WaDb {
  private static final String WA_DB = "/data/data/com.whatsapp/databases/wa.db";
  private static final String MSGSTORE_DB =
    "/data/data/com.whatsapp/databases/msgstore.db";
  private static final String ACCOUNTS = "/data/data/com.whatsapp/accounts";

  private static final class Paths {
    final String wa;
    final String msgstore;

    Paths (String wa, String msgstore) {
      this.wa = wa;
      this.msgstore = msgstore;
    }
  }

  private static final class Contact {
    final String jid;
    final String name;
    final String search;
    final boolean group;
    final boolean business;
    final boolean hasChat;

    Contact (
      String jid,
      String name,
      String search,
      boolean group,
      boolean business,
      boolean hasChat
    ) {
      this.jid = jid;
      this.name = name;
      this.search = search;
      this.group = group;
      this.business = business;
      this.hasChat = hasChat;
    }
  }

  private static List<Contact> cache;
  private static long cachedAt;
  private static String cachedWa;

  private WaDb () {}

  // WhatsApp keeps per-account databases; use the selected one, else the most
  // recently written
  private static Paths paths (String session) {
    if (session != null && !session.isEmpty ()) {
      File dir = new File (ACCOUNTS, session);
      File msg = new File (dir, "databases/msgstore.db");
      if (msg.isFile ()) {
        return new Paths (
          new File (dir, "databases/wa.db").getAbsolutePath (),
          msg.getAbsolutePath ()
        );
      }
    }
    File accounts = new File (ACCOUNTS);
    File[] dirs = accounts.listFiles ();
    File best = null;
    long bestTime = -1;
    if (dirs != null) {
      for (File dir : dirs) {
        if (!dir.isDirectory ())
          continue;
        File msg = new File (dir, "databases/msgstore.db");
        if (!msg.isFile ())
          continue;
        File wal = new File (dir, "databases/msgstore.db-wal");
        long t = Math.max (msg.lastModified (), wal.lastModified ());
        if (t > bestTime) {
          bestTime = t;
          best = dir;
        }
      }
    }
    if (best != null) {
      return new Paths (
        new File (best, "databases/wa.db").getAbsolutePath (),
        new File (best, "databases/msgstore.db").getAbsolutePath ()
      );
    }
    return new Paths (WA_DB, MSGSTORE_DB);
  }

  // available WhatsApp accounts, with the profile name from msgstore.db props
  static String sessions () throws Exception {
    JSONArray out = new JSONArray ();
    File accounts = new File (ACCOUNTS);
    File[] dirs = accounts.listFiles ();
    if (dirs != null) {
      for (File dir : dirs) {
        if (!dir.isDirectory ())
          continue;
        File msg = new File (dir, "databases/msgstore.db");
        if (!msg.isFile ())
          continue;
        out.put (new JSONObject ()
            .put ("session_id", dir.getName ())
            .put ("profile_name", profileName (msg)));
      }
    }
    if (out.length () == 0) {
      out.put (new JSONObject ()
          .put ("session_id", "0")
          .put ("profile_name", profileName (new File (MSGSTORE_DB))));
    }
    return out.toString ();
  }

  private static String profileName (File msgstore) {
    SQLiteDatabase db = null;
    Cursor c = null;
    try {
      db = SQLiteDatabase.openDatabase (
        msgstore.getAbsolutePath (), null, SQLiteDatabase.OPEN_READONLY
      );
      c = db.rawQuery (
        "SELECT value FROM props WHERE key = 'user_push_name' LIMIT 1", null
      );
      if (c.moveToFirst ()) {
        String v = c.getString (0);
        if (v != null) {
          v = v.trim ();
          if (v.length () >= 2 && v.startsWith ("'") && v.endsWith ("'")) {
            v = v.substring (1, v.length () - 1);
          }
          if (!v.isEmpty ())
            return v;
        }
      }
    } catch (Throwable ignored) {
      // fall through
    } finally {
      if (c != null)
        c.close ();
      if (db != null)
        db.close ();
    }
    return "?";
  }

  // the account's own JID, from the serialized Me file in the account dir
  static String selfJid (String session, ClassLoader waLoader) {
    File me = new File (accountDir (session), "files/me");
    if (!me.isFile ())
      return null;
    ObjectInputStream in = null;
    try {
      in = new ObjectInputStream (new FileInputStream (me)) {
        @Override
        protected Class<?> resolveClass (ObjectStreamClass desc)
          throws IOException, ClassNotFoundException {
          if (waLoader != null) {
            try {
              return Class.forName (desc.getName (), false, waLoader);
            } catch (ClassNotFoundException ignored) {
              // fall through to the default loader
            }
          }
          return super.resolveClass (desc);
        }
      };
      Object obj = in.readObject ();
      Field f = obj.getClass ().getDeclaredField ("jabber_id");
      f.setAccessible (true);
      Object v = f.get (obj);
      if (v instanceof String) {
        String jid = ((String) v).trim ();
        if (!jid.isEmpty ()) {
          if (!jid.contains ("@"))
            jid += "@s.whatsapp.net";
          return jid;
        }
      }
    } catch (Throwable ignored) {
      // fall through
    } finally {
      if (in != null) {
        try {
          in.close ();
        } catch (IOException ignored) {
          // ignore
        }
      }
    }
    return null;
  }

  private static File accountDir (String session) {
    Paths p = paths (session);
    File databases = new File (p.msgstore).getParentFile ();
    File account = databases == null ? null : databases.getParentFile ();
    return account == null ? new File ("/data/data/com.whatsapp") : account;
  }

  static String query (
    String prefix, int limit, int cacheMinutes, String session
  ) throws Exception {
    List<Contact> all = all (cacheMinutes, session);
    String p = prefix == null ? "" : prefix.trim ().toLowerCase ();
    JSONArray out = new JSONArray ();
    for (Contact c : all) {
      if (!matches (c.search, p))
        continue;
      out.put (new JSONObject ()
          .put ("name", c.name)
          .put ("jid", c.jid)
          .put ("is_group", c.group)
          .put ("is_business", c.business)
          .put ("has_chat", c.hasChat));
      if (out.length () >= limit)
        break;
    }
    return out.toString ();
  }

  // rich messages for one chat, optionally filtered by comma-separated type
  // names
  static String readMessages (
    String jid, int limit, String session, String types
  ) throws Exception {
    if (limit <= 0)
      limit = 20;
    if (limit > 100)
      limit = 100;
    Set<String> requested = parseTypes (types);
    boolean all = requested.isEmpty ();
    Set<Integer> sqlTypes = sqlTypes (requested);
    boolean wantReactions = all || requested.contains ("reaction");
    // audio and voice_note share message_type values, so fetch a wider window
    // before the exact post-filter
    int fetch = limit;
    if (!all
        && (requested.contains ("audio") ^ requested.contains ("voice_note"))) {
      fetch = Math.min (limit * 4, 400);
    }

    SQLiteDatabase db = null;
    SQLiteDatabase wa = null;
    try {
      Paths p = paths (session);
      db = SQLiteDatabase.openDatabase (
        p.msgstore, null, SQLiteDatabase.OPEN_READONLY
      );
      long chatId = chatId (db, jid);
      if (chatId < 0)
        throw new Exception ("chat not found");
      String chatCol = hasColumn (db, "message", "chat_row_id") ? "chat_row_id"
                     : hasColumn (db, "message", "chat_id")     ? "chat_id"
                                                                : null;
      if (chatCol == null)
        throw new Exception ("message schema mismatch");
      boolean group = isGroup (db, chatId);
      try {
        wa = SQLiteDatabase.openDatabase (
          p.wa, null, SQLiteDatabase.OPEN_READONLY
        );
      } catch (Throwable ignored) {
        wa = null;
      }
      SenderResolver senders = new SenderResolver (db, wa);

      List<JSONObject> out = new ArrayList<> ();
      if (all || !sqlTypes.isEmpty ()) {
        out.addAll (
          readMessageRows (db, senders, chatId, chatCol, fetch, sqlTypes, group)
        );
      }
      if (wantReactions) {
        out.addAll (readReactions (db, senders, chatId, fetch, group));
      }
      if (requested.contains ("unknown")) {
        out.addAll (readUnknownAddOns (db, senders, chatId, fetch, group));
      }

      // merge the two sources into one oldest-first timeline
      Collections.sort (
        out,
        (a,
          b) -> Long.compare (a.optLong ("timestamp"), b.optLong ("timestamp"))
      );
      if (out.size () > limit)
        out = out.subList (out.size () - limit, out.size ());

      JSONArray ordered = new JSONArray ();
      for (JSONObject m : out) {
        if (!all && !requested.contains (m.optString ("type")))
          continue;
        ordered.put (m);
      }
      return ordered.toString ();
    } finally {
      if (wa != null)
        wa.close ();
      if (db != null)
        db.close ();
    }
  }

  // resolves a message key to its media file, for the media bridge method
  static String mediaPath (String jid, String id, String session)
    throws Exception {
    SQLiteDatabase db = null;
    Cursor c = null;
    try {
      Paths p = paths (session);
      db = SQLiteDatabase.openDatabase (
        p.msgstore, null, SQLiteDatabase.OPEN_READONLY
      );
      long chatId = chatId (db, jid);
      if (chatId < 0)
        throw new Exception ("chat not found");
      String chatCol = hasColumn (db, "message", "chat_row_id") ? "chat_row_id"
                     : hasColumn (db, "message", "chat_id")     ? "chat_id"
                                                                : null;
      if (chatCol == null)
        throw new Exception ("message schema mismatch");
      c = db.rawQuery (
        "SELECT mm.file_path, mm.mime_type, mm.file_size, mm.file_length, "
          + "mm.media_name"
          + " FROM message m JOIN message_media mm ON mm.message_row_id = m._id"
          + " WHERE m." + chatCol + " = ? AND m.key_id = ? LIMIT 1",
        new String[] {String.valueOf (chatId), id}
      );
      if (!c.moveToFirst ())
        throw new Exception ("media not found");
      String path = c.getString (0);
      if (path == null || path.isEmpty ())
        throw new Exception ("media not downloaded");
      if (!path.startsWith ("/")) {
        File msg = new File (p.msgstore);
        File files = new File (msg.getParentFile ().getParentFile (), "files");
        File resolved = new File (files, path);
        // some versions store "Media/...", others drop the prefix
        if (!resolved.isFile () && path.startsWith ("Media/")) {
          File alt = new File (files, path.substring ("Media/".length ()));
          if (alt.isFile ())
            resolved = alt;
        }
        path = resolved.getAbsolutePath ();
      }
      long size = c.getLong (2);
      if (size <= 0)
        size = c.getLong (3);
      String mime = c.getString (1);
      if (mime == null || mime.isEmpty ())
        mime = mimeFromName (c.getString (4));
      JSONObject out = new JSONObject ()
                         .put ("path", path)
                         .put ("mime", mime)
                         .put ("size", size)
                         .put ("filename", c.getString (4));
      // small files travel inline so the caller does not need root to read them
      if (size > 0 && size <= 256 * 1024) {
        byte[] bytes = readFile (path);
        if (bytes != null) {
          out.put ("data", Base64.encodeToString (bytes, Base64.NO_WRAP));
        }
      }
      return out.toString ();
    } finally {
      if (c != null)
        c.close ();
      if (db != null)
        db.close ();
    }
  }

  // sends a reaction to one message using WhatsApp's own reaction handler
  static String react (
    String jid, String id, String emoji, String session, ClassLoader cl
  ) throws Exception {
    if (emoji == null || emoji.isEmpty ())
      throw new Exception ("missing emoji");
    SQLiteDatabase db = null;
    Cursor c = null;
    try {
      Paths p = paths (session);
      db = SQLiteDatabase.openDatabase (
        p.msgstore, null, SQLiteDatabase.OPEN_READONLY
      );
      long chatId = chatId (db, jid);
      if (chatId < 0)
        throw new Exception ("chat not found");
      String chatCol = hasColumn (db, "message", "chat_row_id") ? "chat_row_id"
                     : hasColumn (db, "message", "chat_id")     ? "chat_id"
                                                                : null;
      if (chatCol == null)
        throw new Exception ("message schema mismatch");
      c = db.rawQuery (
        "SELECT from_me FROM message WHERE " + chatCol
          + " = ? AND key_id = ? LIMIT 1",
        new String[] {String.valueOf (chatId), id}
      );
      if (!c.moveToFirst ())
        throw new Exception ("message not found");
      boolean fromMe = c.getInt (0) != 0;
      String rawJid = chatJid (db, chatId);
      if (rawJid == null)
        throw new Exception ("chat jid not found");
      sendReaction (cl, rawJid, id, fromMe, emoji);
      return new JSONObject ()
        .put ("ok", true)
        .put ("id", id)
        .put ("emoji", emoji)
        .toString ();
    } finally {
      if (c != null)
        c.close ();
      if (db != null)
        db.close ();
    }
  }

  // chat JID for a chat row id, used by the incoming-message broadcast
  static String chatJidByRowId (long chatRowId, String session) {
    SQLiteDatabase db = null;
    Cursor c = null;
    try {
      db = SQLiteDatabase.openDatabase (
        paths (session).msgstore, null, SQLiteDatabase.OPEN_READONLY
      );
      c = db.rawQuery (
        "SELECT jid.raw_string FROM chat JOIN jid ON chat.jid_row_id = jid._id"
          + " WHERE chat._id = ? LIMIT 1",
        new String[] {String.valueOf (chatRowId)}
      );
      if (c.moveToFirst ())
        return c.getString (0);
    } catch (Throwable ignored) {
      // no chat
    } finally {
      if (c != null)
        c.close ();
      if (db != null)
        db.close ();
    }
    return null;
  }

  // display name for a JID, used by the incoming-message broadcast
  static String contactNameForJid (String jid, String session) {
    if (jid == null)
      return null;
    SQLiteDatabase wa = null;
    Cursor c = null;
    try {
      wa = SQLiteDatabase.openDatabase (
        paths (session).wa, null, SQLiteDatabase.OPEN_READONLY
      );
      String number = null;
      int at = jid.indexOf ('@');
      if (at > 0) {
        number = jid.substring (0, at);
        int colon = number.indexOf (':');
        if (colon > 0)
          number = number.substring (0, colon);
      }
      String where = "jid = ?";
      List<String> args = new ArrayList<> ();
      args.add (jid);
      if (number != null && !number.isEmpty ()) {
        where += " OR number = ?";
        args.add (number);
      }
      c = wa.rawQuery (
        "SELECT display_name, wa_name FROM wa_contacts WHERE " + where
          + " LIMIT 1",
        args.toArray (new String[0])
      );
      if (c.moveToFirst ()) {
        String name = firstNonEmpty (c.getString (0), c.getString (1));
        if (name != null && !name.isEmpty ())
          return name;
      }
    } catch (Throwable ignored) {
      // fall back to the JID
    } finally {
      if (c != null)
        c.close ();
      if (wa != null)
        wa.close ();
    }
    int at = jid.indexOf ('@');
    return at > 0 ? jid.substring (0, at) : jid;
  }

  // one message by key, for the incoming-message broadcast
  static String readMessageByKey (String jid, String keyId, String session)
    throws Exception {
    String json = readMessages (jid, 10, session, null);
    JSONArray arr = new JSONArray (json);
    for (int i = 0; i < arr.length (); i++) {
      JSONObject o = arr.getJSONObject (i);
      if (keyId.equals (o.optString ("id")))
        return o.toString ();
    }
    return null;
  }

  private static String chatJid (SQLiteDatabase db, long chatId) {
    Cursor c = null;
    try {
      c = db.rawQuery (
        "SELECT jid.raw_string FROM chat JOIN jid ON chat.jid_row_id = jid._id"
          + " WHERE chat._id = ? LIMIT 1",
        new String[] {String.valueOf (chatId)}
      );
      if (c.moveToFirst ())
        return c.getString (0);
    } catch (Throwable ignored) {
      // no jid
    } finally {
      if (c != null)
        c.close ();
    }
    return null;
  }

  // the app's own reaction sender; class names are obfuscated and change
  // between builds, so try the known shapes and fall through to the next one
  private static void sendReaction (
    ClassLoader cl, String rawJid, String id, boolean fromMe, String emoji
  ) throws Exception {
    if (cl == null)
      throw new Exception ("no classloader");
    try {
      sendReactionOld (cl, rawJid, id, fromMe, emoji);
      return;
    } catch (Throwable ignored) {
      // fall through to the newer shape
    }
    sendReactionNew (cl, rawJid, id, fromMe, emoji);
  }

  // 2.26.47.6 shape: X.9VM.A01(MessageKey, emoji)
  private static void sendReactionOld (
    ClassLoader cl, String rawJid, String id, boolean fromMe, String emoji
  ) throws Exception {
    Class<?> d = Class.forName ("X.00D", false, cl);
    Object vm = d.getMethod ("A02", int.class).invoke (null, 0x1454a);
    if (vm == null || !vm.getClass ().getName ().equals ("X.9VM")) {
      throw new Exception ("old reaction sender unavailable");
    }
    Class<?> jidCls = Class.forName ("X.0C7", false, cl);
    Object jid = Class.forName ("X.0CJ", false, cl)
                   .getMethod ("A01", String.class)
                   .invoke (null, rawJid);
    if (jid == null)
      throw new Exception ("bad jid");
    Class<?> keyCls = Class.forName ("X.1UQ", false, cl);
    Object key = keyCls.getConstructor (jidCls, String.class, boolean.class)
                   .newInstance (jid, id, fromMe);
    Class<?> vmCls = Class.forName ("X.9VM", false, cl);
    vmCls.getMethod ("A01", keyCls, String.class).invoke (vm, key, emoji);
  }

  // 2.26.47.10 shape: X.GmD.A02(FMessage, emoji, boolean)
  private static void sendReactionNew (
    ClassLoader cl, String rawJid, String id, boolean fromMe, String emoji
  ) throws Exception {
    Class<?> locator = Class.forName ("X.04a", false, cl);
    Object u = locator.getMethod ("A00", int.class).invoke (null, 0x147b9);
    Class<?> u04 = Class.forName ("X.04U", false, cl);
    Object gm = u04.getMethod ("A04", u04).invoke (null, u);
    if (gm == null)
      throw new Exception ("reaction sender unavailable");
    Class<?> jidCls = Class.forName ("X.0CG", false, cl);
    Object jid = Class.forName ("X.0CO", false, cl)
                   .getMethod ("A01", String.class)
                   .invoke (null, rawJid);
    if (jid == null)
      throw new Exception ("bad jid");
    Class<?> keyCls = Class.forName ("X.1Ye", false, cl);
    Object key = keyCls.getConstructor (jidCls, String.class, boolean.class)
                   .newInstance (jid, id, fromMe);
    Class<?> msgCls = Class.forName ("X.17l", false, cl);
    Object msg = msgCls.getConstructor (keyCls, int.class, long.class)
                   .newInstance (key, 0, System.currentTimeMillis ());
    Class<?> baseCls = Class.forName ("X.17h", false, cl);
    baseCls.getField ("A0Y").setBoolean (msg, fromMe);
    baseCls.getField ("A0h").set (msg, jid);
    Class<?> gmCls = Class.forName ("X.GmD", false, cl);
    gmCls.getMethod ("A02", baseCls, String.class, boolean.class)
      .invoke (gm, msg, emoji, false);
  }

  // sends media through the app's own send path, without opening the composer
  static String sendMediaDirect (
    String jid,
    String attachment,
    String mime,
    String caption,
    String replyTo,
    boolean viewOnce,
    String session,
    ClassLoader cl
  ) throws Exception {
    if (cl == null)
      throw new Exception ("no classloader");
    Class<?> d = Class.forName ("X.00D", false, cl);
    Object provider = d.getMethod ("A00", int.class).invoke (null, 0x18092);
    Object blo = provider.getClass ().getMethod ("get").invoke (provider);
    if (blo == null)
      throw new Exception ("media sender unavailable");
    Class<?> uriCls = Class.forName ("android.net.Uri", false, cl);
    Object uri =
      uriCls.getMethod ("parse", String.class).invoke (null, attachment);
    Object jidObj = Class.forName ("X.0CO", false, cl)
                      .getMethod ("A01", String.class)
                      .invoke (null, jid);
    if (jidObj == null)
      throw new Exception ("bad jid");
    Object quoted = null;
    if (replyTo != null && !replyTo.isEmpty ()) {
      quoted = loadQuoted (cl, jid, replyTo, session);
    }
    List<Object> recipients = new ArrayList<> ();
    recipients.add (jidObj);
    if (mime != null && mime.startsWith ("image/")) {
      sendMediaImage (cl, uri, jidObj, caption, quoted, viewOnce, recipients);
      return new JSONObject ().put ("ok", true).toString ();
    }
    Class<?> bloCls = Class.forName ("X.Blo", false, cl);
    for (Method m : bloCls.getDeclaredMethods ()) {
      if (!m.getName ().equals ("A00"))
        continue;
      Class<?>[] p = m.getParameterTypes ();
      if (p.length != 19)
        continue;
      Object[] args = new Object[19];
      args[0] = uri;
      args[3] = quoted;
      args[12] = caption;
      args[13] = recipients;
      args[14] = new ArrayList<> ();
      args[16] = 1;
      args[17] = viewOnce;
      args[18] = false;
      m.setAccessible (true);
      invoke (m, blo, args);
      return new JSONObject ().put ("ok", true).toString ();
    }
    throw new Exception ("media send method not found");
  }

  // image sender: X.AjG.A02(uri, ..., C0J, A0A, ..., caption, recipients, ...)
  private static void sendMediaImage (
    ClassLoader cl,
    Object uri,
    Object jidObj,
    String caption,
    Object quoted,
    boolean viewOnce,
    List<Object> recipients
  ) throws Exception {
    Class<?> locator = Class.forName ("X.04a", false, cl);
    Object u = locator.getMethod ("A00", int.class).invoke (null, 0x18091);
    Class<?> u04 = Class.forName ("X.04U", false, cl);
    Object ajg = u04.getMethod ("A04", u04).invoke (null, u);
    if (ajg == null)
      throw new Exception ("image sender unavailable");
    Class<?> g38 = Class.forName ("X.G38", false, cl);
    Object quality = g38.getField ("A02").get (null);
    Class<?> a0aCls = Class.forName ("X.A0A", false, cl);
    Object a0a = a0aCls
                   .getConstructor (
                     g38,
                     Integer.class,
                     String.class,
                     String.class,
                     String.class,
                     boolean.class
                   )
                   .newInstance (quality, null, null, null, null, false);
    // the caption travels in args[10]; the URI query parameter is used for
    // mentions
    if (caption != null && !caption.isEmpty ()) {
      Class<?> uriCls = Class.forName ("android.net.Uri", false, cl);
      Object builder = uriCls.getMethod ("buildUpon").invoke (uri);
      Class<?> builderCls = builder.getClass ();
      builder =
        builderCls
          .getMethod ("appendQueryParameter", String.class, String.class)
          .invoke (builder, "caption", caption);
      uri = builderCls.getMethod ("build").invoke (builder);
    }
    Class<?> c0jCls = Class.forName ("X.C0J", false, cl);
    // C0J.A08 (the third boolean) selects message_type 42 (view-once image)
    Object c0j =
      c0jCls
        .getConstructor (
          Class.forName ("X.17h", false, cl),
          Class.forName ("X.Cvd", false, cl),
          Class.forName ("X.BpH", false, cl),
          Long.class,
          int.class,
          boolean.class,
          boolean.class,
          boolean.class,
          boolean.class,
          boolean.class
        )
        .newInstance (
          quoted, null, null, null, 0, false, false, viewOnce, false, false
        );
    Class<?> ajgCls = Class.forName ("X.AjG", false, cl);
    for (Method m : ajgCls.getDeclaredMethods ()) {
      if (!m.getName ().equals ("A02"))
        continue;
      Class<?>[] p = m.getParameterTypes ();
      if (p.length != 19)
        continue;
      Object[] args = new Object[19];
      args[0] = uri;
      args[3] = c0j;
      args[4] = a0a;
      args[10] = caption;
      args[11] = recipients;
      args[12] = new ArrayList<> ();
      args[14] = 0x33;
      args[15] = 1;
      args[16] = viewOnce;
      args[17] = false;
      args[18] = false;
      m.setAccessible (true);
      invoke (m, ajg, args);
      return;
    }
    throw new Exception ("image send method not found");
  }

  // unwraps InvocationTargetException so the bridge reports the app's real
  // error
  private static Object invoke (Method m, Object target, Object... args)
    throws Exception {
    try {
      return m.invoke (target, args);
    } catch (java.lang.reflect.InvocationTargetException e) {
      Throwable cause = e.getCause ();
      if (cause instanceof Exception)
        throw (Exception) cause;
      if (cause instanceof Error)
        throw (Error) cause;
      throw e;
    }
  }

  // sends a quoted text through the app's own text sender, without opening the
  // UI
  static String sendTextDirect (
    String jid, String text, String replyTo, String session, ClassLoader cl
  ) throws Exception {
    if (cl == null)
      throw new Exception ("no classloader");
    Object app = Class.forName ("android.app.ActivityThread")
                   .getMethod ("currentApplication")
                   .invoke (null);
    Class<?> componentCls = Class.forName ("X.05k", false, cl);
    Object component = Class.forName ("X.05l", false, cl)
                         .getMethod ("get", android.content.Context.class)
                         .invoke (null, app);
    Class<?> fl = Class.forName ("X.8fl", false, cl);
    Object sender = fl.getMethod ("A00", int.class, componentCls, Object.class)
                      .invoke (null, 0x1471f, component, null);
    if (sender == null)
      throw new Exception ("text sender unavailable");
    Object quoted = null;
    if (replyTo != null && !replyTo.isEmpty ()) {
      quoted = loadQuoted (cl, jid, replyTo, session);
    }
    Object jidObj = Class.forName ("X.0CO", false, cl)
                      .getMethod ("A01", String.class)
                      .invoke (null, jid);
    if (jidObj == null)
      throw new Exception ("bad jid");
    Object ctx =
      Class.forName ("X.9x9", false, cl).getConstructor ().newInstance ();
    List<Object> recipients = new ArrayList<> ();
    recipients.add (jidObj);
    Class<?> senderCls = Class.forName ("X.8og", false, cl);
    for (Method m : senderCls.getDeclaredMethods ()) {
      if (!m.getName ().equals ("A01"))
        continue;
      Class<?>[] p = m.getParameterTypes ();
      if (p.length != 24)
        continue;
      Object[] args = new Object[24];
      args[0] = ctx;
      args[1] = quoted;
      args[9] = sender;
      args[15] = text;
      args[16] = recipients;
      args[18] = 0;
      args[19] = 0;
      args[20] = false;
      args[21] = false;
      args[22] = false;
      args[23] = false;
      m.setAccessible (true);
      invoke (m, null, args);
      return new JSONObject ().put ("ok", true).toString ();
    }
    throw new Exception ("text send method not found");
  }

  // loads the original message by key so the quote carries its text and
  // metadata
  private static Object loadQuoted (
    ClassLoader cl, String jid, String keyId, String session
  ) throws Exception {
    long rowId = messageRowId (jid, keyId, session);
    if (rowId > 0) {
      try {
        Object app = Class.forName ("android.app.ActivityThread")
                       .getMethod ("currentApplication")
                       .invoke (null);
        Class<?> componentCls = Class.forName ("X.05k", false, cl);
        Object component = Class.forName ("X.05l", false, cl)
                             .getMethod ("get", android.content.Context.class)
                             .invoke (null, app);
        Class<?> fl = Class.forName ("X.8fl", false, cl);
        Object loader =
          fl.getMethod ("A00", int.class, componentCls, Object.class)
            .invoke (null, 0x146e3, component, null);
        if (loader != null) {
          Object msg = loader.getClass ()
                         .getMethod ("A00", long.class)
                         .invoke (loader, rowId);
          if (msg != null)
            return msg;
        }
      } catch (Throwable ignored) {
        // fall back to the minimal quoted message
      }
    }
    return buildQuoted (cl, jid, keyId, session);
  }

  // row id for a message key, used by the quote paths
  static long messageRowId (String jid, String keyId, String session) {
    SQLiteDatabase db = null;
    Cursor c = null;
    try {
      Paths p = paths (session);
      db = SQLiteDatabase.openDatabase (
        p.msgstore, null, SQLiteDatabase.OPEN_READONLY
      );
      long chatId = chatId (db, jid);
      if (chatId < 0)
        return -1;
      String chatCol = hasColumn (db, "message", "chat_row_id") ? "chat_row_id"
                     : hasColumn (db, "message", "chat_id")     ? "chat_id"
                                                                : null;
      if (chatCol == null)
        return -1;
      c = db.rawQuery (
        "SELECT _id FROM message WHERE " + chatCol
          + " = ? AND key_id = ? LIMIT 1",
        new String[] {String.valueOf (chatId), keyId}
      );
      if (c.moveToFirst ())
        return c.getLong (0);
    } catch (Throwable ignored) {
      // no row
    } finally {
      if (c != null)
        c.close ();
      if (db != null)
        db.close ();
    }
    return -1;
  }

  // builds the quoted FMessage used by the media sender
  private static Object buildQuoted (
    ClassLoader cl, String rawJid, String keyId, String session
  ) throws Exception {
    long rowId = messageRowId (rawJid, keyId, session);
    boolean fromMe = false;
    int type = 0;
    long timestamp = System.currentTimeMillis ();
    String text = null;
    if (rowId > 0) {
      SQLiteDatabase db = null;
      Cursor c = null;
      try {
        Paths p = paths (session);
        db = SQLiteDatabase.openDatabase (
          p.msgstore, null, SQLiteDatabase.OPEN_READONLY
        );
        c = db.rawQuery (
          "SELECT from_me, message_type, timestamp, text_data"
            + " FROM message WHERE _id = ? LIMIT 1",
          new String[] {String.valueOf (rowId)}
        );
        if (c.moveToFirst ()) {
          fromMe = c.getInt (0) != 0;
          type = c.getInt (1);
          timestamp = c.getLong (2);
          text = c.getString (3);
        }
      } catch (Throwable ignored) {
        // use defaults
      } finally {
        if (c != null)
          c.close ();
        if (db != null)
          db.close ();
      }
    }
    Class<?> jidCls = Class.forName ("X.0CG", false, cl);
    Object jid = Class.forName ("X.0CO", false, cl)
                   .getMethod ("A01", String.class)
                   .invoke (null, rawJid);
    if (jid == null)
      return null;
    Class<?> keyCls = Class.forName ("X.1Ye", false, cl);
    Object key = keyCls.getConstructor (jidCls, String.class, boolean.class)
                   .newInstance (jid, keyId, fromMe);
    Class<?> msgCls = Class.forName ("X.17l", false, cl);
    Object msg = msgCls.getConstructor (keyCls, int.class, long.class)
                   .newInstance (key, type, timestamp);
    Class<?> baseCls = Class.forName ("X.17h", false, cl);
    baseCls.getField ("A0Y").setBoolean (msg, fromMe);
    baseCls.getField ("A0h").set (msg, jid);
    baseCls.getField ("A05").setInt (msg, type);
    baseCls.getField ("A0F").setLong (msg, timestamp);
    if (rowId > 0)
      baseCls.getField ("A0k").setLong (msg, rowId);
    if (text != null && !text.isEmpty ()) {
      baseCls.getMethod ("A0g", String.class).invoke (msg, text);
    }
    return msg;
  }

  private static byte[] readFile (String path) {
    FileInputStream in = null;
    try {
      File f = new File (path);
      if (!f.isFile () || f.length () > 256 * 1024)
        return null;
      in = new FileInputStream (f);
      byte[] buf = new byte[(int) f.length ()];
      int off = 0;
      while (off < buf.length) {
        int n = in.read (buf, off, buf.length - off);
        if (n < 0)
          break;
        off += n;
      }
      return off == buf.length ? buf : null;
    } catch (Throwable ignored) {
      return null;
    } finally {
      if (in != null)
        try {
          in.close ();
        } catch (Throwable ignored) {}
    }
  }

  private static Set<String> parseTypes (String types) {
    Set<String> out = new HashSet<> ();
    if (types == null)
      return out;
    for (String part : types.split (",")) {
      String t = part.trim ().toLowerCase ();
      if (!t.isEmpty ())
        out.add (t);
    }
    return out;
  }

  // message_type values that can satisfy a requested type name
  private static Set<Integer> sqlTypes (Set<String> requested) {
    Set<Integer> out = new HashSet<> ();
    for (String t : requested) {
      switch (t) {
        case "text":
          out.add (0);
          break;
        case "image":
          out.add (1);
          out.add (42);
          break;
        case "video":
          out.add (3);
          out.add (13);
          out.add (43);
          break;
        case "voice_note":
        case "audio":
          out.add (2);
          out.add (82);
          break;
        case "document":
          out.add (9);
          break;
        case "sticker":
          out.add (20);
          break;
        case "location":
          out.add (5);
          break;
        case "contact":
          out.add (4);
          break;
        case "poll":
          out.add (66);
          break;
        case "deleted":
          out.add (15);
          out.add (64);
          break;
        case "system":
          out.add (7);
          break;
        case "call":
          out.add (90);
          break;
        case "unknown":
          out.add (12);
          out.add (99);
          out.add (116);
          break;
        default:
          break;
      }
    }
    return out;
  }

  private static boolean isGroup (SQLiteDatabase db, long chatId) {
    Cursor c = null;
    try {
      c = db.rawQuery (
        "SELECT jid.server FROM chat JOIN jid ON chat.jid_row_id = jid._id"
          + " WHERE chat._id = ? LIMIT 1",
        new String[] {String.valueOf (chatId)}
      );
      if (c.moveToFirst ())
        return "g.us".equals (c.getString (0));
    } catch (Throwable ignored) {
      // assume a 1:1 chat
    } finally {
      if (c != null)
        c.close ();
    }
    return false;
  }

  private static List<JSONObject> readMessageRows (
    SQLiteDatabase db,
    SenderResolver senders,
    long chatId,
    String chatCol,
    int limit,
    Set<Integer> sqlTypes,
    boolean group
  ) {
    List<JSONObject> out = new ArrayList<> ();
    boolean media = hasTable (db, "message_media");
    boolean quoted = hasTable (db, "message_quoted");
    boolean location = hasTable (db, "message_location");
    boolean vcard = hasTable (db, "message_vcard");
    boolean poll = hasTable (db, "message_poll");
    boolean revoked = hasTable (db, "message_revoked");
    boolean system = hasTable (db, "message_system");
    boolean forwarded = hasTable (db, "message_forwarded");
    boolean edit = hasTable (db, "message_edit_info");
    boolean viewOnce = hasTable (db, "message_view_once_media");

    StringBuilder sql = new StringBuilder ();
    sql.append (
      "SELECT m._id, m.from_me, m.key_id, m.sender_jid_row_id, m.timestamp,"
      + " m.message_type, m.text_data, j.raw_string AS sender_jid"
    );
    if (media)
      sql.append (
        ", mm.message_row_id AS media_row, mm.mime_type, mm.file_size,"
        + " mm.file_length, mm.media_duration, mm.width, mm.height, "
        + "mm.media_name,"
        + " mm.media_caption"
      );
    if (quoted)
      sql.append (
        ", q.key_id AS q_key, q.from_me AS q_from_me,"
        + " q.message_type AS q_type, q.text_data AS q_text"
      );
    if (location)
      sql.append (", loc.latitude, loc.longitude, loc.place_name");
    if (vcard)
      sql.append (", vc.vcard");
    if (poll)
      sql.append (", p.message_row_id AS poll_row");
    if (revoked)
      sql.append (", r.message_row_id AS revoked_row");
    if (system)
      sql.append (", s.message_row_id AS system_row, s.action_type");
    if (forwarded)
      sql.append (", f.message_row_id AS forwarded_row");
    if (edit)
      sql.append (", e.message_row_id AS edited_row");
    if (viewOnce)
      sql.append (", vo.message_row_id AS view_once_row");
    sql.append (
      " FROM message m LEFT JOIN jid j ON j._id = m.sender_jid_row_id"
    );
    if (media)
      sql.append (" LEFT JOIN message_media mm ON mm.message_row_id = m._id");
    if (quoted)
      sql.append (" LEFT JOIN message_quoted q ON q.message_row_id = m._id");
    if (location)
      sql.append (
        " LEFT JOIN message_location loc ON loc.message_row_id = m._id"
      );
    if (vcard)
      sql.append (" LEFT JOIN message_vcard vc ON vc.message_row_id = m._id");
    if (poll)
      sql.append (" LEFT JOIN message_poll p ON p.message_row_id = m._id");
    if (revoked)
      sql.append (" LEFT JOIN message_revoked r ON r.message_row_id = m._id");
    if (system)
      sql.append (" LEFT JOIN message_system s ON s.message_row_id = m._id");
    if (forwarded)
      sql.append (" LEFT JOIN message_forwarded f ON f.message_row_id = m._id");
    if (edit)
      sql.append (" LEFT JOIN message_edit_info e ON e.message_row_id = m._id");
    if (viewOnce)
      sql.append (
        " LEFT JOIN message_view_once_media vo ON vo.message_row_id = m._id"
      );
    sql.append (" WHERE m.").append (chatCol).append (" = ?");

    List<String> args = new ArrayList<> ();
    args.add (String.valueOf (chatId));
    if (!sqlTypes.isEmpty ()) {
      sql.append (" AND m.message_type IN (");
      int i = 0;
      for (Integer t : sqlTypes) {
        if (i++ > 0)
          sql.append (',');
        sql.append ('?');
        args.add (String.valueOf (t));
      }
      sql.append (')');
    }
    sql.append (" ORDER BY m.timestamp DESC LIMIT ?");
    args.add (String.valueOf (limit));

    Cursor c = null;
    try {
      c = db.rawQuery (sql.toString (), args.toArray (new String[0]));
      while (c.moveToNext ()) {
        out.add (messageJson (c, senders, group));
      }
    } catch (Throwable ignored) {
      // schema mismatch; return what we have
    } finally {
      if (c != null)
        c.close ();
    }
    return out;
  }

  private static JSONObject messageJson (
    Cursor c, SenderResolver senders, boolean group
  ) throws Exception {
    String key = col (c, "key_id");
    int messageType = intCol (c, "message_type");
    String text = col (c, "text_data");
    String mime = col (c, "mime_type");
    String mediaName = col (c, "media_name");
    String mediaCaption = col (c, "media_caption");
    if (mime == null || mime.isEmpty ())
      mime = mimeFromName (mediaName);
    String type = typeName (messageType, mime, mediaName);

    JSONObject o = new JSONObject ();
    o.put ("id", key == null ? "" : key);
    o.put ("timestamp", longCol (c, "timestamp"));
    o.put ("from_me", intCol (c, "from_me") != 0);
    if (group) {
      String senderJid = col (c, "sender_jid");
      if (senderJid != null && !senderJid.isEmpty ()) {
        o.put (
          "sender",
          new JSONObject ()
            .put ("jid", senderJid)
            .put ("name", senders.name (senderJid))
        );
      }
    }
    o.put ("type", type);

    if (!"deleted".equals (type)) {
      if (text == null || text.isEmpty ())
        text = mediaCaption;
      if ((text == null || text.isEmpty ()) && "contact".equals (type)) {
        text = vcardName (col (c, "vcard"));
      }
      if (text != null && !text.isEmpty ())
        o.put ("text", text);
    }

    int mediaRow = c.getColumnIndex ("media_row");
    boolean hasMedia = mediaRow >= 0 && !c.isNull (mediaRow);
    if (hasMedia && !"deleted".equals (type)) {
      JSONObject m = new JSONObject ();
      m.put ("id", key == null ? "" : key);
      m.put (
        "mime",
        mime == null || mime.isEmpty () ? "application/octet-stream" : mime
      );
      long size = longCol (c, "file_size");
      if (size <= 0)
        size = longCol (c, "file_length");
      if (size > 0)
        m.put ("size", size);
      long duration = longCol (c, "media_duration");
      if (duration > 0)
        m.put ("duration_s", duration);
      long width = longCol (c, "width");
      if (width > 0)
        m.put ("width", width);
      long height = longCol (c, "height");
      if (height > 0)
        m.put ("height", height);
      if (mediaName != null && !mediaName.isEmpty ())
        m.put ("filename", mediaName);
      if (hasRow (c, "view_once_row"))
        m.put ("view_once", true);
      o.put ("media", m);
    }

    if ("location".equals (type)) {
      JSONObject loc = new JSONObject ();
      loc.put ("lat", doubleCol (c, "latitude"));
      loc.put ("lon", doubleCol (c, "longitude"));
      String place = col (c, "place_name");
      if (place == null || place.isEmpty ())
        place = col (c, "place_address");
      if (place != null && !place.isEmpty ())
        loc.put ("name", place);
      o.put ("location", loc);
    }

    String qKey = col (c, "q_key");
    if (qKey != null && !qKey.isEmpty ()) {
      JSONObject q = new JSONObject ();
      q.put ("id", qKey);
      q.put ("from_me", intCol (c, "q_from_me") != 0);
      q.put ("type", typeName (intCol (c, "q_type"), null, null));
      String qText = col (c, "q_text");
      if (qText != null && !qText.isEmpty ())
        q.put ("text", qText);
      o.put ("reply_to", q);
    }

    if (hasRow (c, "forwarded_row"))
      o.put ("forwarded", true);
    if (hasRow (c, "edited_row"))
      o.put ("edited", true);
    return o;
  }

  private static List<JSONObject> readReactions (
    SQLiteDatabase db,
    SenderResolver senders,
    long chatId,
    int limit,
    boolean group
  ) {
    List<JSONObject> out = new ArrayList<> ();
    if (!hasTable (db, "message_add_on")
        || !hasTable (db, "message_add_on_reaction")) {
      return out;
    }
    Cursor c = null;
    try {
      c = db.rawQuery (
        "SELECT a._id, a.from_me, a.key_id, a.timestamp,"
          + " j.raw_string AS sender_jid, r.reaction, pm.key_id AS target_key"
          + " FROM message_add_on a"
          + " LEFT JOIN jid j ON j._id = a.sender_jid_row_id"
          + " LEFT JOIN message_add_on_reaction r ON r.message_add_on_row_id = "
          + "a._id"
          + " LEFT JOIN message pm ON pm._id = a.parent_message_row_id"
          + " WHERE a.chat_row_id = ? AND a.message_add_on_type = 56"
          + " ORDER BY a.timestamp DESC LIMIT ?",
        new String[] {String.valueOf (chatId), String.valueOf (limit)}
      );
      while (c.moveToNext ()) {
        String key = col (c, "key_id");
        if (key == null || key.isEmpty ())
          key = String.valueOf (longCol (c, "_id"));
        JSONObject o = new JSONObject ();
        o.put ("id", key);
        o.put ("timestamp", longCol (c, "timestamp"));
        o.put ("from_me", intCol (c, "from_me") != 0);
        if (group) {
          String senderJid = col (c, "sender_jid");
          if (senderJid != null && !senderJid.isEmpty ()) {
            o.put (
              "sender",
              new JSONObject ()
                .put ("jid", senderJid)
                .put ("name", senders.name (senderJid))
            );
          }
        }
        o.put ("type", "reaction");
        JSONObject r = new JSONObject ();
        String emoji = col (c, "reaction");
        if (emoji != null)
          r.put ("emoji", emoji);
        String target = col (c, "target_key");
        if (target != null && !target.isEmpty ())
          r.put ("target_id", target);
        o.put ("reaction", r);
        out.add (o);
      }
    } catch (Throwable ignored) {
      // no reactions
    } finally {
      if (c != null)
        c.close ();
    }
    return out;
  }

  // poll votes, event responses and pins are add-ons, surfaced only for
  // types=unknown
  private static List<JSONObject> readUnknownAddOns (
    SQLiteDatabase db,
    SenderResolver senders,
    long chatId,
    int limit,
    boolean group
  ) {
    List<JSONObject> out = new ArrayList<> ();
    if (!hasTable (db, "message_add_on"))
      return out;
    Cursor c = null;
    try {
      c = db.rawQuery (
        "SELECT a._id, a.from_me, a.key_id, a.timestamp, j.raw_string AS "
          + "sender_jid"
          + " FROM message_add_on a"
          + " LEFT JOIN jid j ON j._id = a.sender_jid_row_id"
          + " WHERE a.chat_row_id = ? AND a.message_add_on_type IN (67,74,79)"
          + " ORDER BY a.timestamp DESC LIMIT ?",
        new String[] {String.valueOf (chatId), String.valueOf (limit)}
      );
      while (c.moveToNext ()) {
        String key = col (c, "key_id");
        if (key == null || key.isEmpty ())
          key = String.valueOf (longCol (c, "_id"));
        JSONObject o = new JSONObject ();
        o.put ("id", key);
        o.put ("timestamp", longCol (c, "timestamp"));
        o.put ("from_me", intCol (c, "from_me") != 0);
        if (group) {
          String senderJid = col (c, "sender_jid");
          if (senderJid != null && !senderJid.isEmpty ()) {
            o.put (
              "sender",
              new JSONObject ()
                .put ("jid", senderJid)
                .put ("name", senders.name (senderJid))
            );
          }
        }
        o.put ("type", "unknown");
        out.add (o);
      }
    } catch (Throwable ignored) {
      // no add-ons
    } finally {
      if (c != null)
        c.close ();
    }
    return out;
  }

  private static String typeName (
    int messageType, String mime, String mediaName
  ) {
    switch (messageType) {
      case 0:
        return "text";
      case 1:
        return "image";
      case 2:
        return audioType (mime, mediaName);
      case 3:
        return "video";
      case 4:
        return "contact";
      case 5:
        return "location";
      case 7:
        return "system";
      case 9:
        return "document";
      case 13:
        return "video";
      case 15:
        return "deleted";
      case 20:
        return "sticker";
      case 42:
        return "image";
      case 43:
        return "video";
      case 64:
        return "deleted";
      case 66:
        return "poll";
      case 82:
        return audioType (mime, mediaName);
      case 90:
        return "call";
      default:
        return "unknown";
    }
  }

  private static String audioType (String mime, String mediaName) {
    if (mediaName != null && mediaName.startsWith ("PTT-"))
      return "voice_note";
    if (mime != null && mime.startsWith ("audio/ogg")
        && (mediaName == null || mediaName.isEmpty ()))
      return "voice_note";
    return "audio";
  }

  // the FN line of a vCard, used when the contact message has no text_data
  private static String vcardName (String vcard) {
    if (vcard == null)
      return null;
    for (String line : vcard.split ("\\r?\\n")) {
      if (line.startsWith ("FN:")) {
        String name = line.substring (3).trim ();
        if (!name.isEmpty ())
          return name;
      }
    }
    return null;
  }

  // message_media.mime_type is often null; fall back to the file extension
  private static String mimeFromName (String name) {
    if (name == null)
      return null;
    String n = name.toLowerCase ();
    if (n.endsWith (".jpg") || n.endsWith (".jpeg"))
      return "image/jpeg";
    if (n.endsWith (".png"))
      return "image/png";
    if (n.endsWith (".webp"))
      return "image/webp";
    if (n.endsWith (".gif"))
      return "image/gif";
    if (n.endsWith (".mp4"))
      return "video/mp4";
    if (n.endsWith (".3gp"))
      return "video/3gpp";
    if (n.endsWith (".opus") || n.endsWith (".ogg"))
      return "audio/ogg";
    if (n.endsWith (".mp3"))
      return "audio/mpeg";
    if (n.endsWith (".m4a"))
      return "audio/mp4";
    if (n.endsWith (".pdf"))
      return "application/pdf";
    return null;
  }

  private static String col (Cursor c, String name) {
    int i = c.getColumnIndex (name);
    return i >= 0 && !c.isNull (i) ? c.getString (i) : null;
  }

  private static int intCol (Cursor c, String name) {
    int i = c.getColumnIndex (name);
    return i >= 0 && !c.isNull (i) ? c.getInt (i) : 0;
  }

  private static long longCol (Cursor c, String name) {
    int i = c.getColumnIndex (name);
    return i >= 0 && !c.isNull (i) ? c.getLong (i) : 0;
  }

  private static double doubleCol (Cursor c, String name) {
    int i = c.getColumnIndex (name);
    return i >= 0 && !c.isNull (i) ? c.getDouble (i) : 0;
  }

  private static boolean hasRow (Cursor c, String name) {
    int i = c.getColumnIndex (name);
    return i >= 0 && !c.isNull (i);
  }

  private static boolean hasTable (SQLiteDatabase db, String table) {
    Cursor c = null;
    try {
      c = db.rawQuery (
        "SELECT name FROM sqlite_master WHERE type='table' AND name=? LIMIT 1",
        new String[] {table}
      );
      return c.moveToFirst ();
    } catch (Throwable ignored) {
      return false;
    } finally {
      if (c != null)
        c.close ();
    }
  }

  // resolves sender JIDs to display names, caching per read
  private static final class SenderResolver {
    private final SQLiteDatabase msgDb;
    private final SQLiteDatabase waDb;
    private final Map<String, String> cache = new HashMap<> ();
    private final boolean hasGiven;
    private final boolean hasFamily;
    private final boolean hasNick;

    SenderResolver (SQLiteDatabase msgDb, SQLiteDatabase waDb) {
      this.msgDb = msgDb;
      this.waDb = waDb;
      this.hasGiven =
        waDb != null && hasColumn (waDb, "wa_contacts", "given_name");
      this.hasFamily =
        waDb != null && hasColumn (waDb, "wa_contacts", "family_name");
      this.hasNick =
        waDb != null && hasColumn (waDb, "wa_contacts", "nickname");
    }

    String name (String jid) {
      if (jid == null || jid.isEmpty ())
        return null;
      if (cache.containsKey (jid))
        return cache.get (jid);
      String name = contact (jid);
      if (name == null && jid.endsWith ("@lid")) {
        String phone = lidToPhone (jid);
        if (phone != null)
          name = contact (phone);
      }
      if (name == null) {
        int at = jid.indexOf ('@');
        name = at > 0 ? jid.substring (0, at) : jid;
      }
      cache.put (jid, name);
      return name;
    }

    private String contact (String jid) {
      if (waDb == null)
        return null;
      Cursor c = null;
      try {
        String cols = "display_name, wa_name" + (hasGiven ? ", given_name" : "")
                    + (hasFamily ? ", family_name" : "")
                    + (hasNick ? ", nickname" : "");
        String number = null;
        int at = jid.indexOf ('@');
        if (at > 0) {
          number = jid.substring (0, at);
          int colon = number.indexOf (':');
          if (colon > 0)
            number = number.substring (0, colon);
        }
        String where = "jid = ?";
        List<String> args = new ArrayList<> ();
        args.add (jid);
        if (number != null && !number.isEmpty ()) {
          where += " OR number = ?";
          args.add (number);
        }
        c = waDb.rawQuery (
          "SELECT " + cols + " FROM wa_contacts WHERE " + where + " LIMIT 1",
          args.toArray (new String[0])
        );
        if (c.moveToFirst ()) {
          String display = col (c, "display_name");
          String waName = col (c, "wa_name");
          String given = hasGiven ? col (c, "given_name") : null;
          String family = hasFamily ? col (c, "family_name") : null;
          String nick = hasNick ? col (c, "nickname") : null;
          String combined =
            ((given == null ? "" : given.trim ()) + " "
              + (family == null ? "" : family.trim ()))
              .trim ();
          return firstNonEmpty (display, waName, combined, nick);
        }
      } catch (Throwable ignored) {
        // no name
      } finally {
        if (c != null)
          c.close ();
      }
      return null;
    }

    private String lidToPhone (String lid) {
      Cursor c = null;
      try {
        c = msgDb.rawQuery (
          "SELECT phone.raw_string FROM jid_map m"
            + " JOIN jid lid ON m.lid_row_id = lid._id"
            + " JOIN jid phone ON m.jid_row_id = phone._id"
            + " WHERE lid.raw_string = ? LIMIT 1",
          new String[] {lid}
        );
        if (c.moveToFirst ()) {
          String phone = c.getString (0);
          if (phone != null && !phone.isEmpty ())
            return phone;
        }
      } catch (Throwable ignored) {
        // no mapping
      } finally {
        if (c != null)
          c.close ();
      }
      return null;
    }
  }

  private static long chatId (SQLiteDatabase db, String jid) {
    long id = chatIdExact (db, jid);
    if (id >= 0)
      return id;
    id = chatIdUserServer (db, jid);
    if (id >= 0)
      return id;
    id = chatIdLike (db, jid);
    if (id >= 0)
      return id;
    id = chatIdText (db, jid);
    if (id >= 0)
      return id;
    id = chatIdMapped (db, jid);
    if (id >= 0)
      return id;

    // wa_contacts may hold the phone JID while the chat is keyed by a LID,
    // or the other way around
    String alt = alternateJid (db, jid);
    if (alt != null && !alt.equals (jid)) {
      id = chatIdExact (db, alt);
      if (id >= 0)
        return id;
      id = chatIdUserServer (db, alt);
      if (id >= 0)
        return id;
      id = chatIdLike (db, alt);
      if (id >= 0)
        return id;
      id = chatIdText (db, alt);
      if (id >= 0)
        return id;
    }
    return -1;
  }

  private static long chatIdExact (SQLiteDatabase db, String jid) {
    Cursor c = null;
    try {
      c = db.rawQuery (
        "SELECT chat._id FROM chat JOIN jid ON chat.jid_row_id = jid._id"
          + " WHERE jid.raw_string = ? LIMIT 1",
        new String[] {jid}
      );
      if (c.moveToFirst ())
        return c.getLong (0);
    } catch (Throwable ignored) {
      // try the next form
    } finally {
      if (c != null)
        c.close ();
    }
    return -1;
  }

  private static long chatIdUserServer (SQLiteDatabase db, String jid) {
    int at = jid.indexOf ('@');
    if (at <= 0)
      return -1;
    String user = jid.substring (0, at);
    String server = jid.substring (at + 1);
    int colon = user.indexOf (':');
    if (colon > 0)
      user = user.substring (0, colon);
    Cursor c = null;
    try {
      c = db.rawQuery (
        "SELECT chat._id FROM chat JOIN jid ON chat.jid_row_id = jid._id"
          + " WHERE jid.user = ? AND jid.server = ? LIMIT 1",
        new String[] {user, server}
      );
      if (c.moveToFirst ())
        return c.getLong (0);
    } catch (Throwable ignored) {
      // try the next form
    } finally {
      if (c != null)
        c.close ();
    }
    return -1;
  }

  private static long chatIdLike (SQLiteDatabase db, String jid) {
    int at = jid.indexOf ('@');
    if (at <= 0)
      return -1;
    String user = jid.substring (0, at);
    String server = jid.substring (at + 1);
    int colon = user.indexOf (':');
    if (colon > 0)
      user = user.substring (0, colon);
    Cursor c = null;
    try {
      c = db.rawQuery (
        "SELECT chat._id FROM chat JOIN jid ON chat.jid_row_id = jid._id"
          + " WHERE jid.user LIKE ? AND jid.server = ? LIMIT 1",
        new String[] {user + ":%", server}
      );
      if (c.moveToFirst ())
        return c.getLong (0);
    } catch (Throwable ignored) {
      // try the next form
    } finally {
      if (c != null)
        c.close ();
    }
    return -1;
  }

  private static long chatIdText (SQLiteDatabase db, String jid) {
    Cursor c = null;
    try {
      c = db.rawQuery (
        "SELECT _id FROM chat WHERE jid = ? LIMIT 1", new String[] {jid}
      );
      if (c.moveToFirst ())
        return c.getLong (0);
    } catch (Throwable ignored) {
      // no text jid column
    } finally {
      if (c != null)
        c.close ();
    }
    return -1;
  }

  // msgstore.db keeps a jid_map from phone JIDs to LIDs; chats are often keyed
  // by the LID.
  private static long chatIdMapped (SQLiteDatabase db, String jid) {
    long id = chatIdMapped (db, jid, true);
    if (id >= 0)
      return id;
    return chatIdMapped (db, jid, false);
  }

  private static long chatIdMapped (
    SQLiteDatabase db, String jid, boolean phoneToLid
  ) {
    Cursor c = null;
    try {
      String sql = phoneToLid ? "SELECT chat._id FROM chat"
                                  + " JOIN jid ON chat.jid_row_id = jid._id"
                                  + " JOIN jid_map m ON m.lid_row_id = jid._id"
                                  + " JOIN jid j ON m.jid_row_id = j._id"
                                  + " WHERE j.raw_string = ? LIMIT 1"
                              : "SELECT chat._id FROM chat"
                                  + " JOIN jid ON chat.jid_row_id = jid._id"
                                  + " JOIN jid_map m ON m.jid_row_id = jid._id"
                                  + " JOIN jid l ON m.lid_row_id = l._id"
                                  + " WHERE l.raw_string = ? LIMIT 1";
      c = db.rawQuery (sql, new String[] {jid});
      if (c.moveToFirst ())
        return c.getLong (0);
    } catch (Throwable ignored) {
      // no jid_map in this installation
    } finally {
      if (c != null)
        c.close ();
    }
    return -1;
  }

  // WhatsApp maps phone JIDs to LIDs through msgstore.db's jid_map table
  private static String alternateJid (SQLiteDatabase db, String jid) {
    String alt = alternateJidExact (db, jid);
    if (alt != null)
      return alt;
    int at = jid.indexOf ('@');
    if (at <= 0)
      return null;
    String user = jid.substring (0, at);
    String server = jid.substring (at + 1);
    int colon = user.indexOf (':');
    if (colon > 0)
      user = user.substring (0, colon);
    boolean isLid = jid.endsWith ("@lid");
    alt = alternateJidUserServer (db, user, server, isLid);
    if (alt != null)
      return alt;
    return alternateJidLike (db, user, server, isLid);
  }

  private static String alternateJidExact (SQLiteDatabase db, String jid) {
    Cursor c = null;
    try {
      boolean isLid = jid.endsWith ("@lid");
      String sql = isLid ? "SELECT phone.raw_string FROM jid_map m"
                             + " JOIN jid lid ON m.lid_row_id = lid._id"
                             + " JOIN jid phone ON m.jid_row_id = phone._id"
                             + " WHERE lid.raw_string = ? LIMIT 1"
                         : "SELECT lid.raw_string FROM jid_map m"
                             + " JOIN jid lid ON m.lid_row_id = lid._id"
                             + " JOIN jid phone ON m.jid_row_id = phone._id"
                             + " WHERE phone.raw_string = ? LIMIT 1";
      c = db.rawQuery (sql, new String[] {jid});
      if (c.moveToFirst ()) {
        String alt = c.getString (0);
        if (alt != null && !alt.isEmpty ())
          return alt;
      }
    } catch (Throwable ignored) {
      // try the next form
    } finally {
      if (c != null)
        c.close ();
    }
    return null;
  }

  private static String alternateJidUserServer (
    SQLiteDatabase db, String user, String server, boolean isLid
  ) {
    Cursor c = null;
    try {
      String sql = isLid
                   ? "SELECT phone.raw_string FROM jid_map m"
                       + " JOIN jid lid ON m.lid_row_id = lid._id"
                       + " JOIN jid phone ON m.jid_row_id = phone._id"
                       + " WHERE lid.user = ? AND lid.server = ? LIMIT 1"
                   : "SELECT lid.raw_string FROM jid_map m"
                       + " JOIN jid lid ON m.lid_row_id = lid._id"
                       + " JOIN jid phone ON m.jid_row_id = phone._id"
                       + " WHERE phone.user = ? AND phone.server = ? LIMIT 1";
      c = db.rawQuery (sql, new String[] {user, server});
      if (c.moveToFirst ()) {
        String alt = c.getString (0);
        if (alt != null && !alt.isEmpty ())
          return alt;
      }
    } catch (Throwable ignored) {
      // try the next form
    } finally {
      if (c != null)
        c.close ();
    }
    return null;
  }

  private static String alternateJidLike (
    SQLiteDatabase db, String user, String server, boolean isLid
  ) {
    Cursor c = null;
    try {
      String sql =
        isLid ? "SELECT phone.raw_string FROM jid_map m"
                  + " JOIN jid lid ON m.lid_row_id = lid._id"
                  + " JOIN jid phone ON m.jid_row_id = phone._id"
                  + " WHERE lid.user LIKE ? AND lid.server = ? LIMIT 1"
              : "SELECT lid.raw_string FROM jid_map m"
                  + " JOIN jid lid ON m.lid_row_id = lid._id"
                  + " JOIN jid phone ON m.jid_row_id = phone._id"
                  + " WHERE phone.user LIKE ? AND phone.server = ? LIMIT 1";
      c = db.rawQuery (sql, new String[] {user + ":%", server});
      if (c.moveToFirst ()) {
        String alt = c.getString (0);
        if (alt != null && !alt.isEmpty ())
          return alt;
      }
    } catch (Throwable ignored) {
      // no alternate
    } finally {
      if (c != null)
        c.close ();
    }
    return null;
  }

  private static synchronized List<Contact> all (
    int cacheMinutes, String session
  ) throws Exception {
    long now = System.currentTimeMillis ();
    long cacheMs = cacheMinutes * 60_000L;
    Paths p = paths (session);
    if (cache != null && cacheMs > 0 && now - cachedAt < cacheMs
        && p.wa.equals (cachedWa)) {
      return cache;
    }

    List<Contact> out = new ArrayList<> ();
    Set<String> seen = new HashSet<> ();
    boolean[] ok = {false};
    Set<String> chatJids = new HashSet<> ();
    readChatJids (p.msgstore, chatJids);
    readIndividuals (p.wa, out, seen, ok, chatJids);
    readGroups (p.msgstore, out, seen, ok);
    if (!ok[0])
      throw new Exception ("contact databases unavailable");
    Collections.sort (out, (a, b) -> a.name.compareToIgnoreCase (b.name));
    cache = out;
    cachedAt = now;
    cachedWa = p.wa;
    return out;
  }

  // every JID that already has a chat, including LID/phone aliases
  private static void readChatJids (String path, Set<String> out) {
    SQLiteDatabase db = null;
    Cursor c = null;
    try {
      db =
        SQLiteDatabase.openDatabase (path, null, SQLiteDatabase.OPEN_READONLY);
      c = db.rawQuery (
        "SELECT jid.raw_string FROM chat JOIN jid ON chat.jid_row_id = jid._id",
        null
      );
      while (c.moveToNext ()) {
        String jid = c.getString (0);
        if (jid != null && !jid.isEmpty ())
          out.add (jid);
      }
      c.close ();
      c = db.rawQuery (
        "SELECT l.raw_string, p.raw_string FROM jid_map m"
          + " JOIN jid l ON l._id = m.lid_row_id"
          + " JOIN jid p ON p._id = m.jid_row_id",
        null
      );
      while (c.moveToNext ()) {
        String lid = c.getString (0);
        String phone = c.getString (1);
        if (lid != null && !lid.isEmpty ())
          out.add (lid);
        if (phone != null && !phone.isEmpty ())
          out.add (phone);
      }
    } catch (Throwable ignored) {
      // no chat list; has_chat stays false
    } finally {
      if (c != null)
        c.close ();
      if (db != null)
        db.close ();
    }
  }

  private static void readIndividuals (
    String path,
    List<Contact> out,
    Set<String> seen,
    boolean[] ok,
    Set<String> chatJids
  ) {
    SQLiteDatabase db = null;
    Cursor c = null;
    try {
      db =
        SQLiteDatabase.openDatabase (path, null, SQLiteDatabase.OPEN_READONLY);
      boolean hasNumber = hasColumn (db, "wa_contacts", "number");
      boolean hasLid = hasColumn (db, "wa_contacts", "lid");
      boolean hasGiven = hasColumn (db, "wa_contacts", "given_name");
      boolean hasFamily = hasColumn (db, "wa_contacts", "family_name");
      boolean hasNick = hasColumn (db, "wa_contacts", "nickname");
      boolean hasBusiness = hasColumn (db, "wa_contacts", "is_business");
      String cols =
        "jid" + (hasNumber ? ", number" : "") + (hasLid ? ", lid" : "")
        + ", wa_name, display_name" + (hasGiven ? ", given_name" : "")
        + (hasFamily ? ", family_name" : "") + (hasNick ? ", nickname" : "")
        + (hasBusiness ? ", is_business" : "");
      c = db.rawQuery ("SELECT " + cols + " FROM wa_contacts", null);
      ok[0] = true;

      int jidCol = c.getColumnIndex ("jid");
      int numCol = hasNumber ? c.getColumnIndex ("number") : -1;
      int lidCol = hasLid ? c.getColumnIndex ("lid") : -1;
      int waCol = c.getColumnIndex ("wa_name");
      int dispCol = c.getColumnIndex ("display_name");
      int givenCol = hasGiven ? c.getColumnIndex ("given_name") : -1;
      int familyCol = hasFamily ? c.getColumnIndex ("family_name") : -1;
      int nickCol = hasNick ? c.getColumnIndex ("nickname") : -1;
      int bizCol = hasBusiness ? c.getColumnIndex ("is_business") : -1;
      while (c.moveToNext ()) {
        String jid = jidCol >= 0 ? c.getString (jidCol) : null;
        if (jid == null || jid.isEmpty ()) {
          String number = numCol >= 0 ? c.getString (numCol) : null;
          if (number != null) {
            number = number.replaceAll ("[^0-9]", "");
            if (!number.isEmpty ())
              jid = number + "@s.whatsapp.net";
          }
        }
        if (jid == null || jid.isEmpty ()) {
          String lid = lidCol >= 0 ? c.getString (lidCol) : null;
          if (lid != null && !lid.isEmpty ()) {
            jid = lid.endsWith ("@lid") ? lid : lid + "@lid";
          }
        }
        if (jid == null || jid.isEmpty ())
          continue;
        if (!jid.endsWith ("@s.whatsapp.net") && !jid.endsWith ("@lid"))
          continue;
        if (!seen.add (jid))
          continue;

        String waName = waCol >= 0 ? c.getString (waCol) : null;
        String dispName = dispCol >= 0 ? c.getString (dispCol) : null;
        String given = givenCol >= 0 ? c.getString (givenCol) : null;
        String family = familyCol >= 0 ? c.getString (familyCol) : null;
        String nick = nickCol >= 0 ? c.getString (nickCol) : null;
        String combined =
          ((given == null ? "" : given.trim ()) + " "
            + (family == null ? "" : family.trim ()))
            .trim ();

        String name = firstNonEmpty (dispName, waName, combined, nick);
        if (name == null || name.isEmpty ())
          name = jid;
        name = name.trim ();

        // match against every name variant, not just the displayed one
        String search =
          (safe (waName) + " " + safe (dispName) + " " + safe (given) + " "
            + safe (family) + " " + safe (nick) + " " + jid)
            .toLowerCase ();
        boolean biz = bizCol >= 0 && c.getInt (bizCol) != 0;
        out.add (
          new Contact (jid, name, search, false, biz, chatJids.contains (jid))
        );
      }
    } catch (SQLiteException ignored) {
      // wa.db may be missing or locked; groups can still work
    } finally {
      if (c != null)
        c.close ();
      if (db != null)
        db.close ();
    }
  }

  private static void readGroups (
    String path, List<Contact> out, Set<String> seen, boolean[] ok
  ) {
    SQLiteDatabase db = null;
    Cursor c = null;
    try {
      db =
        SQLiteDatabase.openDatabase (path, null, SQLiteDatabase.OPEN_READONLY);
      c = db.rawQuery (
        "SELECT jid.raw_string, chat.subject FROM chat"
          + " JOIN jid ON chat.jid_row_id = jid._id"
          + " WHERE jid.server = 'g.us' AND chat.hidden = 0",
        null
      );
      ok[0] = true;

      int jidCol = c.getColumnIndex ("raw_string");
      int subCol = c.getColumnIndex ("subject");
      while (c.moveToNext ()) {
        String jid = jidCol >= 0 ? c.getString (jidCol) : null;
        if (jid == null || jid.isEmpty () || !seen.add (jid))
          continue;
        String name = subCol >= 0 ? c.getString (subCol) : null;
        if (name == null || name.isEmpty ())
          name = jid;
        name = name.trim ();
        out.add (
          new Contact (jid, name, name.toLowerCase (), true, false, true)
        );
      }
    } catch (SQLiteException ignored) {
      // msgstore.db may be missing or locked
    } finally {
      if (c != null)
        c.close ();
      if (db != null)
        db.close ();
    }
  }

  private static boolean matches (String search, String prefix) {
    if (prefix.isEmpty ())
      return true;
    for (String token : search.split ("\\s+")) {
      if (token.startsWith (prefix))
        return true;
    }
    return false;
  }

  private static String firstNonEmpty (String... values) {
    for (String v : values) {
      if (v != null && !v.trim ().isEmpty ())
        return v.trim ();
    }
    return null;
  }

  private static String safe (String v) {
    return v == null ? "" : v;
  }

  private static boolean hasColumn (
    SQLiteDatabase db, String table, String column
  ) {
    Cursor c = null;
    try {
      c = db.rawQuery ("PRAGMA table_info(" + table + ")", null);
      int name = c.getColumnIndex ("name");
      while (c.moveToNext ()) {
        if (column.equalsIgnoreCase (c.getString (name)))
          return true;
      }
    } catch (Throwable ignored) {
      // assume missing
    } finally {
      if (c != null)
        c.close ();
    }
    return false;
  }
}
