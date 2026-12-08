package ari.wap;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

// Minimal, dependency-free DEX reader.
//
// The anchors are the non-obfuscated activity classes. We decode only their
// bytecode, count the invoke targets of each, and pick the boolean(enum) method
// that is called exactly three times. Obfuscation renames the target every
// release, but this call shape does not change.
final class Dex {
  // non-obfuscated anchors; the target method is called from all of them
  private static final String[] ACTIVITIES = {
    "Lcom/whatsapp/aura/main/AppThemesActivity;",
    "Lcom/whatsapp/aura/main/AppIconsActivity;",
    "Lcom/whatsapp/aura/ringtones/ui/RingtonePickerActivity;"
  };
  private static final int ACC_ENUM = 0x4000;
  private static final int CALLS = 3;

  static final class Ref {
    final String owner; // Lcom/whatsapp/aura/main/AppThemesActivity;
    final String name;  // BqP
    final String proto; // (LX/1FC;)Z
    final String param; // LX/1FC;

    Ref (String owner, String name, String proto, String param) {
      this.owner = owner;
      this.name = name;
      this.proto = proto;
      this.param = param;
    }

    String smali () {
      return owner + "->" + name + proto;
    }
  }

  static final class Result {
    final Ref ref;
    final String error;
    final List<Ref> candidates;
    final List<String> paths;
    // things that went wrong without stopping the search, for a toast or a log
    final List<String> warnings;

    Result (
      Ref ref, String error, List<Ref> candidates, List<String> paths,
      List<String> warnings
    ) {
      this.ref = ref;
      this.error = error;
      this.candidates = candidates;
      this.paths = paths;
      this.warnings = warnings;
    }
  }

  private static final class Scan {
    boolean activityFound;
    // methods that did not end exactly on their size, so they were not counted
    int misread;
    final List<Ref> candidates = new ArrayList<> ();
    String detail = "";
  }

  static Result find (List<String> apkPaths) {
    Scan scan = new Scan ();
    String error = null;
    int misread = 0;
    for (String path : apkPaths) {
      try {
        scan = candidates (new File (path));
        misread += scan.misread;
        if (scan.activityFound)
          break;
      } catch (Throwable t) {
        error =
          path + ": " + t.getClass ().getSimpleName () + ": " + t.getMessage ();
      }
    }
    List<String> warnings = new ArrayList<> ();
    if (error != null)
      warnings.add (error);
    // A wrong opcode size leaves the walker off the instruction boundaries, and
    // a clean method must end exactly on its size.
    if (misread > 0) {
      warnings.add (
        misread + " methods did not decode cleanly, check the opcode sizes"
      );
    }
    if (!scan.activityFound) {
      return new Result (
        null,
        error != null ? error : "activity not found",
        scan.candidates,
        apkPaths,
        warnings
      );
    }
    if (scan.candidates.isEmpty ()) {
      return new Result (
        null,
        "no 3x call; saw " + scan.detail,
        scan.candidates,
        apkPaths,
        warnings
      );
    }
    for (Ref ref : scan.candidates) {
      try {
        if (isTargetEnum (apkPaths, ref.param))
          return new Result (ref, null, scan.candidates, apkPaths, warnings);
      } catch (Throwable t) {
        error = "enum " + ref.param + ": " + t.getClass ().getSimpleName ()
              + ": " + t.getMessage ();
      }
    }
    return new Result (
      null,
      error != null ? error : "enum check failed",
      scan.candidates,
      apkPaths,
      warnings
    );
  }

  private static Scan candidates (File apk) throws IOException {
    Scan scan = new Scan ();
    for (ByteBuffer dex : mapDexes (apk)) scanActivities (dex, scan);
    return scan;
  }

  // every anchor in this dex adds its 3x candidates, deduped by name and proto
  private static void scanActivities (ByteBuffer data, Scan scan) {
    Reader r = new Reader (data);
    Header h = header (r);

    for (int classDef : findClassDefs (r, h, ACTIVITIES)) {
      scan.activityFound = true;

      r.seek (h.classDefsOff + classDef * 32 + 24);
      int classDataOff = r.u4 ();
      if (classDataOff == 0)
        continue;

      Map<Integer, Integer> counts = new HashMap<> ();
      r.seek (classDataOff);
      int staticFields = r.uleb ();
      int instanceFields = r.uleb ();
      int directMethods = r.uleb ();
      int virtualMethods = r.uleb ();
      for (int i = 0; i < staticFields + instanceFields; i++) {
        r.uleb ();
        r.uleb ();
      }
      for (int i = 0; i < directMethods + virtualMethods; i++) {
        r.uleb (); // method idx diff
        r.uleb (); // access flags
        int codeOff = r.uleb ();
        if (codeOff != 0)
          if (!scanCode (r, codeOff, counts))
            scan.misread++;
      }

      for (Map.Entry<Integer, Integer> e : counts.entrySet ()) {
        if (e.getKey () < 0 || e.getKey () >= h.methodIdsSize)
          continue;
        Ref ref;
        try {
          ref = resolve (r, h, e.getKey ());
        } catch (Throwable t) {
          continue;
        }
        if (ref == null || ref.param == null)
          continue;
        if (e.getValue () == CALLS)
          addCandidate (scan, ref);
        else
          scan.detail += ref.smali () + "=" + e.getValue () + " ";
      }
    }
  }

