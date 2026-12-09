package ari.wap;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

// Version-aware adapter over the obfuscated WhatsApp names. All reflection
// lives here; Names holds the tables and the shapes.
//
// A verified build uses its table and is checked once against a Dex search.
// Any other build uses the search alone, cached when nothing was missing.
final class Adapter {
  private static Names names;
  private static String versionName = "";
  private static String source = "none";  // table, dex or none
  private static boolean pending = false; // a search that names() waits for
  private static String featureFlagSmali = "";

  private Adapter () {}

  // ---- version handling ----

  static synchronized void setVersion (String name) {
    versionName = name == null ? "" : name;
    Names table = Names.forVersion (Names.parseVersion (versionName));
    names =
      table != null ? table : Names.from (versionName, Collections.emptyMap ());
    source = table != null ? "table" : "none";
    featureFlagSmali = "";
  }

  static synchronized Names names () {
    while (pending) {
      try {
        Adapter.class.wait ();
      } catch (InterruptedException e) {
        Thread.currentThread ().interrupt ();
        break;
      }
    }
    if (names == null)
      setVersion (versionName);
    return names;
  }

  // false when there is nothing to use until search() has run
  static synchronized boolean load (String version, File cache) {
    setVersion (version);
    if (source.equals ("table"))
      return true;
    if (cache.isFile ()) {
      Properties p = new Properties ();
      try (InputStream in = new FileInputStream (cache)) {
        p.load (in);
        Map<String, String> values = new LinkedHashMap<> ();
        for (String k : p.stringPropertyNames ())
          values.put (k, p.getProperty (k));
        names = Names.from (versionName, values);
        source = "dex";
        // a cache written by an older build can be missing provider ids; a
        // missing id makes the quote path fall back to the wrong class
        if (names.idReaction == 0 || names.idImage == 0 || names.idDocument == 0
            || names.idQuoteLoader == 0 || names.idText == 0
            || names.idMediaStore == 0) {
          cache.delete ();
          pending = true;
          return false;
        }
        return true;
      } catch (Exception e) {
        cache.delete ();
      }
    }
    pending = true;
    return false;
  }

  // a report line and its kind for Hook.report
  static final class Note {
    final String text;
    final int kind;

    Note (String text, int kind) {
      this.text = text;
      this.kind = kind;
    }
  }

  // resolves a build with no table, or verifies one that has it. A result with
  // nothing missing or different is cached, so it runs once per build
  static List<Note> search (List<String> apkPaths, File cache) {
    List<Note> out = new ArrayList<> ();
    try {
      Names table = Names.forVersion (Names.parseVersion (versionName));
      Names.Found found = Names.search (Dex.open (apkPaths));
      for (String w : found.warnings) out.add (new Note ("dex: " + w, 3));

      List<String> missing = new ArrayList<> ();
      found.missing.forEach ((k, why) -> missing.add (k + " (" + why + ")"));
      List<String> differs = new ArrayList<> ();
      String head;
      if (table != null) {
        int verified = 0;
        for (Map.Entry<String, String> e : table.toMap ().entrySet ()) {
          String v = found.values.get (e.getKey ());
          if (e.getValue ().equals (v))
            verified++;
          else if (v != null)
            differs.add (e.getKey () + " " + e.getValue () + "/" + v);
        }
        head = "table, dex verified " + verified;
      } else {
        synchronized (Adapter.class) {
          names = Names.from (versionName, found.values);
          source = "dex";
        }
        head = "dex found " + found.values.size ();
      }

      boolean clean = missing.isEmpty () && differs.isEmpty ();
      out.add (new Note (
        "dex: " + versionName + " " + head + ", missing " + missing.size ()
          + (missing.isEmpty () ? "" : " " + missing)
          + (differs.isEmpty () ? "" : ", differs " + differs),
        clean ? 1 : 3
      ));

      if (clean && !versionName.isEmpty ()) {
        Properties p = new Properties ();
        p.putAll (found.values);
        cache.getParentFile ().mkdirs ();
        try (OutputStream o = new FileOutputStream (cache)) {
          p.store (o, versionName);
        }
      }
    } catch (Throwable t) {
      out.add (new Note (
        "dex: search failed, " + t.getClass ().getSimpleName () + ": "
          + t.getMessage (),
        3
      ));
    } finally {
      synchronized (Adapter.class) {
        pending = false;
        Adapter.class.notifyAll ();
      }
    }
    return out;
  }

