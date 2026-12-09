package ari.wap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Single source of truth for every obfuscated WhatsApp name the bridge uses:
// the tables of verified builds, and the shapes that find the same names in any
// other build.
//
// Names are reused for unrelated classes every build, so they are matched by
// shape, not by name.
final class Names {
  // ---- version ----
  final String version;  // "2.26.48.10"
  final int versionCode; // 2264810

  // ---- classes ----
  final String serviceLocatorImpl; // X.00C
  final String appComponent;       // X.05m
  final String componentInterface; // X.05l
  final String mainFactory;        // X.5Yn
  final String quoteFactory;   // X.5QM (factory that instantiates quoteLoader)
  final String mediaStore;     // X.GO4 (shared_media_ids store)
  final String mediaAuthority; // com.whatsapp.provider.media
  final String jid;            // X.0CA
  final String jidParser;      // X.0CI
  final String messageKey;     // X.1Ye
  final String fMessage;       // X.19o
  final String textFMessage;   // X.19q
  final String textMessage;    // X.1Z8 (concrete text message)
  final String
    quoteMessage; // X.7V3 (concrete X.1a5 subclass used by the quote builder)
  final String reactionSender;    // X.6od
  final String imageSender;       // X.7Y7
  final String documentSender;    // X.8hY
  final String mediaSendParams;   // X.8jo
  final String mediaParams;       // X.9dL
  final String bpH;               // X.8Zf
  final String textSender;        // X.5j3
  final String textSendContext;   // X.6mp
  final String quoteBuilder;      // X.1Vj
  final String sendMethod;        // X.0WF
  final String messageLoader;     // X.5Yk
  final String messageStore;      // X.0UB
  final String quoteLoader;       // X.6bV
  final String quoteBundleParser; // X.6Zm
  final String featureFlagImpl;   // X.0my
  final String featureFlagEnum;   // X.14T

  // ---- methods ----
  final String mLocator;       // A00
  final String mJidParse;      // A01
  final String mReaction;      // A02
  final String mImageSend;     // A01 (was A02)
  final String mDocSend;       // A00
  final String mTextSend;      // A01
  final String mQuoteLoad;     // A00
  final String mQuoteBuild;    // A00
  final String mSend;          // A03
  final String mMessageLoad;   // A0Z
  final String mFeatureFlag;   // BPl
  final String mTextSet;       // A0g
  final String mComponentGet;  // get
  final String mServiceGet;    // A02 (service locator -> Object)
  final String mMediaRegister; // A01 (store insert)

  // ---- fields ----
  final String fSenderJid; // A0h
  final String fRowId;     // A0k

  // ---- provider ids ----
  final int idReaction;    // 0x10745
  final int idImage;       // 0x14050
  final int idDocument;    // 0x14051
  final int idQuoteLoader; // 0x10366
  final int idText;        // 0x107e1
  final int idMediaStore;  // 0x14326

  // ---- shapes ----
  final int imageSendParams; // 19
  final int docSendParams;   // 23
  final int textSendParams;  // 24

  // ---- document sender arg indices (these moved in 2.26.48.10) ----
  final int docQuoted;     // 4
  final int docCaption;    // 14
  final int docRecipients; // 17
  final int docEmptyList;  // 18
  final int docMediaCount; // 20
  final int docViewOnce;   // 21
  final int docFalse;      // 22

  // ---- image sender arg indices ----
  final int imgParams;     // 3
  final int imgCaption;    // 10
  final int imgRecipients; // 11
  final int imgEmptyList;  // 12
  final int imgInt14;      // 14
  final int imgMediaCount; // 15
  final int imgViewOnce;   // 16
  final int imgFalse1;     // 17
  final int imgFalse2;     // 18

  // ---- text sender arg indices ----
  final int txtContext;    // 0
  final int txtQuoted;     // 1
  final int txtSender;     // 9
  final int txtText;       // 15
  final int txtRecipients; // 16
  final int txtInt18;      // 18
  final int txtInt19;      // 19
  final int txtFalse20;    // 20
  final int txtFalse21;    // 21
  final int txtFalse22;    // 22
  final int txtFalse23;    // 23

  private Names (Builder b) {
    version = b.version;
    versionCode = b.versionCode;
    serviceLocatorImpl = b.serviceLocatorImpl;
    appComponent = b.appComponent;
    componentInterface = b.componentInterface;
    mainFactory = b.mainFactory;
    quoteFactory = b.quoteFactory;
    mediaStore = b.mediaStore;
    mediaAuthority = b.mediaAuthority;
    jid = b.jid;
    jidParser = b.jidParser;
    messageKey = b.messageKey;
    fMessage = b.fMessage;
    textFMessage = b.textFMessage;
    textMessage = b.textMessage;
    quoteMessage = b.quoteMessage;
    reactionSender = b.reactionSender;
    imageSender = b.imageSender;
    documentSender = b.documentSender;
    mediaSendParams = b.mediaSendParams;
    mediaParams = b.mediaParams;
    bpH = b.bpH;
    textSender = b.textSender;
    textSendContext = b.textSendContext;
    quoteBuilder = b.quoteBuilder;
    sendMethod = b.sendMethod;
    messageLoader = b.messageLoader;
    messageStore = b.messageStore;
    quoteLoader = b.quoteLoader;
    quoteBundleParser = b.quoteBundleParser;
    featureFlagImpl = b.featureFlagImpl;
    featureFlagEnum = b.featureFlagEnum;
    mLocator = b.mLocator;
    mJidParse = b.mJidParse;
    mReaction = b.mReaction;
    mImageSend = b.mImageSend;
    mDocSend = b.mDocSend;
    mTextSend = b.mTextSend;
    mQuoteLoad = b.mQuoteLoad;
    mQuoteBuild = b.mQuoteBuild;
    mSend = b.mSend;
    mMessageLoad = b.mMessageLoad;
    mFeatureFlag = b.mFeatureFlag;
    mTextSet = b.mTextSet;
    mComponentGet = b.mComponentGet;
    mServiceGet = b.mServiceGet;
    mMediaRegister = b.mMediaRegister;
    fSenderJid = b.fSenderJid;
    fRowId = b.fRowId;
    idReaction = b.idReaction;
    idImage = b.idImage;
    idDocument = b.idDocument;
    idQuoteLoader = b.idQuoteLoader;
    idText = b.idText;
    idMediaStore = b.idMediaStore;
    imageSendParams = b.imageSendParams;
    docSendParams = b.docSendParams;
    textSendParams = b.textSendParams;
    docQuoted = b.docQuoted;
    docCaption = b.docCaption;
    docRecipients = b.docRecipients;
    docEmptyList = b.docEmptyList;
    docMediaCount = b.docMediaCount;
    docViewOnce = b.docViewOnce;
    docFalse = b.docFalse;
    imgParams = b.imgParams;
    imgCaption = b.imgCaption;
    imgRecipients = b.imgRecipients;
    imgEmptyList = b.imgEmptyList;
    imgInt14 = b.imgInt14;
    imgMediaCount = b.imgMediaCount;
    imgViewOnce = b.imgViewOnce;
    imgFalse1 = b.imgFalse1;
    imgFalse2 = b.imgFalse2;
    txtContext = b.txtContext;
    txtQuoted = b.txtQuoted;
    txtSender = b.txtSender;
    txtText = b.txtText;
    txtRecipients = b.txtRecipients;
    txtInt18 = b.txtInt18;
    txtInt19 = b.txtInt19;
    txtFalse20 = b.txtFalse20;
    txtFalse21 = b.txtFalse21;
    txtFalse22 = b.txtFalse22;
    txtFalse23 = b.txtFalse23;
  }