  private static void addCandidate (Scan scan, Ref ref) {
    for (Ref c : scan.candidates) {
      if (c.name.equals (ref.name) && c.proto.equals (ref.proto))
        return;
    }
    scan.candidates.add (ref);
  }

  private static boolean isTargetEnum (List<String> apkPaths, String desc) {
    for (String path : apkPaths) {
      try {
        Boolean result = isTargetEnum (new File (path), desc);
        if (result != null)
          return result;
      } catch (Throwable ignored) {
        // try the next split
      }
    }
    return false;
  }

  private static Boolean isTargetEnum (File apk, String desc)
    throws IOException {
    for (ByteBuffer dex : mapDexes (apk)) {
      Boolean result = isTargetEnum (dex, desc);
      if (result != null)
        return result;
    }
    return null;
  }

  private static Boolean isTargetEnum (ByteBuffer data, String desc) {
    Reader r = new Reader (data);
    Header h = header (r);
    int classDef = findClassDef (r, h, desc);
    if (classDef < 0)
      return null;

    r.seek (h.classDefsOff + classDef * 32 + 4);
    if ((r.u4 () & ACC_ENUM) == 0)
      return false;

    r.seek (h.classDefsOff + classDef * 32 + 24);
    int classDataOff = r.u4 ();
    return hasTargetBooleanField (r, h, classDataOff);
  }

  // same fingerprint the hook uses: one boolean instance field, by name first
  private static boolean hasTargetBooleanField (
    Reader r, Header h, int classDataOff
  ) {
    if (classDataOff == 0)
      return false;
    Reader cr = new Reader (r.b);
    cr.seek (classDataOff);
    int staticFields = cr.uleb ();
    int instanceFields = cr.uleb ();
    cr.uleb (); // direct methods
    cr.uleb (); // virtual methods
    for (int i = 0; i < staticFields; i++) {
      cr.uleb ();
      cr.uleb ();
    }
    int bools = 0;
    int fieldIdx = 0;
    for (int i = 0; i < instanceFields; i++) {
      fieldIdx += cr.uleb ();
      cr.uleb (); // access flags
      r.seek (h.fieldIdsOff + fieldIdx * 8);
      r.u2 ();    // class idx
      int typeIdx = r.u2 ();
      int nameIdx = r.u4 ();
      if (!type (r, h, typeIdx).equals ("Z"))
        continue;
      if (string (r, h, nameIdx).equals ("retainedUntilAppRestart"))
        return true;
      bools++;
    }
    return bools == 1;
  }

  private static boolean isObjectBooleanProto (String proto) {
    if (!proto.endsWith (")Z"))
      return false;
    String params = proto.substring (1, proto.indexOf (')'));
    return params.startsWith ("L") && params.endsWith (";")
 && params.indexOf (';') == params.length () - 1;
  }

  // false when the method was misread and its calls were left out
  private static boolean scanCode (
    Reader r, int codeOff, Map<Integer, Integer> counts
  ) {
    // separate reader: this must not disturb the class_data cursor
    Reader cr = new Reader (r.b);
    cr.seek (codeOff);
    cr.u2 (); // registers
    cr.u2 (); // ins
    cr.u2 (); // outs
    cr.u2 (); // tries
    cr.u4 (); // debug info
    int insnsSize = cr.u4 ();
    int insnsOff = cr.p;

    // a method that does not end exactly on its size was misread, so its
    // call sites are dropped instead of counted
    Map<Integer, Integer> local = new HashMap<> ();
    int i = 0;
    try {
      i = walk (cr, insnsOff, insnsSize, local);
    } catch (IndexOutOfBoundsException e) {
      i = -1;
    }
    if (i != insnsSize)
      return false;
    for (Map.Entry<Integer, Integer> e : local.entrySet ()) {
      Integer old = counts.get (e.getKey ());
      counts.put (e.getKey (), old == null ? e.getValue () : old + e.getValue ());
    }
    return true;
  }