  // ---- status (for the StatusScreen) ----

  static synchronized String statusJson () {
    Names n = names ();
    JSONObject o = new JSONObject ();
    try {
      o.put ("version", versionName);
      o.put ("mapping", n.version);
      o.put ("exact", source.equals ("table"));
      o.put ("featureFlag", featureFlagSmali);
      o.put ("featureFlagDynamic", source.equals ("dex"));
      o.put ("defaultSmali", defaultSmali ());
      o.put ("reactionSender", n.reactionSender);
      o.put ("imageSender", n.imageSender);
      o.put ("documentSender", n.documentSender);
      o.put ("textSender", n.textSender);
      o.put ("quoteLoader", n.quoteLoader);
      o.put ("jid", n.jid);
      o.put ("fMessage", n.fMessage);
      o.put ("idReaction", n.idReaction);
      o.put ("idImage", n.idImage);
      o.put ("idDocument", n.idDocument);
      o.put ("idQuoteLoader", n.idQuoteLoader);
      o.put ("idText", n.idText);
    } catch (Exception ignored) {
      // JSONObject.put only throws on NaN
    }
    return o.toString ();
  }

  // The static feature-flag signature for the current mapping.
  static String defaultSmali () {
    Names n = names ();
    if (n.featureFlagImpl == null || n.featureFlagEnum == null)
      return "";
    return n.featureFlagImpl + "->" + n.mFeatureFlag + "(L"
  + n.featureFlagEnum.replace ('.', '/') + ";)Z";
  }

  // ---- method checklist (for the StatusScreen) ----

  static final class Check {
    final String name;
    final boolean found;
    final String detail;

    Check (String name, boolean found, String detail) {
      this.name = name;
      this.found = found;
      this.detail = detail;
    }
  }