  // ---- builder ----

  static final class Builder {
    final String version;
    final int versionCode;

    String serviceLocatorImpl;
    String appComponent, componentInterface, mainFactory, quoteFactory;
    String mediaStore, mediaAuthority;
    String jid, jidParser, messageKey, fMessage, textFMessage;
    String textMessage;
    String quoteMessage;
    String reactionSender, imageSender, documentSender;
    String mediaSendParams, mediaParams, bpH;
    String textSender, textSendContext, quoteBuilder, sendMethod;
    String messageLoader, messageStore, quoteLoader, quoteBundleParser;
    String featureFlagImpl, featureFlagEnum;
    String mLocator, mJidParse, mReaction, mImageSend, mDocSend;
    String mTextSend, mQuoteLoad, mQuoteBuild, mSend, mMessageLoad;
    String mFeatureFlag, mTextSet, mComponentGet;
    String mServiceGet, mMediaRegister;
    String fSenderJid, fRowId;
    int idReaction, idImage, idDocument, idQuoteLoader, idText;
    int idMediaStore;
    int imageSendParams, docSendParams, textSendParams;
    int docQuoted, docCaption, docRecipients, docEmptyList;
    int docMediaCount, docViewOnce, docFalse;
    int imgParams, imgCaption, imgRecipients, imgEmptyList;
    int imgInt14, imgMediaCount, imgViewOnce, imgFalse1, imgFalse2;
    int txtContext, txtQuoted, txtSender, txtText, txtRecipients;
    int txtInt18, txtInt19, txtFalse20, txtFalse21, txtFalse22, txtFalse23;

    Builder (String version) {
      this.version = version;
      this.versionCode = parseVersion (version);
    }

