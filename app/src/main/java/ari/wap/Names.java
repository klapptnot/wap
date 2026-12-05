package ari.wap;

/**
 * Single source of truth for every obfuscated WhatsApp name the bridge uses.
 *
 * <p>To support a new WhatsApp build:
 * <ol>
 *   <li>copy the newest {@code v...()} factory below,</li>
 *   <li>change the names, provider IDs and shapes,</li>
 *   <li>add it to {@link #VERSIONS}.</li>
 * </ol>
 *
 * <p>Nothing else in the module hardcodes an obfuscated name. The adapter in
 * {@link Adapter} reads these fields; the StatusScreen reads them too.
 *
 * <p>Names are reused for unrelated classes every build, so the fields are
 * matched by shape, not by name. See {@code SMALI-2.26.48.10.md}.
 */
final class Names {
  // ---- version ----
  final String version;  // "2.26.48.10"
  final int versionCode; // 2264810

  // ---- classes ----
  final String serviceLocator;     // X.05N
  final String providerWrapper;    // X.04Q
  final String serviceLocatorImpl; // X.00C
  final String appComponent;       // X.05m
  final String componentInterface; // X.05l
  final String mainFactory;        // X.5Yn
  final String mediaFactory;       // X.7XM
  final String mediaStore;         // X.GO4 (shared_media_ids store)
  final String mediaAuthority;     // com.whatsapp.provider.media
  final String jid;                // X.0CA
  final String jidParser;          // X.0CI
  final String messageKey;         // X.1Ye
  final String fMessage;           // X.19o
  final String textFMessage;       // X.19q
  final String textMessage;        // X.1Z8 (concrete text message)
  final String reactionSender;     // X.6od
  final String imageSender;        // X.7Y7
  final String documentSender;     // X.8hY
  final String mediaSendParams;    // X.8jo
  final String mediaQualityParams; // X.8ja
  final String qualityEnum;        // X.FwW
  final String mediaParams;        // X.9dL
  final String bpH;                // X.8Zf
  final String textSender;         // X.5j3
  final String textSendContext;    // X.6mp
  final String quoteBuilder;       // X.1Vj
  final String sendMethod;         // X.0WF
  final String messageLoader;      // X.5Yk
  final String messageStore;       // X.0UB
  final String quoteLoader;        // X.6bV
  final String quoteBundleParser;  // X.6Zm
  final String featureFlagImpl;    // X.0my
  final String featureFlagEnum;    // X.14T

  // ---- methods ----
  final String mLocator;       // A00
  final String mUnwrap;        // A00 (was A04)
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
  final String fFromMe;         // A0Y
  final String fSenderJid;      // A0h
  final String fType;           // A05
  final String fTimestamp;      // A0F
  final String fRowId;          // A0k
  final String fQualityDefault; // A02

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
  final int imgQuality;    // 4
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
    serviceLocator = b.serviceLocator;
    providerWrapper = b.providerWrapper;
    serviceLocatorImpl = b.serviceLocatorImpl;
    appComponent = b.appComponent;
    componentInterface = b.componentInterface;
    mainFactory = b.mainFactory;
    mediaFactory = b.mediaFactory;
    mediaStore = b.mediaStore;
    mediaAuthority = b.mediaAuthority;
    jid = b.jid;
    jidParser = b.jidParser;
    messageKey = b.messageKey;
    fMessage = b.fMessage;
    textFMessage = b.textFMessage;
    textMessage = b.textMessage;
    reactionSender = b.reactionSender;
    imageSender = b.imageSender;
    documentSender = b.documentSender;
    mediaSendParams = b.mediaSendParams;
    mediaQualityParams = b.mediaQualityParams;
    qualityEnum = b.qualityEnum;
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
    mUnwrap = b.mUnwrap;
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
    fFromMe = b.fFromMe;
    fSenderJid = b.fSenderJid;
    fType = b.fType;
    fTimestamp = b.fTimestamp;
    fRowId = b.fRowId;
    fQualityDefault = b.fQualityDefault;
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
    imgQuality = b.imgQuality;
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

    String serviceLocator, providerWrapper, serviceLocatorImpl;
    String appComponent, componentInterface, mainFactory, mediaFactory;
    String mediaStore, mediaAuthority;
    String jid, jidParser, messageKey, fMessage, textFMessage;
    String textMessage;
    String reactionSender, imageSender, documentSender;
    String mediaSendParams, mediaQualityParams, qualityEnum, mediaParams, bpH;
    String textSender, textSendContext, quoteBuilder, sendMethod;
    String messageLoader, messageStore, quoteLoader, quoteBundleParser;
    String featureFlagImpl, featureFlagEnum;
    String mLocator, mUnwrap, mJidParse, mReaction, mImageSend, mDocSend;
    String mTextSend, mQuoteLoad, mQuoteBuild, mSend, mMessageLoad;
    String mFeatureFlag, mTextSet, mComponentGet;
    String mServiceGet, mMediaRegister;
    String fFromMe, fSenderJid, fType, fTimestamp, fRowId, fQualityDefault;
    int idReaction, idImage, idDocument, idQuoteLoader, idText;
    int idMediaStore;
    int imageSendParams, docSendParams, textSendParams;
    int docQuoted, docCaption, docRecipients, docEmptyList;
    int docMediaCount, docViewOnce, docFalse;
    int imgParams, imgQuality, imgCaption, imgRecipients, imgEmptyList;
    int imgInt14, imgMediaCount, imgViewOnce, imgFalse1, imgFalse2;
    int txtContext, txtQuoted, txtSender, txtText, txtRecipients;
    int txtInt18, txtInt19, txtFalse20, txtFalse21, txtFalse22, txtFalse23;