  static List<Check> checks (ClassLoader cl) {
    Names n = names ();
    List<Check> out = new ArrayList<> ();
    out.add (checkClass (cl, "Service locator impl", n.serviceLocatorImpl));
    out.add (checkMethod (
      cl,
      "Service locator impl A00",
      n.serviceLocatorImpl,
      n.mLocator,
      int.class
    ));
    out.add (checkMethod (
      cl,
      "Service locator impl A02",
      n.serviceLocatorImpl,
      n.mServiceGet,
      int.class
    ));
    out.add (checkClass (cl, "App component", n.appComponent));
    out.add (checkMethod (
      cl, "App component get", n.appComponent, n.mComponentGet, Context.class
    ));
    out.add (checkClass (cl, "Component interface", n.componentInterface));
    out.add (checkClass (cl, "Main factory", n.mainFactory));
    out.add (checkMethod (
      cl,
      "Main factory A00",
      n.mainFactory,
      n.mLocator,
      int.class,
      classOrNull (cl, n.componentInterface),
      Object.class
    ));
    out.add (checkClass (cl, "Media store", n.mediaStore));
    out.add (checkMethod (
      cl,
      "Media store A01",
      n.mediaStore,
      n.mMediaRegister,
      String.class,
      String.class,
      String.class,
      String.class
    ));
    out.add (checkClass (cl, "JID", n.jid));
    out.add (checkClass (cl, "JID parser", n.jidParser));
    out.add (
      checkMethod (cl, "JID parser A01", n.jidParser, n.mJidParse, String.class)
    );
    out.add (checkClass (cl, "Message key", n.messageKey));
    out.add (checkConstructor (
      cl,
      "Message key ctor",
      n.messageKey,
      classOrNull (cl, n.jid),
      String.class,
      boolean.class
    ));
    out.add (checkClass (cl, "FMessage", n.fMessage));
    out.add (checkField (cl, "FMessage sender", n.fMessage, n.fSenderJid));
    out.add (checkField (cl, "FMessage row id", n.fMessage, n.fRowId));
    out.add (checkClass (cl, "Text FMessage", n.textFMessage));
    out.add (checkConstructor (
      cl,
      "Text FMessage ctor",
      n.textFMessage,
      classOrNull (cl, n.messageKey),
      int.class,
      long.class
    ));
    out.add (checkClass (cl, "Text message", n.textMessage));
    out.add (checkConstructor (
      cl,
      "Text message ctor",
      n.textMessage,
      classOrNull (cl, n.messageKey),
      int.class,
      long.class
    ));
    out.add (checkClass (cl, "Reaction sender", n.reactionSender));
    out.add (checkMethod (
      cl,
      "Reaction sender A02",
      n.reactionSender,
      n.mReaction,
      classOrNull (cl, n.fMessage),
      String.class,
      boolean.class
    ));
    out.add (checkClass (cl, "Image sender", n.imageSender));
    out.add (checkMethodCount (
      cl, "Image sender A01", n.imageSender, n.mImageSend, n.imageSendParams
    ));
    out.add (checkClass (cl, "Document sender", n.documentSender));
    out.add (checkMethodCount (
      cl, "Document sender A00", n.documentSender, n.mDocSend, n.docSendParams
    ));
    out.add (checkClass (cl, "Text sender", n.textSender));
    out.add (checkMethodCount (
      cl, "Text sender A01", n.textSender, n.mTextSend, n.textSendParams
    ));
    out.add (checkClass (cl, "Quote loader", n.quoteLoader));
    out.add (checkMethod (
      cl, "Quote loader A00", n.quoteLoader, n.mQuoteLoad, long.class
    ));
    out.add (checkClass (cl, "Quote builder", n.quoteBuilder));
    out.add (checkMethod (
      cl,
      "Quote builder A00",
      n.quoteBuilder,
      n.mQuoteBuild,
      classOrNull (cl, n.fMessage),
      classOrNull (cl, n.fMessage)
    ));
    out.add (checkClass (cl, "Send method", n.sendMethod));
    // parameters get added in the middle between builds, so only the count
    out.add (checkMethodCount (
      cl, "Send method", n.sendMethod, n.mSend, paramCount (cl, n)
    ));
    out.add (checkClass (cl, "Message loader", n.messageLoader));
    out.add (checkMethod (
      cl,
      "Message loader A0Z",
      n.messageLoader,
      n.mMessageLoad,
      classOrNull (cl, n.messageStore),
      long.class
    ));
    out.add (checkClass (cl, "Feature flag", n.featureFlagImpl));
    out.add (checkMethod (
      cl,
      "Feature flag BPl",
      n.featureFlagImpl,
      n.mFeatureFlag,
      classOrNull (cl, n.featureFlagEnum)
    ));
    out.add (checkClass (cl, "Media send params", n.mediaSendParams));
    out.add (checkConstructor (
      cl,
      "Media send params ctor",
      n.mediaSendParams,
      classOrNull (cl, n.fMessage),
      classOrNull (cl, n.mediaParams),
      classOrNull (cl, n.bpH),
      Long.class,
      int.class,
      boolean.class,
      boolean.class,
      boolean.class,
      boolean.class,
      boolean.class
    ));
    out.add (checkClass (cl, "Media params", n.mediaParams));
    out.add (checkClass (cl, "BpH", n.bpH));
    out.add (checkClass (cl, "Text send context", n.textSendContext));
    out.add (
      checkConstructor (cl, "Text send context ctor", n.textSendContext)
    );
    out.add (checkClass (cl, "Quote bundle parser", n.quoteBundleParser));
    out.add (checkMethod (
      cl,
      "Quote bundle parser A00",
      n.quoteBundleParser,
      n.mQuoteBuild,
      android.content.Intent.class
    ));
    return out;
  }

  private static int paramCount (ClassLoader cl, Names n) {
    Class<?> c = classOrNull (cl, n.sendMethod);
    Class<?> message = classOrNull (cl, n.fMessage);
    if (c != null) {
      for (Method m : c.getDeclaredMethods ()) {
        if (m.getName ().equals (n.mSend) && m.getParameterCount () > 0
            && m.getParameterTypes ()[0] == message)
          return m.getParameterCount ();
      }
    }
    return -1;
  }

  static String checksJson (ClassLoader cl) {
    JSONArray arr = new JSONArray ();
    for (Check c : checks (cl)) {
      try {
        arr.put (new JSONObject ()
            .put ("name", c.name)
            .put ("found", c.found)
            .put ("detail", c.detail));
      } catch (Exception ignored) {
        // JSONObject.put only throws on NaN
      }
    }
    return arr.toString ();
  }