    Builder serviceLocatorImpl (String v) {
      serviceLocatorImpl = v;
      return this;
    }
    Builder appComponent (String v) {
      appComponent = v;
      return this;
    }
    Builder componentInterface (String v) {
      componentInterface = v;
      return this;
    }
    Builder mainFactory (String v) {
      mainFactory = v;
      return this;
    }
    Builder quoteFactory (String v) {
      quoteFactory = v;
      return this;
    }
    Builder mediaStore (String v) {
      mediaStore = v;
      return this;
    }
    Builder mediaAuthority (String v) {
      mediaAuthority = v;
      return this;
    }
    Builder jid (String v) {
      jid = v;
      return this;
    }
    Builder jidParser (String v) {
      jidParser = v;
      return this;
    }
    Builder messageKey (String v) {
      messageKey = v;
      return this;
    }
    Builder fMessage (String v) {
      fMessage = v;
      return this;
    }
    Builder textFMessage (String v) {
      textFMessage = v;
      return this;
    }
    Builder textMessage (String v) {
      textMessage = v;
      return this;
    }
    Builder quoteMessage (String v) {
      quoteMessage = v;
      return this;
    }
    Builder reactionSender (String v) {
      reactionSender = v;
      return this;
    }
    Builder imageSender (String v) {
      imageSender = v;
      return this;
    }
    Builder documentSender (String v) {
      documentSender = v;
      return this;
    }
    Builder mediaSendParams (String v) {
      mediaSendParams = v;
      return this;
    }
    Builder mediaParams (String v) {
      mediaParams = v;
      return this;
    }
    Builder bpH (String v) {
      bpH = v;
      return this;
    }
    Builder textSender (String v) {
      textSender = v;
      return this;
    }
    Builder textSendContext (String v) {
      textSendContext = v;
      return this;
    }
    Builder quoteBuilder (String v) {
      quoteBuilder = v;
      return this;
    }
    Builder sendMethod (String v) {
      sendMethod = v;
      return this;
    }
    Builder messageLoader (String v) {
      messageLoader = v;
      return this;
    }
    Builder messageStore (String v) {
      messageStore = v;
      return this;
    }
    Builder quoteLoader (String v) {
      quoteLoader = v;
      return this;
    }
    Builder quoteBundleParser (String v) {
      quoteBundleParser = v;
      return this;
    }
    Builder featureFlagImpl (String v) {
      featureFlagImpl = v;
      return this;
    }
    Builder featureFlagEnum (String v) {
      featureFlagEnum = v;
      return this;
    }
    Builder mLocator (String v) {
      mLocator = v;
      return this;
    }
    Builder mJidParse (String v) {
      mJidParse = v;
      return this;
    }
    Builder mReaction (String v) {
      mReaction = v;
      return this;
    }
    Builder mImageSend (String v) {
      mImageSend = v;
      return this;
    }
    Builder mDocSend (String v) {
      mDocSend = v;
      return this;
    }
    Builder mTextSend (String v) {
      mTextSend = v;
      return this;
    }
    Builder mQuoteLoad (String v) {
      mQuoteLoad = v;
      return this;
    }
    Builder mQuoteBuild (String v) {
      mQuoteBuild = v;
      return this;
    }
    Builder mSend (String v) {
      mSend = v;
      return this;
    }
    Builder mMessageLoad (String v) {
      mMessageLoad = v;
      return this;
    }
    Builder mFeatureFlag (String v) {
      mFeatureFlag = v;
      return this;
    }
    Builder mTextSet (String v) {
      mTextSet = v;
      return this;
    }
    Builder mComponentGet (String v) {
      mComponentGet = v;
      return this;
    }
    Builder mServiceGet (String v) {
      mServiceGet = v;
      return this;
    }
    Builder mMediaRegister (String v) {
      mMediaRegister = v;
      return this;
    }
    Builder fSenderJid (String v) {
      fSenderJid = v;
      return this;
    }
    Builder fRowId (String v) {
      fRowId = v;
      return this;
    }
    Builder idReaction (int v) {
      idReaction = v;
      return this;
    }
    Builder idImage (int v) {
      idImage = v;
      return this;
    }
    Builder idDocument (int v) {
      idDocument = v;
      return this;
    }
    Builder idQuoteLoader (int v) {
      idQuoteLoader = v;
      return this;
    }
    Builder idText (int v) {
      idText = v;
      return this;
    }
    Builder idMediaStore (int v) {
      idMediaStore = v;
      return this;
    }
    Builder imageSendParams (int v) {
      imageSendParams = v;
      return this;
    }
    Builder docSendParams (int v) {
      docSendParams = v;
      return this;
    }
    Builder textSendParams (int v) {
      textSendParams = v;
      return this;
    }
    Builder docQuoted (int v) {
      docQuoted = v;
      return this;
    }
    Builder docCaption (int v) {
      docCaption = v;
      return this;
    }
    Builder docRecipients (int v) {
      docRecipients = v;
      return this;
    }
    Builder docEmptyList (int v) {
      docEmptyList = v;
      return this;
    }
    Builder docMediaCount (int v) {
      docMediaCount = v;
      return this;
    }
    Builder docViewOnce (int v) {
      docViewOnce = v;
      return this;
    }
    Builder docFalse (int v) {
      docFalse = v;
      return this;
    }
    Builder imgParams (int v) {
      imgParams = v;
      return this;
    }
    Builder imgCaption (int v) {
      imgCaption = v;
      return this;
    }
    Builder imgRecipients (int v) {
      imgRecipients = v;
      return this;
    }
    Builder imgEmptyList (int v) {
      imgEmptyList = v;
      return this;
    }
    Builder imgInt14 (int v) {
      imgInt14 = v;
      return this;
    }
    Builder imgMediaCount (int v) {
      imgMediaCount = v;
      return this;
    }
    Builder imgViewOnce (int v) {
      imgViewOnce = v;
      return this;
    }
    Builder imgFalse1 (int v) {
      imgFalse1 = v;
      return this;
    }
    Builder imgFalse2 (int v) {
      imgFalse2 = v;
      return this;
    }
    Builder txtContext (int v) {
      txtContext = v;
      return this;
    }
    Builder txtQuoted (int v) {
      txtQuoted = v;
      return this;
    }
    Builder txtSender (int v) {
      txtSender = v;
      return this;
    }
    Builder txtText (int v) {
      txtText = v;
      return this;
    }
    Builder txtRecipients (int v) {
      txtRecipients = v;
      return this;
    }
    Builder txtInt18 (int v) {
      txtInt18 = v;
      return this;
    }
    Builder txtInt19 (int v) {
      txtInt19 = v;
      return this;
    }
    Builder txtFalse20 (int v) {
      txtFalse20 = v;
      return this;
    }
    Builder txtFalse21 (int v) {
      txtFalse21 = v;
      return this;
    }
    Builder txtFalse22 (int v) {
      txtFalse22 = v;
      return this;
    }
    Builder txtFalse23 (int v) {
      txtFalse23 = v;
      return this;
    }

    Names build () {
      return new Names (this);
    }
  }

  // ---- registry (verified builds; any other one is searched with Dex) ----

  static final Names[] VERSIONS = {v2264710 (), v2264810 ()};

  // exact match only: names are reused for unrelated classes every build, so
  // a neighbouring table would load the wrong ones
  static Names forVersion (int code) {
    for (Names n : VERSIONS) {
      if (n.versionCode == code)
        return n;
    }
    return null;
  }

  // ---- map form, keyed by field name (the cache and the Dex search) ----

  static Names from (String version, Map<String, String> values) {
    Builder b = new Builder (version);
    for (java.lang.reflect.Field f : Builder.class.getDeclaredFields ()) {
      String v = values.get (f.getName ());
      if (v == null || java.lang.reflect.Modifier.isFinal (f.getModifiers ()))
        continue;
      try {
        f.setAccessible (true);
        f.set (
          b, f.getType () == int.class ? (Object) Integer.parseInt (v) : v
        );
      } catch (IllegalAccessException e) {
        throw new AssertionError (e);
      }
    }
    return b.build ();
  }

  // only the keys the Builder knows, so version and versionCode are left out
  Map<String, String> toMap () {
    Map<String, String> out = new LinkedHashMap<> ();
    for (java.lang.reflect.Field f : Builder.class.getDeclaredFields ()) {
      if (java.lang.reflect.Modifier.isFinal (f.getModifiers ()))
        continue;
      try {
        java.lang.reflect.Field own =
          Names.class.getDeclaredField (f.getName ());
        own.setAccessible (true);
        Object v = own.get (this);
        if (v != null)
          out.put (f.getName (), v.toString ());
      } catch (ReflectiveOperationException e) {
        throw new AssertionError (e);
      }
    }
    return out;
  }

  // "2.26.48.10" -> 2264810; -1 when unparseable.
  static int parseVersion (String name) {
    if (name == null)
      return -1;
    String[] p = name.split ("\\.");
    if (p.length < 4)
      return -1;
    try {
      return Integer.parseInt (p[0]) * 1000000 + Integer.parseInt (p[1]) * 10000
    + Integer.parseInt (p[2]) * 100 + Integer.parseInt (p[3]);
    } catch (NumberFormatException e) {
      return -1;
    }
  }