  // returns where the walk ended, which is insnsSize when every step was right
  private static int walk (
    Reader cr, int insnsOff, int insnsSize, Map<Integer, Integer> counts
  ) {
    int i = 0;
    while (i >= 0 && i < insnsSize) {
      int unit = cr.u2At (insnsOff + i * 2);

      // payloads are 4-byte aligned and are not instructions
      if ((i & 1) == 0) {
        if (unit == 0x0100) { // packed-switch-payload
          int size = cr.u2At (insnsOff + (i + 1) * 2);
          i += 4 + size * 2;
          continue;
        }
        if (unit == 0x0200) { // sparse-switch-payload
          int size = cr.u2At (insnsOff + (i + 1) * 2);
          i += 2 + size * 4;
          continue;
        }
        if (unit == 0x0300) { // fill-array-data-payload
          int width = cr.u2At (insnsOff + (i + 1) * 2);
          int size = cr.u4At (insnsOff + (i + 2) * 2);
          i += 4 + ((size * width + 1) / 2);
          continue;
        }
      }

      int op = unit & 0xff;
      if ((op >= 0x6e && op <= 0x72) || (op >= 0x74 && op <= 0x78)) {
        int ref = cr.u2At (insnsOff + (i + 1) * 2);
        Integer old = counts.get (ref);
        counts.put (ref, old == null ? 1 : old + 1);
      }
      i += SIZE[op];
    }
    return i;
  }

  private static Ref resolve (Reader r, Header h, int methodIdx) {
    r.seek (h.methodIdsOff + methodIdx * 8);
    int classIdx = r.u2 ();
    int protoIdx = r.u2 ();
    int nameIdx = r.u4 ();
    String owner = type (r, h, classIdx);
    String name = string (r, h, nameIdx);
    String proto = proto (r, h, protoIdx);
    String param = isObjectBooleanProto (proto)
                   ? proto.substring (1, proto.indexOf (')'))
                   : null;
    return new Ref (owner, name, proto, param);
  }

  private static String type (Reader r, Header h, int idx) {
    if (idx < 0 || idx >= h.typeIdsSize)
      return "?";
    r.seek (h.typeIdsOff + idx * 4);
    return string (r, h, r.u4 ());
  }

  private static String proto (Reader r, Header h, int idx) {
    r.seek (h.protoIdsOff + idx * 12);
    r.u4 (); // shorty
    int returnType = r.u4 ();
    int paramsOff = r.u4 ();
    StringBuilder sb = new StringBuilder ("(");
    if (paramsOff != 0) {
      // separate reader: type() moves the cursor
      Reader cr = new Reader (r.b);
      cr.seek (paramsOff);
      int size = cr.u4 ();
      for (int i = 0; i < size; i++) sb.append (type (r, h, cr.u2 ()));
    }
    sb.append (')').append (type (r, h, returnType));
    return sb.toString ();
  }

  private static String string (Reader r, Header h, int idx) {
    if (idx < 0 || idx >= h.stringIdsSize)
      return "?";
    r.seek (h.stringIdsOff + idx * 4);
    r.seek (r.u4 ());
    r.uleb (); // utf16 length
    ByteArrayOutputStream out = new ByteArrayOutputStream ();
    while (true) {
      int c = r.u1 ();
      if (c == 0)
        break;
      out.write (c);
    }
    return new String (out.toByteArray (), StandardCharsets.UTF_8);
  }

  private static int findClassDef (Reader r, Header h, String desc) {
    for (int i = 0; i < h.classDefsSize; i++) {
      r.seek (h.classDefsOff + i * 32);
      int classIdx = r.u4 ();
      r.seek (h.typeIdsOff + classIdx * 4);
      if (stringEquals (r, h, r.u4 (), desc))
        return i;
    }
    return -1;
  }

  private static List<Integer> findClassDefs (
    Reader r, Header h, String[] descs
  ) {
    List<Integer> out = new ArrayList<> ();
    for (int i = 0; i < h.classDefsSize; i++) {
      r.seek (h.classDefsOff + i * 32);
      int classIdx = r.u4 ();
      r.seek (h.typeIdsOff + classIdx * 4);
      int strIdx = r.u4 ();
      for (String desc : descs) {
        if (stringEquals (r, h, strIdx, desc)) {
          out.add (i);
          break;
        }
      }
    }
    return out;
  }