  private static Class<?> classOrNull (ClassLoader cl, String name) {
    try {
      return Class.forName (name, false, cl);
    } catch (Throwable t) {
      return null;
    }
  }

  private static Check checkClass (ClassLoader cl, String label, String cls) {
    try {
      Class.forName (cls, false, cl);
      return new Check (label, true, cls);
    } catch (Throwable t) {
      return new Check (
        label, false, cls + " (" + t.getClass ().getSimpleName () + ")"
      );
    }
  }

  private static Check checkMethod (
    ClassLoader cl, String label, String cls, String method, Class<?>... params
  ) {
    try {
      Class<?> c = Class.forName (cls, false, cl);
      c.getDeclaredMethod (method, params);
      return new Check (label, true, cls + "." + method);
    } catch (Throwable t) {
      return new Check (
        label,
        false,
        cls + "." + method + " (" + t.getClass ().getSimpleName () + ")"
      );
    }
  }

  private static Check checkMethodCount (
    ClassLoader cl, String label, String cls, String method, int count
  ) {
    try {
      Class<?> c = Class.forName (cls, false, cl);
      for (Method m : c.getDeclaredMethods ()) {
        if (m.getName ().equals (method)
            && m.getParameterTypes ().length == count)
          return new Check (label, true, cls + "." + method + "/" + count);
      }
      return new Check (
        label, false, cls + "." + method + "/" + count + " not found"
      );
    } catch (Throwable t) {
      return new Check (
        label, false, cls + " (" + t.getClass ().getSimpleName () + ")"
      );
    }
  }

  private static Check checkConstructor (
    ClassLoader cl, String label, String cls, Class<?>... params
  ) {
    try {
      Class<?> c = Class.forName (cls, false, cl);
      c.getConstructor (params);
      return new Check (label, true, cls);
    } catch (Throwable t) {
      return new Check (
        label, false, cls + " (" + t.getClass ().getSimpleName () + ")"
      );
    }
  }

  private static Check checkField (
    ClassLoader cl, String label, String cls, String field
  ) {
    try {
      Class<?> c = Class.forName (cls, false, cl);
      c.getField (field);
      return new Check (label, true, cls + "." + field);
    } catch (Throwable t) {
      return new Check (
        label,
        false,
        cls + "." + field + " (" + t.getClass ().getSimpleName () + ")"
      );
    }
  }

  // ---- reflection helpers ----

  private static Class<?> cls (String name, ClassLoader cl) throws Exception {
    return Class.forName (name, false, cl);
  }

  // impl.A00(id) -> provider; provider.get() -> sender
  private static Object service (int id, ClassLoader cl) throws Exception {
    Names n = names ();
    Object p = cls (n.serviceLocatorImpl, cl)
                 .getMethod (n.mLocator, int.class)
                 .invoke (null, known (id));
    return p.getClass ().getMethod ("get").invoke (p);
  }

  // 0 is an id that was never found, and would build something unrelated
  private static int known (int id) throws Exception {
    if (id == 0)
      throw new Exception ("provider id unknown for this build");
    return id;
  }

  static Object jid (String raw, ClassLoader cl) throws Exception {
    Names n = names ();
    return cls (n.jidParser, cl)
      .getMethod (n.mJidParse, String.class)
      .invoke (null, raw);
  }

  static Object messageKey (
    Object jid, String id, boolean fromMe, ClassLoader cl
  ) throws Exception {
    Names n = names ();
    Class<?> jidCls = cls (n.jid, cl);
    Class<?> keyCls = cls (n.messageKey, cl);
    return keyCls.getConstructor (jidCls, String.class, boolean.class)
      .newInstance (jid, id, fromMe);
  }

  static Object textMessage (Object key, int type, long ts, ClassLoader cl)
    throws Exception {
    Names n = names ();
    Class<?> keyCls = cls (n.messageKey, cl);
    // the quote builder casts the quoted message to X.1a5; use the concrete
    // subclass it creates, falling back to the text sender's class
    String name = n.quoteMessage == null || n.quoteMessage.isEmpty ()
                  ? n.textMessage
                  : n.quoteMessage;
    Class<?> msgCls = cls (name, cl);
    return msgCls.getConstructor (keyCls, int.class, long.class)
      .newInstance (key, type, ts);
  }