  // ---- the same names found by shape, for builds with no table ----

  static final class Found {
    final Map<String, String> values = new LinkedHashMap<> ();
    // name to why: how many candidates, or what it was waiting for
    final Map<String, String> missing = new LinkedHashMap<> ();
    final List<String> warnings = new ArrayList<> ();
  }

  static Found search (Dex dex) {
    return new Search (dex).run ();
  }

  private static final class Needs extends RuntimeException {
    Needs (String key) {
      super (key, null, false, false);
    }
  }

  private static final class Search {
    private static final String STRING = "Ljava/lang/String;";
    private static final String OBJECT = "Ljava/lang/Object;";
    private static final String LIST = "Ljava/util/List;";
    private static final String URI = "Landroid/net/Uri;";
    private static final String CONTEXT = "Landroid/content/Context;";
    private static final String INTENT = "Landroid/content/Intent;";
    private static final String JID = "Lcom/whatsapp/infra/core/jid/Jid;";

    // log lines and toString pieces that survive obfuscation
    private static final String S_STORE =
      "SharedMediaIdsStore/getSharedFileByUUID";
    private static final String S_KEY = "Key(id=";
    private static final String S_MESSAGE =
      "FMessage/getSenderUserJid/SenderJid is NULL";
    private static final String S_PARAMS =
      "FMessageMediaToSendProperties(quotedMessage=";
    private static final String S_IMAGE = "SendMedia/sendMedia";
    private static final String S_DOCUMENT =
      "DocumentSender/sendDocumentAsync/jids: ";
    private static final String S_TEXT =
      "UserActionsTextMessageSending/userActionSendTextMessages";
    private static final String S_QUOTE =
      "FMessageFactory/cloneQuotedMessage Message";
    private static final String S_SEND = "SendMessageMethods/sending message: ";
    private static final String S_DB =
      "FMessageDatabase/getAvailableMessageFromDatabase/key";
    // the non-deprecated quote loader reads available_message_view
    private static final String S_QUOTE_DB = "GET_AVAILABLE_INSTANT_BY_ROW_ID";
    private static final String S_BUNDLE = "extra_quoted_message_bundle";
    private static final String S_FLAG = "APP_THEMES";
    private static final String S_SHA = "SHA-256";
    private static final String S_DISPATCH =
      "Method Switch Binding Exception: ";
    private static final String S_ROW = "message_row_id";

    // not obfuscated; each calls the feature flag exactly three times
    private static final String[] FLAG_CALLERS = {
      "Lcom/whatsapp/aura/main/AppThemesActivity;",
      "Lcom/whatsapp/aura/main/AppIconsActivity;",
      "Lcom/whatsapp/aura/ringtones/ui/RingtonePickerActivity;"
    };

    private final Dex dex;
    private final Found out = new Found ();
    // descriptors and plain values found so far
    private final Map<String, String> got = new LinkedHashMap<> ();
    private Map<String, List<Dex.Method>> strings;

    Search (Dex dex) {
      this.dex = dex;
    }

    private interface Rule {
      Collection<String> candidates ();
    }

    private interface Step {
      void run ();
    }

    private String get (String key) {
      String v = got.get (key);
      if (v == null)
        throw new Needs (key);
      return v;
    }

    private Dex.Cls cls (String key) {
      Dex.Cls c = dex.cls (get (key));
      if (c == null)
        throw new Needs (key);
      return c;
    }

    // accepted only when exactly one candidate is left
    private void find (String key, Rule rule) {
      try {
        Set<String> c = new LinkedHashSet<> (rule.candidates ());
        if (c.size () == 1) {
          String v = c.iterator ().next ();
          got.put (key, v);
          boolean desc = v.startsWith ("L") && v.endsWith (";");
          out.values.put (
            key, desc ? v.substring (1, v.length () - 1).replace ('/', '.') : v
          );
        } else {
          out.missing.put (key, c.size () + " candidates");
        }
      } catch (Needs n) {
        out.missing.put (key, "needs " + n.getMessage ());
      } catch (Throwable t) {
        out.missing.put (key, t.getClass ().getSimpleName ());
      }
    }

    // a step that fills several keys at once
    private void step (Step step, String... keys) {
      String why = "not found";
      try {
        step.run ();
      } catch (Needs n) {
        why = "needs " + n.getMessage ();
      } catch (Throwable t) {
        why = t.getClass ().getSimpleName ();
      }
      for (String key : keys) {
        if (!out.values.containsKey (key))
          out.missing.put (key, why);
      }
    }

    private void put (String key, int value) {
      got.put (key, Integer.toString (value));
      out.values.put (key, Integer.toString (value));
    }

    private Set<String> using (String s) {
      Set<String> owners = new LinkedHashSet<> ();
      for (Dex.Method m : strings.get (s)) owners.add (m.owner);
      return owners;
    }

    private static Set<String> both (Set<String> a, Set<String> b) {
      Set<String> c = new LinkedHashSet<> (a);
      c.retainAll (b);
      return c;
    }

    private interface Test {
      boolean ok (Dex.Method m);
    }

    private static List<Dex.Method> methods (Dex.Cls c, Test test) {
      List<Dex.Method> found = new ArrayList<> ();
      for (Dex.Method m : c.methods) {
        if (test.ok (m))
          found.add (m);
      }
      return found;
    }

    private void method (String key, String owner, Test test) {
      find (key, () -> {
        List<String> names = new ArrayList<> ();
        for (Dex.Method m : methods (cls (owner), test)) names.add (m.name);
        return names;
      });
    }

    private List<String> filter (
      Set<String> in, java.util.function.Predicate<Dex.Cls> p
    ) {
      List<String> found = new ArrayList<> ();
      for (String d : in) {
        Dex.Cls c = dex.cls (d);
        if (c != null && p.test (c))
          found.add (d);
      }
      return found;
    }