  private static boolean stringEquals (
    Reader r, Header h, int idx, String target
  ) {
    r.seek (h.stringIdsOff + idx * 4);
    r.seek (r.u4 ());
    r.uleb (); // utf16 length
    byte[] bytes = target.getBytes (StandardCharsets.UTF_8);
    for (byte b : bytes) {
      if (r.u1 () != (b & 0xff))
        return false;
    }
    return r.u1 () == 0;
  }

  private static Header header (Reader r) {
    Header h = new Header ();
    r.seek (0x38);
    h.stringIdsSize = r.u4 ();
    h.stringIdsOff = r.u4 ();
    h.typeIdsSize = r.u4 ();
    h.typeIdsOff = r.u4 ();
    h.protoIdsSize = r.u4 ();
    h.protoIdsOff = r.u4 ();
    r.u4 (); // field_ids_size
    h.fieldIdsOff = r.u4 ();
    h.methodIdsSize = r.u4 ();
    h.methodIdsOff = r.u4 ();
    h.classDefsSize = r.u4 ();
    h.classDefsOff = r.u4 ();
    return h;
  }

  private static final class Entry {
    final String name;
    final int method; // 0 is stored, 8 is deflated
    final long size;
    final long dataOff;

    Entry (String name, int method, long size, long dataOff) {
      this.name = name;
      this.method = method;
      this.size = size;
      this.dataOff = dataOff;
    }
  }

  // Stored dex files are mapped where they sit in the APK, so a scan costs the
  // pages it touches instead of a heap copy of every dex. A deflated one has
  // no bytes to map, so it is inflated to the heap. Mappings outlive the
  // channel.
  private static List<ByteBuffer> mapDexes (File apk) throws IOException {
    List<ByteBuffer> out = new ArrayList<> ();
    try (FileChannel ch =
           FileChannel.open (Paths.get (apk.getPath ()), StandardOpenOption.READ)) {
      for (Entry e : entries (ch)) {
        ByteBuffer dex;
        if (e.method == 0)
          dex = ch.map (FileChannel.MapMode.READ_ONLY, e.dataOff, e.size);
        else
          dex = ByteBuffer.wrap (inflate (apk, e.name));
        out.add (dex.order (ByteOrder.LITTLE_ENDIAN));
      }
    }
    return out;
  }

  private static byte[] inflate (File apk, String name) throws IOException {
    try (ZipFile zip = new ZipFile (apk);
         InputStream in = zip.getInputStream (zip.getEntry (name))) {
      return readAll (in);
    }
  }

  // The dex entries from the central directory, with where their data starts.
  // The local header has its own name and extra lengths, so it is read too.
  private static List<Entry> entries (FileChannel ch) throws IOException {
    long len = ch.size ();
    int tail = (int) Math.min (len, 0xFFFF + 22);
    ByteBuffer t = ByteBuffer.allocate (tail).order (ByteOrder.LITTLE_ENDIAN);
    readFully (ch, t, len - tail);
    int eocd = -1;
    for (int i = tail - 22; i >= 0; i--) {
      if (t.getInt (i) == 0x06054b50) {
        eocd = i;
        break;
      }
    }
    if (eocd < 0)
      throw new IOException ("no end of central directory");
    int count = t.getShort (eocd + 10) & 0xffff;
    long cdSize = t.getInt (eocd + 12) & 0xffffffffL;
    long cdOff = t.getInt (eocd + 16) & 0xffffffffL;
    ByteBuffer cd = ch.map (FileChannel.MapMode.READ_ONLY, cdOff, cdSize)
                      .order (ByteOrder.LITTLE_ENDIAN);

    List<Entry> out = new ArrayList<> ();
    int p = 0;
    for (int i = 0; i < count; i++) {
      if (cd.getInt (p) != 0x02014b50)
        throw new IOException ("bad central directory");
      int method = cd.getShort (p + 10) & 0xffff;
      long size = cd.getInt (p + 24) & 0xffffffffL;
      int nameLen = cd.getShort (p + 28) & 0xffff;
      int extraLen = cd.getShort (p + 30) & 0xffff;
      int commentLen = cd.getShort (p + 32) & 0xffff;
      long local = cd.getInt (p + 42) & 0xffffffffL;
      byte[] raw = new byte[nameLen];
      for (int k = 0; k < nameLen; k++) raw[k] = cd.get (p + 46 + k);
      String name = new String (raw, StandardCharsets.UTF_8);
      p += 46 + nameLen + extraLen + commentLen;
      if (!name.startsWith ("classes") || !name.endsWith (".dex"))
        continue;
      ByteBuffer lh = ByteBuffer.allocate (30).order (ByteOrder.LITTLE_ENDIAN);
      readFully (ch, lh, local);
      long dataOff =
        local + 30 + (lh.getShort (26) & 0xffff) + (lh.getShort (28) & 0xffff);
      out.add (new Entry (name, method, size, dataOff));
    }
    return out;
  }