  private static void setField (
    Object msg, String field, Object value, ClassLoader cl
  ) throws Exception {
    Names n = names ();
    cls (n.fMessage, cl).getField (field).set (msg, value);
  }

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

  // ---- wrappers ----

  static void react (
    ClassLoader cl, String rawJid, String id, boolean fromMe, String emoji
  ) throws Exception {
    Names n = names ();
    Object sender = service (n.idReaction, cl);
    if (sender == null)
      throw new Exception ("reaction sender unavailable");
    Object jid = jid (rawJid, cl);
    if (jid == null)
      throw new Exception ("bad jid");
    Object key = messageKey (jid, id, fromMe, cl);
    // the reaction sender needs a concrete message with a public ctor; the
    // quote class (X.7V3) has none, so use the text sender's class
    Object msg = cls (n.textMessage, cl)
                   .getConstructor (cls (n.messageKey, cl), int.class, long.class)
                   .newInstance (key, 0, System.currentTimeMillis ());
    setField (msg, n.fSenderJid, jid, cl);
    cls (n.reactionSender, cl)
      .getMethod (
        n.mReaction, cls (n.fMessage, cl), String.class, boolean.class
      )
      .invoke (sender, msg, emoji, false);
  }

  // Registers a file with WhatsApp's media provider and returns its content
  // URI. The provider serves content://<authority>/item/<uuid> by looking the
  // uuid up in the shared_media_ids store, so the file has to be inserted
  // first.
  static String mediaUri (ClassLoader cl, String path, String mime, String name)
    throws Exception {
    Names n = names ();
    Object store = cls (n.serviceLocatorImpl, cl)
                     .getMethod (n.mServiceGet, int.class)
                     .invoke (null, known (n.idMediaStore));
    if (store == null)
      throw new Exception ("media store unavailable");
    String uuid = UUID.randomUUID ().toString ();
    Method insert = cls (n.mediaStore, cl)
                      .getMethod (
                        n.mMediaRegister,
                        String.class,
                        String.class,
                        String.class,
                        String.class
                      );
    invoke (insert, store, uuid, path, mime, name);
    return "content://" + n.mediaAuthority + "/item/" + uuid;
  }

  static String sendMedia (
    ClassLoader cl,
    String jid,
    String attachment,
    String mime,
    String caption,
    String replyTo,
    boolean viewOnce,
    String session
  ) throws Exception {
    Names n = names ();
    Object sender = service (n.idDocument, cl);
    if (sender == null)
      throw new Exception ("media sender unavailable");
    Object uri = Class.forName ("android.net.Uri", false, cl)
                   .getMethod ("parse", String.class)
                   .invoke (null, attachment);
    Object jidObj = jid (jid, cl);
    if (jidObj == null)
      throw new Exception ("bad jid");
    Object quoted = null;
    if (replyTo != null && !replyTo.isEmpty ()) {
      quoted = loadQuoted (cl, jid, replyTo, session);
    }
    List<Object> recipients = new ArrayList<> ();
    recipients.add (jidObj);
    if (mime != null && mime.startsWith ("image/")) {
      sendImage (cl, uri, caption, quoted, viewOnce, recipients);
      return new JSONObject ().put ("ok", true).toString ();
    }
    Class<?> docCls = cls (n.documentSender, cl);
    for (Method m : docCls.getDeclaredMethods ()) {
      if (!m.getName ().equals (n.mDocSend))
        continue;
      Class<?>[] p = m.getParameterTypes ();
      if (p.length != n.docSendParams)
        continue;
      Object[] args = new Object[n.docSendParams];
      args[0] = uri;
      args[n.docQuoted] = quoted;
      args[n.docCaption] = caption;
      args[n.docRecipients] = recipients;
      args[n.docEmptyList] = new ArrayList<> ();
      args[n.docMediaCount] = 1;
      args[n.docViewOnce] = viewOnce;
      args[n.docFalse] = false;
      m.setAccessible (true);
      invoke (m, sender, args);
      return new JSONObject ().put ("ok", true).toString ();
    }
    throw new Exception ("media send method not found");
  }