    Found run () {
      strings = dex.usingStrings (Arrays.asList (
        S_STORE,
        S_KEY,
        S_MESSAGE,
        S_PARAMS,
        S_IMAGE,
        S_DOCUMENT,
        S_TEXT,
        S_QUOTE,
        S_SEND,
        S_DB,
        S_QUOTE_DB,
        S_BUNDLE,
        S_FLAG,
        S_SHA,
        S_DISPATCH,
        S_ROW
      ));
      out.values.put ("mediaAuthority", "com.whatsapp.provider.media");
      messages ();
      injection ();
      senders ();
      flag ();
      ids ();
      fields ();
      out.warnings.addAll (dex.warnings);
      return out;
    }

    private void messages () {
      find ("mediaStore", () -> using (S_STORE));
      method (
        "mMediaRegister",
        "mediaStore",
        m -> m.takes ("V", STRING, STRING, STRING, STRING)
      );
      find ("messageKey", () -> using (S_KEY));
      find ("jid", () -> {
        List<String> found = new ArrayList<> ();
        for (Dex.Method m : cls ("messageKey").methods) {
          if (m.name.equals ("<init>") && m.params.size () == 3
              && m.params.get (1).equals (STRING)
              && m.params.get (2).equals ("Z"))
            found.add (m.params.get (0));
        }
        return found;
      });
      find (
        "jidParser",
        ()
          -> filter (
            dex.declaring (get ("jid"), STRING),
            c
            -> methods (c, m -> m.takes (get ("jid"), STRING)).size () == 2
                 && methods (
                      c,
                      m
                      -> m.takes (get ("jid"), JID)
                           && m.is (Dex.STATIC | Dex.FINAL)
                    )
                        .size ()
                      == 1
          )
      );
      method (
        "mJidParse",
        "jidParser",
        m -> m.takes (get ("jid"), STRING) && m.is (Dex.STATIC)
      );
      find ("fMessage", () -> using (S_MESSAGE));
      find (
        "textFMessage",
        ()
          -> filter (
            both (
              dex.declaring ("V", get ("messageKey"), "I", "J"), using (S_SHA)
            ),
            c -> c.superName.equals (get ("fMessage"))
          )
      );
      find ("mTextSet", () -> {
        List<String> names = new ArrayList<> ();
        for (Dex.Method m : cls ("fMessage").methods) {
          if (m.takes ("V", STRING) && m.is (Dex.PUBLIC)
              && dex.code (m).stream ().anyMatch (Dex.Insn::isInstancePut))
            names.add (m.name);
        }
        return names;
      });
      find ("messageStore", () -> using (S_DB));
      find ("quoteBuilder", () -> using (S_QUOTE));
      method (
        "mQuoteBuild",
        "quoteBuilder",
        m -> m.takes ("V", get ("fMessage"), get ("fMessage"))
      );
      find ("sendMethod", () -> using (S_SEND));
      method ("mSend", "sendMethod", m -> {
        int n = m.params.size ();
        return n >= 5 && m.ret.equals ("V")
     && m.params.get (0).equals (get ("fMessage"))
     && m.params.subList (n - 4, n).equals (
       Arrays.asList ("Ljava/lang/Integer;", "Ljava/lang/Runnable;", "Z", "Z")
     );
      });
      find ("quoteLoader", () -> {
        // prefer the loader that reads available_message_view; the deprecated
        // two-method loader returns a generic message class
        Set<String> byDb = using (S_QUOTE_DB);
        if (!byDb.isEmpty ())
          return byDb;
        return filter (
          dex.declaring (get ("fMessage"), "J"),
          c -> c.methods.size () == 2 && c.superName.equals (OBJECT)
        );
      });
      method (
        "mQuoteLoad", "quoteLoader", m -> m.takes (get ("fMessage"), "J")
      );
      find ("messageLoader", () -> {
        List<String> all = filter (
          dex.declaring (get ("fMessage"), get ("messageStore"), "J"), c -> true
        );
        if (all.size () < 2)
          return all;
        // merged helper classes can carry copies of the same method; any copy
        // will do, preferring the name the tables use
        Set<List<String>> bodies = new LinkedHashSet<> ();
        String preferred = all.get (0);
        for (String d : all) {
          Dex.Method m =
            dex.cls (d).method (get ("fMessage"), get ("messageStore"), "J");
          List<String> refs = new ArrayList<> ();
          for (Dex.Insn i : dex.code (m)) {
            if (i.ref != null)
              refs.add (i.ref);
          }
          bodies.add (refs);
          if (m.name.equals ("A0Z"))
            preferred = d;
        }
        return bodies.size () == 1 ? Arrays.asList (preferred) : all;
      });
      method (
        "mMessageLoad",
        "messageLoader",
        m -> m.takes (get ("fMessage"), get ("messageStore"), "J")
      );
      find (
        "quoteBundleParser",
        () -> both (using (S_BUNDLE), dex.declaring (get ("fMessage"), INTENT))
      );
    }

    // the dependency injection layer: locators, component and factories
    private void injection () {
      // static ones: unrelated registries have the same pair as instance
      // methods
      find (
        "serviceLocatorImpl",
        ()
          -> filter (
            both (
              dex.declaring ("Ljava/util/Map;", "I"),
              dex.declaring ("Ljava/util/Set;", "I")
            ),
            c
            -> methods (
                 c,
                 m
                 -> m.is (Dex.STATIC) && m.params.equals (Arrays.asList ("I"))
                      && (m.ret.equals ("Ljava/util/Map;") || m.ret.equals ("Ljava/util/Set;"))
               )
                   .size ()
                 == 2
          )
      );
      method (
        "mServiceGet",
        "serviceLocatorImpl",
        m -> m.takes (OBJECT, "I") && m.is (Dex.STATIC)
      );
      // the one handing out a lazy provider
      method ("mLocator", "serviceLocatorImpl", m -> {
        Dex.Cls r = m.params.equals (Arrays.asList ("I")) && m.is (Dex.STATIC)
                    ? dex.cls (m.ret)
                    : null;
        return r != null
     && !methods (r, x -> x.name.equals ("isInitialized") && x.takes ("Z"))
           .isEmpty ();
      });
      find (
        "appComponent",
        ()
          -> filter (
            dex.declaringNamed ("get"),
            c
            -> !methods (
              c,
              m
              -> m.name.equals ("get") && m.is (Dex.STATIC)
                   && m.takes (c.name, CONTEXT)
            )
              .isEmpty ()
          )
      );
      method (
        "mComponentGet",
        "appComponent",
        m -> m.is (Dex.STATIC) && m.takes (get ("appComponent"), CONTEXT)
      );
      find ("componentInterface", () -> cls ("appComponent").interfaces);
    }