    Builder (String version) {
      this.version = version;
      this.versionCode = parseVersion (version);
    }

    Builder serviceLocator (String v) {
      serviceLocator = v;
      return this;
    }
    Builder providerWrapper (String v) {
      providerWrapper = v;
      return this;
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
    Builder mediaFactory (String v) {
      mediaFactory = v;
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
    Builder mediaQualityParams (String v) {
      mediaQualityParams = v;
      return this;
    }
    Builder qualityEnum (String v) {
      qualityEnum = v;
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
    Builder mUnwrap (String v) {
      mUnwrap = v;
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
    Builder fFromMe (String v) {
      fFromMe = v;
      return this;
    }
    Builder fSenderJid (String v) {
      fSenderJid = v;
      return this;
    }
    Builder fType (String v) {
      fType = v;
      return this;
    }
    Builder fTimestamp (String v) {
      fTimestamp = v;
      return this;
    }
    Builder fRowId (String v) {
      fRowId = v;
      return this;
    }
    Builder fQualityDefault (String v) {
      fQualityDefault = v;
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
    Builder imgQuality (int v) {
      imgQuality = v;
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

  // ---- registry (edit only this file for a new build) ----

  static final Names[] VERSIONS = {v2264710 (), v2264810 ()};
  static final Names LATEST = VERSIONS[VERSIONS.length - 1];

  /** Exact match, else the newest mapping at or below {@code code}. */
  static Names forVersion (int code) {
    Names best = null;
    for (Names n : VERSIONS) {
      if (n.versionCode == code)
        return n;
      if (n.versionCode <= code)
        best = n;
    }
    return best != null ? best : VERSIONS[0];
  }

  /** "2.26.48.10" -> 2264810; -1 when unparseable. */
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

  // ---- 2.26.47.10 ----

  private static Names v2264710 () {
    return new Builder ("2.26.47.10")
      .serviceLocator ("X.04a")
      .providerWrapper ("X.04U")
      .serviceLocatorImpl ("X.00D")
      .appComponent ("X.05l")
      .componentInterface ("X.05k")
      .mainFactory ("X.8fl")
      .mediaFactory ("X.AiI")
      .mediaStore ("X.EAH")
      .mediaAuthority ("com.whatsapp.provider.media")
      .jid ("X.0CG")
      .jidParser ("X.0CO")
      .messageKey ("X.1Ye")
      .fMessage ("X.17h")
      .textFMessage ("X.17l")
      .textMessage ("X.1Z2")
      .reactionSender ("X.GmD")
      .imageSender ("X.AjG")
      .documentSender ("X.Blo")
      .mediaSendParams ("X.C0J")
      .mediaQualityParams ("X.A0A")
      .qualityEnum ("X.G38")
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
      .mUnwrap ("A04")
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
      .fFromMe ("A0Y")
      .fSenderJid ("A0h")
      .fType ("A05")
      .fTimestamp ("A0F")
      .fRowId ("A0k")
      .fQualityDefault ("A02")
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
      .imgQuality (4)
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
      .serviceLocator ("X.05N")
      .providerWrapper ("X.04Q")
      .serviceLocatorImpl ("X.00C")
      .appComponent ("X.05m")
      .componentInterface ("X.05l")
      .mainFactory ("X.5Yn")
      .mediaFactory ("X.7XM")
      .mediaStore ("X.GO4")
      .mediaAuthority ("com.whatsapp.provider.media")
      .jid ("X.0CA")
      .jidParser ("X.0CI")
      .messageKey ("X.1Ye")
      .fMessage ("X.19o")
      .textFMessage ("X.19q")
      .textMessage ("X.1Z8")
      .reactionSender ("X.6od")
      .imageSender ("X.7Y7")
      .documentSender ("X.8hY")
      .mediaSendParams ("X.8jo")
      .mediaQualityParams ("X.8ja")
      .qualityEnum ("X.FwW")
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
      .mUnwrap ("A00")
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
      .fFromMe ("A0Y")
      .fSenderJid ("A0h")
      .fType ("A05")
      .fTimestamp ("A0F")
      .fRowId ("A0k")
      .fQualityDefault ("A02")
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
      .imgQuality (4)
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