  private static void sendImage (
    ClassLoader cl,
    Object uri,
    String caption,
    Object quoted,
    boolean viewOnce,
    List<Object> recipients
  ) throws Exception {
    Names n = names ();
    Object sender = service (n.idImage, cl);
    if (sender == null)
      throw new Exception ("image sender unavailable");
    // the AiMetadataInfo argument stays null: this is not an AI image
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
    Class<?> paramsCls = cls (n.mediaSendParams, cl);
    // the third boolean (A08) selects message_type 42 (view-once image)
    Object params =
      paramsCls
        .getConstructor (
          cls (n.fMessage, cl),
          cls (n.mediaParams, cl),
          cls (n.bpH, cl),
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
    Class<?> senderCls = cls (n.imageSender, cl);
    for (Method m : senderCls.getDeclaredMethods ()) {
      if (!m.getName ().equals (n.mImageSend))
        continue;
      Class<?>[] p = m.getParameterTypes ();
      if (p.length != n.imageSendParams)
        continue;
      Object[] args = new Object[n.imageSendParams];
      args[0] = uri;
      args[n.imgParams] = params;
      args[n.imgCaption] = caption;
      args[n.imgRecipients] = recipients;
      args[n.imgEmptyList] = new ArrayList<> ();
      args[n.imgInt14] = 0x33;
      args[n.imgMediaCount] = 1;
      args[n.imgViewOnce] = viewOnce;
      args[n.imgFalse1] = false;
      args[n.imgFalse2] = false;
      m.setAccessible (true);
      invoke (m, sender, args);
      return;
    }
    throw new Exception ("image send method not found");
  }

  static String sendText (
    ClassLoader cl, String jid, String text, String replyTo, String session
  ) throws Exception {
    Names n = names ();
    Object app = Class.forName ("android.app.ActivityThread")
                   .getMethod ("currentApplication")
                   .invoke (null);
    Class<?> componentCls = cls (n.componentInterface, cl);
    Object component = cls (n.appComponent, cl)
                         .getMethod (n.mComponentGet, Context.class)
                         .invoke (null, app);
    Object sender =
      cls (n.mainFactory, cl)
        .getMethod (n.mLocator, int.class, componentCls, Object.class)
        .invoke (null, known (n.idText), component, null);
    if (sender == null)
      throw new Exception ("text sender unavailable");
    Object quoted = null;
    if (replyTo != null && !replyTo.isEmpty ()) {
      quoted = loadQuoted (cl, jid, replyTo, session);
    }
    Object jidObj = jid (jid, cl);
    if (jidObj == null)
      throw new Exception ("bad jid");
    Object ctx = cls (n.textSendContext, cl).getConstructor ().newInstance ();
    List<Object> recipients = new ArrayList<> ();
    recipients.add (jidObj);
    Class<?> senderCls = cls (n.textSender, cl);
    for (Method m : senderCls.getDeclaredMethods ()) {
      if (!m.getName ().equals (n.mTextSend))
        continue;
      Class<?>[] p = m.getParameterTypes ();
      if (p.length != n.textSendParams)
        continue;
      Object[] args = new Object[n.textSendParams];
      args[n.txtContext] = ctx;
      args[n.txtQuoted] = quoted;
      args[n.txtSender] = sender;
      args[n.txtText] = text;
      args[n.txtRecipients] = recipients;
      args[n.txtInt18] = 0;
      args[n.txtInt19] = 0;
      args[n.txtFalse20] = false;
      args[n.txtFalse21] = false;
      args[n.txtFalse22] = false;
      args[n.txtFalse23] = false;
      m.setAccessible (true);
      invoke (m, null, args);
      return new JSONObject ().put ("ok", true).toString ();
    }
    throw new Exception ("text send method not found");
  }

  static Object loadQuoted (
    ClassLoader cl, String jid, String keyId, String session
  ) throws Exception {
    Names n = names ();
    long rowId = WaDb.messageRowId (jid, keyId, session);
    if (rowId > 0) {
      try {
        Object app = Class.forName ("android.app.ActivityThread")
                       .getMethod ("currentApplication")
                       .invoke (null);
        Class<?> componentCls = cls (n.componentInterface, cl);
        Object component = cls (n.appComponent, cl)
                             .getMethod (n.mComponentGet, Context.class)
                             .invoke (null, app);
        Object loader =
          cls (n.quoteFactory, cl)
            .getMethod (n.mLocator, int.class, componentCls, Object.class)
            .invoke (null, known (n.idQuoteLoader), component, null);
        if (loader != null) {
          Object msg = loader.getClass ()
                         .getMethod (n.mQuoteLoad, long.class)
                         .invoke (loader, rowId);
          if (msg != null)
            return msg;
          // the chat-scoped loader returns null when the chat is not open; the
          // global message loader reads the same row from the message store
          if (n.messageLoader != null && !n.messageLoader.isEmpty ()) {
            Object store = null;
            for (java.lang.reflect.Field f :
              loader.getClass ().getDeclaredFields ()) {
              if (!f.getType ().getName ().equals ("X.00w"))
                continue;
              f.setAccessible (true);
              Object p = f.get (loader);
              if (p == null)
                continue;
              Object v = p.getClass ().getMethod ("get").invoke (p);
              if (v != null
                  && v.getClass ().getName ().equals (n.messageStore)) {
                store = v;
                break;
              }
            }
            if (store != null) {
              Object loaded =
                cls (n.messageLoader, cl)
                  .getMethod (
                    n.mMessageLoad, cls (n.messageStore, cl), long.class
                  )
                  .invoke (null, store, rowId);
              if (loaded != null)
                return loaded;
            }
          }
        }
      } catch (Throwable ignored) {
        Throwable cause = ignored;
        if (ignored instanceof java.lang.reflect.InvocationTargetException
            && ignored.getCause () != null)
          cause = ignored.getCause ();
        android.util.Log.i ("WAP", "quote load failed: " + cause);
        // fall back to the minimal quoted message
      }
    }
    return buildQuoted (cl, jid, keyId, session);
  }

  static Object buildQuoted (
    ClassLoader cl, String rawJid, String keyId, String session
  ) throws Exception {
    Names n = names ();
    long rowId = WaDb.messageRowId (rawJid, keyId, session);
    boolean fromMe = false;
    int type = 0;
    long timestamp = System.currentTimeMillis ();
    String text = null;
    if (rowId > 0) {
      WaDb.QuotedRow row = WaDb.quotedRow (rowId, session);
      if (row != null) {
        fromMe = row.fromMe;
        type = row.type;
        timestamp = row.timestamp;
        text = row.text;
      }
    }
    Object jid = jid (rawJid, cl);
    if (jid == null)
      return null;
    Object key = messageKey (jid, keyId, fromMe, cl);
    Object msg = textMessage (key, type, timestamp, cl);
    setField (msg, n.fSenderJid, jid, cl);
    if (rowId > 0)
      setField (msg, n.fRowId, rowId, cl);
    if (text != null && !text.isEmpty ()) {
      cls (n.fMessage, cl)
        .getMethod (n.mTextSet, String.class)
        .invoke (msg, text);
    }
    return msg;
  }

  // ---- feature flag ----

  static final class FeatureFlag {
    final Method method;
    final Class<?> enumClass;
    final String smali;
    final boolean dynamic;

    FeatureFlag (
      Method method, Class<?> enumClass, String smali, boolean dynamic
    ) {
      this.method = method;
      this.enumClass = enumClass;
      this.smali = smali;
      this.dynamic = dynamic;
    }
  }

  static FeatureFlag featureFlag (ClassLoader cl) {
    Names n = names ();
    try {
      Class<?> impl = cls (n.featureFlagImpl, cl);
      Class<?> en = cls (n.featureFlagEnum, cl);
      Method m = findMethod (impl, n.mFeatureFlag, en);
      if (m == null)
        return null;
      featureFlagSmali = defaultSmali ();
      return new FeatureFlag (m, en, featureFlagSmali, source.equals ("dex"));
    } catch (Throwable t) {
      return null;
    }
  }

  private static Method findMethod (Class<?> c, String name, Class<?> param) {
    for (Class<?> k = c; k != null; k = k.getSuperclass ()) {
      for (Method m : k.getDeclaredMethods ()) {
        if (!m.getName ().equals (name))
          continue;
        if (m.getReturnType () != boolean.class)
          continue;
        Class<?>[] p = m.getParameterTypes ();
        if (p.length == 1 && p[0] == param)
          return m;
      }
    }
    return null;
  }
}