    private Set<String> factories () {
      return dex.declaring (OBJECT, "I", get ("componentInterface"), OBJECT);
    }

    private void senders () {
      find ("imageSender", () -> using (S_IMAGE));
      find (
        "documentSender",
        ()
          -> filter (
            using (S_DOCUMENT),
            c
            -> !methods (
              c,
              m
              -> m.ret.equals ("V") && !m.params.isEmpty ()
                   && m.params.get (0).equals (URI)
            )
              .isEmpty ()
          )
      );
      find ("textSender", () -> using (S_TEXT));
      find ("textMessage", () -> {
        List<String> rets = new ArrayList<> ();
        for (Dex.Method m : cls ("textSender").methods) rets.add (m.ret);
        return filter (
          new LinkedHashSet<> (rets), c -> c.superName.equals (get ("fMessage"))
        );
      });
      // the quote builder creates a concrete X.1a5 subclass for the quote; the
      // loader can return an image class, which the builder cannot cast
      find ("quoteMessage", () -> {
        Dex.Method m =
          cls ("quoteBuilder").method ("V", get ("fMessage"), get ("fMessage"));
        if (m == null)
          return new ArrayList<> ();
        List<String> found = new ArrayList<> ();
        for (Dex.Insn i : dex.code (m)) {
          if (!i.isNew () || i.ref == null)
            continue;
          Dex.Cls c = dex.cls (i.ref);
          if (c == null || (c.flags & Dex.ABSTRACT) != 0)
            continue;
          if (hasCtor (c, get ("messageKey"), "I", "J"))
            found.add (i.ref);
        }
        return found.isEmpty () ? found : Arrays.asList (found.get (0));
      });
      find ("mediaSendParams", () -> using (S_PARAMS));
      step (() -> {
        for (Dex.Method m : cls ("mediaSendParams").methods) {
          if (m.name.equals ("<init>") && m.params.size () == 10) {
            find ("mediaParams", () -> Arrays.asList (m.params.get (1)));
            find ("bpH", () -> Arrays.asList (m.params.get (2)));
          }
        }
      }, "mediaParams", "bpH");
      find (
        "reactionSender",
        ()
          -> both (
            dex.declaring ("Z", get ("fMessage"), STRING, "Z"),
            dex.declaring ("V", get ("messageKey"), STRING)
          )
      );
      method (
        "mReaction",
        "reactionSender",
        m -> m.takes ("Z", get ("fMessage"), STRING, "Z")
      );

      // argument indices come from the parameter types and their order
      step (
        ()
          -> {
          String params = get ("mediaSendParams");
          Dex.Method m = only (
            cls ("imageSender"),
            x
            -> !x.params.isEmpty () && x.params.get (0).equals (URI)
                 && x.params.contains (params)
          );
          put ("imageSendParams", m.params.size ());
          at (m, "imgParams", params, 0);
          at (m, "imgCaption", STRING, 0);
          at (m, "imgRecipients", LIST, 0);
          at (m, "imgEmptyList", LIST, 1);
          at (m, "imgInt14", "I", 0);
          at (m, "imgMediaCount", "I", 1);
          at (m, "imgViewOnce", "Z", 0);
          at (m, "imgFalse1", "Z", 1);
          at (m, "imgFalse2", "Z", 2);
          find ("mImageSend", () -> Arrays.asList (m.name));
        },
        "mImageSend",
        "imageSendParams",
        "imgParams",
        "imgCaption",
        "imgRecipients",
        "imgEmptyList",
        "imgInt14",
        "imgMediaCount",
        "imgViewOnce",
        "imgFalse1",
        "imgFalse2"
      );
      step (
        ()
          -> {
          String message = get ("fMessage");
          Dex.Method m = only (
            cls ("documentSender"),
            x
            -> x.ret.equals ("V") && !x.params.isEmpty ()
                 && x.params.get (0).equals (URI) && x.params.contains (message)
          );
          put ("docSendParams", m.params.size ());
          at (m, "docQuoted", message, 0);
          at (m, "docCaption", STRING, 0);
          at (m, "docRecipients", LIST, 0);
          at (m, "docEmptyList", LIST, 1);
          at (m, "docMediaCount", "I", 0);
          at (m, "docViewOnce", "Z", 0);
          at (m, "docFalse", "Z", 1);
          find ("mDocSend", () -> Arrays.asList (m.name));
        },
        "mDocSend",
        "docSendParams",
        "docQuoted",
        "docCaption",
        "docRecipients",
        "docEmptyList",
        "docMediaCount",
        "docViewOnce",
        "docFalse"
      );
      step (
        ()
          -> {
          String self = get ("textSender");
          String message = get ("fMessage");
          Dex.Method m = only (
            cls ("textSender"),
            x
            -> x.ret.equals (LIST) && x.is (Dex.STATIC)
                 && x.params.contains (self) && x.params.contains (message)
                 && x.params.contains (STRING)
          );
          find ("textSendContext", () -> Arrays.asList (m.params.get (0)));
          put ("textSendParams", m.params.size ());
          at (m, "txtContext", m.params.get (0), 0);
          at (m, "txtQuoted", message, 0);
          at (m, "txtSender", self, 0);
          at (m, "txtText", STRING, 0);
          at (m, "txtRecipients", LIST, 0);
          at (m, "txtInt18", "I", 0);
          at (m, "txtInt19", "I", 1);
          at (m, "txtFalse20", "Z", 0);
          at (m, "txtFalse21", "Z", 1);
          at (m, "txtFalse22", "Z", 2);
          at (m, "txtFalse23", "Z", 3);
          find ("mTextSend", () -> Arrays.asList (m.name));
        },
        "mTextSend",
        "textSendContext",
        "textSendParams",
        "txtContext",
        "txtQuoted",
        "txtSender",
        "txtText",
        "txtRecipients",
        "txtInt18",
        "txtInt19",
        "txtFalse20",
        "txtFalse21",
        "txtFalse22",
        "txtFalse23"
      );
    }