  private static void readFully (FileChannel ch, ByteBuffer buf, long pos)
    throws IOException {
    while (buf.hasRemaining ()) {
      int n = ch.read (buf, pos + buf.position ());
      if (n < 0)
        throw new IOException ("unexpected end of file");
    }
  }

  private static byte[] readAll (InputStream in) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream ();
    byte[] buf = new byte[8192];
    int n;
    while ((n = in.read (buf)) > 0) out.write (buf, 0, n);
    return out.toByteArray ();
  }

  private static final class Header {
    int stringIdsSize;
    int stringIdsOff;
    int typeIdsSize;
    int typeIdsOff;
    int protoIdsSize;
    int protoIdsOff;
    int fieldIdsOff;
    int methodIdsSize;
    int methodIdsOff;
    int classDefsSize;
    int classDefsOff;
  }

  private static final class Reader {
    final ByteBuffer b;
    int p;

    Reader (ByteBuffer b) {
      this.b = b;
    }

    void seek (int off) {
      p = off;
    }

    int u1 () {
      return b.get (p++) & 0xff;
    }

    int u2 () {
      int v = u2At (p);
      p += 2;
      return v;
    }

    int u4 () {
      int v = b.getInt (p);
      p += 4;
      return v;
    }

    int u2At (int off) {
      return b.getShort (off) & 0xffff;
    }

    int u4At (int off) {
      return b.getInt (off);
    }

    int uleb () {
      int v = 0;
      int shift = 0;
      while (true) {
        int x = u1 ();
        v |= (x & 0x7f) << shift;
        if ((x & 0x80) == 0)
          return v;
        shift += 7;
      }
    }
  }

  // instruction width in 16-bit code units, indexed by opcode
  private static final byte[] SIZE = new byte[256];

  static {
    java.util.Arrays.fill (SIZE, (byte) 1);
    // binary ops (23x) are two units too: add-int through ushr-double
    for (int op = 0x90; op <= 0xaf; op++) SIZE[op] = 2;
    int[] two = {
      0x02,
      0x05,
      0x08,
      0x13,
      0x15,
      0x16,
      0x19,
      0x1a,
      0x1c,
      0x1f,
      0x20,
      0x22,
      0x23,
      0x29,
      0x2d,
      0x2e,
      0x2f,
      0x30,
      0x31,
      0x32,
      0x33,
      0x34,
      0x35,
      0x36,
      0x37,
      0x38,
      0x39,
      0x3a,
      0x3b,
      0x3c,
      0x3d,
      0x44,
      0x45,
      0x46,
      0x47,
      0x48,
      0x49,
      0x4a,
      0x4b,
      0x4c,
      0x4d,
      0x4e,
      0x4f,
      0x50,
      0x51,
      0x52,
      0x53,
      0x54,
      0x55,
      0x56,
      0x57,
      0x58,
      0x59,
      0x5a,
      0x5b,
      0x5c,
      0x5d,
      0x5e,
      0x5f,
      0x60,
      0x61,
      0x62,
      0x63,
      0x64,
      0x65,
      0x66,
      0x67,
      0x68,
      0x69,
      0x6a,
      0x6b,
      0x6c,
      0x6d,
      0xd0,
      0xd1,
      0xd2,
      0xd3,
      0xd4,
      0xd5,
      0xd6,
      0xd7,
      0xd8,
      0xd9,
      0xda,
      0xdb,
      0xdc,
      0xdd,
      0xde,
      0xdf,
      0xe0,
      0xe1,
      0xe2,
      0xfe,
      0xff
    };
    for (int op : two) SIZE[op] = 2;
    int[] three = {
      0x03,
      0x06,
      0x09,
      0x14,
      0x17,
      0x1b,
      0x24,
      0x25,
      0x26,
      0x2a,
      0x2b,
      0x2c,
      0x6e,
      0x6f,
      0x70,
      0x71,
      0x72,
      0x74,
      0x75,
      0x76,
      0x77,
      0x78,
      0xfc,
      0xfd
    };
    for (int op : three) SIZE[op] = 3;
    SIZE[0xfa] = 4;
    SIZE[0xfb] = 4;
    SIZE[0x18] = 5;
  }
}