    private boolean hasCtor (Dex.Cls c, String... params) {
      for (Dex.Cls k = c; k != null; k = dex.cls (k.superName)) {
        for (Dex.Method m : k.methods) {
          if (m.name.equals ("<init>")
              && m.params.equals (Arrays.asList (params)))
            return true;
        }
      }
      return false;
    }

    private static Dex.Method only (Dex.Cls c, Test test) {
      List<Dex.Method> found = methods (c, test);
      if (found.size () != 1)
        throw new IllegalStateException ();
      return found.get (0);
    }

    // the index of the nth parameter of this type
    private void at (Dex.Method m, String key, String type, int nth) {
      for (int i = 0; i < m.params.size (); i++) {
        if (m.params.get (i).equals (type) && nth-- == 0) {
          put (key, i);
          return;
        }
      }
      throw new IllegalStateException ();
    }

    private void flag () {
      find (
        "featureFlagEnum",
        ()
          -> filter (
            using (S_FLAG),
            c
            -> (c.flags & Dex.ENUM) != 0
                 && c.fields.stream ().anyMatch (
                   f -> f.name.equals ("retainedUntilAppRestart")
                 )
          )
      );
      step (() -> {
        String proto = "(" + get ("featureFlagEnum") + ")Z";
        Set<String> refs = new LinkedHashSet<> ();
        for (String caller : FLAG_CALLERS) {
          Dex.Cls c = dex.cls (caller);
          if (c == null)
            continue;
          Map<String, Integer> counts = new LinkedHashMap<> ();
          for (Dex.Method m : c.methods) {
            for (Dex.Insn i : dex.code (m)) {
              if (i.isInvoke () && i.ref.endsWith (proto))
                counts.merge (i.ref, 1, Integer::sum);
            }
          }
          counts.forEach ((ref, n) -> {
            if (n == 3)
              refs.add (ref);
          });
        }
        find ("featureFlagImpl", () -> {
          List<String> owners = new ArrayList<> ();
          for (String r : refs) owners.add (r.substring (0, r.indexOf ("->")));
          return owners;
        });
        find ("mFeatureFlag", () -> {
          List<String> names = new ArrayList<> ();
          for (String r : refs)
            names.add (r.substring (r.indexOf ("->") + 2, r.indexOf ('(')));
          return names;
        });
      }, "featureFlagImpl", "mFeatureFlag");
    }

    // an id is the dispatcher's case for a factory, then that factory's case
    // that instantiates the target: (selector << 14) | index. Which factory
    // holds what moves between builds, so all of them are read
    private void ids () {
      Map<String, Map<Integer, Set<String>>> made = new LinkedHashMap<> ();
      Map<String, Set<Integer>> selectors = new LinkedHashMap<> ();
      step (() -> {
        for (String f : factories ()) made.put (f, cases (f));
        for (String d : using (S_DISPATCH)) {
          cases (d).forEach ((key, refs) -> {
            for (String r : refs) {
              int arrow = r.indexOf ("->");
              // refs are LX/Foo;->..., descriptors are LX/Foo;
              String owner = arrow > 0 ? r.substring (0, arrow) : r;
              if (arrow > 0 && made.containsKey (owner))
                selectors.computeIfAbsent (owner, x -> new LinkedHashSet<> ())
                  .add (key);
            }
          });
        }
      });
      // sendText calls this factory directly
      find ("mainFactory", () -> {
        List<String> found = new ArrayList<> ();
        made.forEach ((f, c) -> {
          if (c.values ().stream ().anyMatch (
                r -> r.contains (get ("textSender"))
              ))
            found.add (f);
        });
        return found;
      });
      // loadQuoted uses the factory that instantiates the quote loader
      find ("quoteFactory", () -> {
        List<String> found = new ArrayList<> ();
        made.forEach ((f, c) -> {
          if (c.values ().stream ().anyMatch (
                r -> r.contains (get ("quoteLoader"))
              ))
            found.add (f);
        });
        return found;
      });
      String[][] ids = {
        {"idReaction", "reactionSender"},
        {"idQuoteLoader", "quoteLoader"},
        {"idText", "textSender"},
        {"idImage", "imageSender"},
        {"idDocument", "documentSender"},
        {"idMediaStore", "mediaStore"}
      };
      for (String[] id : ids) {
        find (id[0], () -> {
          String target = get (id[1]);
          List<String> found = new ArrayList<> ();
          made.forEach ((f, c) -> c.forEach ((index, refs) -> {
            if (!refs.contains (target))
              return;
            for (int s : selectors.getOrDefault (f, new LinkedHashSet<> ()))
              found.add (Integer.toString (s << 14 | index));
          }));
          return found;
        });
      }
    }

    // switch key to references, over every method of a class
    private Map<Integer, Set<String>> cases (String owner) {
      Map<Integer, Set<String>> found = new LinkedHashMap<> ();
      for (Dex.Method m : dex.cls (owner).methods) {
        dex.switchCases (m).forEach (
          (key, refs)
            -> found.computeIfAbsent (key, x -> new LinkedHashSet<> ())
              .addAll (refs)
        );
      }
      return found;
    }

    private void fields () {
      find ("fSenderJid", () -> {
        List<String> names = new ArrayList<> ();
        for (Dex.Field f : cls ("fMessage").fields) {
          if ((f.flags & Dex.STATIC) == 0 && f.type.equals (get ("jid")))
            names.add (f.name);
        }
        return names;
      });
      // the row id is what WhatsApp itself stores as message_row_id
      find ("fRowId", () -> {
        Map<String, Integer> votes =
          dex.contentValueFields (strings.get (S_ROW), S_ROW, get ("fMessage"));
        int best = votes.values ().stream ().max (Integer::compare).orElse (0);
        List<String> names = new ArrayList<> ();
        votes.forEach ((ref, n) -> {
          if (n == best)
            names.add (
              ref.substring (ref.indexOf ("->") + 2, ref.indexOf (':'))
            );
        });
        return names;
      });
    }
  }

  // ---- 2.26.47.10 ----

  private static Names v2264710 () {
    return new Builder ("2.26.47.10")
      .serviceLocatorImpl ("X.00D")
      .appComponent ("X.05l")
      .componentInterface ("X.05k")
      .mainFactory ("X.8fl")
      .quoteFactory ("X.8fl")
      .mediaStore ("X.EAH")
      .mediaAuthority ("com.whatsapp.provider.media")
      .jid ("X.0CG")
      .jidParser ("X.0CO")
      .messageKey ("X.1Ye")
      .fMessage ("X.17h")
      .textFMessage ("X.17l")
      .textMessage ("X.1Z2")
      .quoteMessage ("X.1Z2")
      .reactionSender ("X.GmD")
      .imageSender ("X.AjG")
      .documentSender ("X.Blo")
      .mediaSendParams ("X.C0J")
      .mediaParams ("X.Cvd")
      .bpH ("X.BpH")
      .textSender ("X.8og")
      .textSendContext ("X.9x9")
      .quoteBuilder ("X.1Vm")
      .sendMethod ("X.0WN")
      .messageLoader ("X.8fh")
      .messageStore ("X.0UJ")
      .quoteLoader ("X.9lB")
      .quoteBundleParser ("X.9ja")
      .featureFlagImpl ("X.0lN")
      .featureFlagEnum ("X.15N")
      .mLocator ("A00")
      .mJidParse ("A01")
      .mReaction ("A02")
      .mImageSend ("A02")
      .mDocSend ("A00")
      .mTextSend ("A01")
      .mQuoteLoad ("A00")
      .mQuoteBuild ("A00")
      .mSend ("A03")
      .mMessageLoad ("A0Z")
      .mFeatureFlag ("BOU")
      .mTextSet ("A0g")
      .mComponentGet ("get")
      .mServiceGet ("A02")
      .mMediaRegister ("A01")
      .fSenderJid ("A0h")
      .fRowId ("A0k")
      .idReaction (0x147b9)
      .idImage (0x18091)
      .idDocument (0x18092)
      .idQuoteLoader (0x146e3)
      .idText (0x1471f)
      .idMediaStore (0x182c4)
      .imageSendParams (19)
      .docSendParams (19)
      .textSendParams (24)
      .docQuoted (3)
      .docCaption (12)
      .docRecipients (13)
      .docEmptyList (14)
      .docMediaCount (16)
      .docViewOnce (17)
      .docFalse (18)
      .imgParams (3)
      .imgCaption (10)
      .imgRecipients (11)
      .imgEmptyList (12)
      .imgInt14 (14)
      .imgMediaCount (15)
      .imgViewOnce (16)
      .imgFalse1 (17)
      .imgFalse2 (18)
      .txtContext (0)
      .txtQuoted (1)
      .txtSender (9)
      .txtText (15)
      .txtRecipients (16)
      .txtInt18 (18)
      .txtInt19 (19)
      .txtFalse20 (20)
      .txtFalse21 (21)
      .txtFalse22 (22)
      .txtFalse23 (23)
      .build ();
  }

  // ---- 2.26.48.10 ----

  private static Names v2264810 () {
    return new Builder ("2.26.48.10")
      .serviceLocatorImpl ("X.00C")
      .appComponent ("X.05m")
      .componentInterface ("X.05l")
      .mainFactory ("X.5Yn")
      .quoteFactory ("X.5Yn")
      .mediaStore ("X.GO4")
      .mediaAuthority ("com.whatsapp.provider.media")
      .jid ("X.0CA")
      .jidParser ("X.0CI")
      .messageKey ("X.1Ye")
      .fMessage ("X.19o")
      .textFMessage ("X.19q")
      .textMessage ("X.1Z8")
      .quoteMessage ("X.1Z8")
      .reactionSender ("X.6od")
      .imageSender ("X.7Y7")
      .documentSender ("X.8hY")
      .mediaSendParams ("X.8jo")
      .mediaParams ("X.9dL")
      .bpH ("X.8Zf")
      .textSender ("X.5j3")
      .textSendContext ("X.6mp")
      .quoteBuilder ("X.1Vj")
      .sendMethod ("X.0WF")
      .messageLoader ("X.5Yk")
      .messageStore ("X.0UB")
      .quoteLoader ("X.6bV")
      .quoteBundleParser ("X.6Zm")
      .featureFlagImpl ("X.0my")
      .featureFlagEnum ("X.14T")
      .mLocator ("A00")
      .mJidParse ("A01")
      .mReaction ("A02")
      .mImageSend ("A01")
      .mDocSend ("A00")
      .mTextSend ("A01")
      .mQuoteLoad ("A00")
      .mQuoteBuild ("A00")
      .mSend ("A03")
      .mMessageLoad ("A0Z")
      .mFeatureFlag ("BPl")
      .mTextSet ("A0g")
      .mComponentGet ("get")
      .mServiceGet ("A02")
      .mMediaRegister ("A01")
      .fSenderJid ("A0h")
      .fRowId ("A0k")
      .idReaction (0x10745)
      .idImage (0x14050)
      .idDocument (0x14051)
      .idQuoteLoader (0x10366)
      .idText (0x107e1)
      .idMediaStore (0x14326)
      .imageSendParams (19)
      .docSendParams (23)
      .textSendParams (24)
      .docQuoted (4)
      .docCaption (14)
      .docRecipients (17)
      .docEmptyList (18)
      .docMediaCount (20)
      .docViewOnce (21)
      .docFalse (22)
      .imgParams (3)
      .imgCaption (10)
      .imgRecipients (11)
      .imgEmptyList (12)
      .imgInt14 (14)
      .imgMediaCount (15)
      .imgViewOnce (16)
      .imgFalse1 (17)
      .imgFalse2 (18)
      .txtContext (0)
      .txtQuoted (1)
      .txtSender (9)
      .txtText (15)
      .txtRecipients (16)
      .txtInt18 (18)
      .txtInt19 (19)
      .txtFalse20 (20)
      .txtFalse21 (21)
      .txtFalse22 (22)
      .txtFalse23 (23)
      .build ();
  }
}
