package ari.wap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;

// Minimal, dependency-free DEX reader with the queries needed to find
// obfuscated code by shape. It knows nothing about the app being read.
//
// Types are descriptors (Ljava/lang/String; or I), method refs are
// Lowner;->name(params)ret and field refs are Lowner;->name:type.
final class Dex {
  static final int PUBLIC = 0x0001;
  static final int STATIC = 0x0008;
  static final int FINAL = 0x0010;
  static final int ABSTRACT = 0x0400;
  static final int ENUM = 0x4000;

  static final class Field {
    final String name;
    final String type;
    final int flags;

    Field (String name, String type, int flags) {
      this.name = name;
      this.type = type;
      this.flags = flags;
    }
  }

  static final class Method {
    final String owner;
    final String name;
    final String ret;
    final List<String> params;
    final int flags;
    private final Image file;
    private final int codeOff;

    private Method (
      Image file,
      String owner,
      String name,
      String ret,
      List<String> params,
      int flags,
      int codeOff
    ) {
      this.file = file;
      this.owner = owner;
      this.name = name;
      this.ret = ret;
      this.params = params;
      this.flags = flags;
      this.codeOff = codeOff;
    }

    boolean is (int mask) {
      return (flags & mask) == mask;
    }

    boolean takes (String ret, String... params) {
      return this.ret.equals (ret)
   && this.params.equals (java.util.Arrays.asList (params));
    }
  }

  static final class Cls {
    String name;
    String superName;
    int flags;
    final List<String> interfaces = new ArrayList<> ();
    final List<Field> fields = new ArrayList<> ();
    final List<Method> methods = new ArrayList<> ();

    // the only method matching, else null
    Method method (String ret, String... params) {
      Method found = null;
      for (Method m : methods) {
        if (!m.takes (ret, params))
          continue;
        if (found != null)
          return null;
        found = m;
      }
      return found;
    }
  }

  // an instruction that refers to something, or moves a value between registers
  static final class Insn {
    int op;
    int[] regs = {};
    String ref; // string, type, method or field

    boolean isString () {
      return op == 0x1a || op == 0x1b;
    }

    boolean isNew () {
      return op == 0x22;
    }

    boolean isInstanceGet () {
      return op >= 0x52 && op <= 0x58;
    }

    boolean isInstancePut () {
      return op >= 0x59 && op <= 0x5f;
    }

    boolean isInvoke () {
      return (op >= 0x6e && op <= 0x72) || (op >= 0x74 && op <= 0x78);
    }

    boolean isMoveResult () {
      return op >= 0x0a && op <= 0x0c;
    }

    private boolean ends () {
      return (op >= 0x0e && op <= 0x11) || (op >= 0x27 && op <= 0x2a);
    }
  }

  // things that went wrong without stopping a search, for a toast or a log
  final List<String> warnings = new ArrayList<> ();

  private final List<Image> files = new ArrayList<> ();
  private final Map<String, Cls> classes = new HashMap<> ();

  static Dex open (List<String> apkPaths) {
    Dex dex = new Dex ();
    for (String path : apkPaths) {
      try {
        for (ByteBuffer data : mapDexes (new java.io.File (path)))
          dex.files.add (new Image (data));
      } catch (Throwable t) {
        dex.warnings.add (
          path + ": " + t.getClass ().getSimpleName () + ": " + t.getMessage ()
        );
      }
    }
    return dex;
  }

  // null when no dex defines it
  Cls cls (String desc) {
    if (classes.containsKey (desc))
      return classes.get (desc);
    Cls out = null;
    for (Image f : files) {
      int type = f.typeIndex (desc);
      if (type < 0 || f.classDefOf (type) < 0)
        continue;
      out = f.read (f.classDefOf (type));
      break;
    }
    classes.put (desc, out);
    return out;
  }

  // classes declaring a method with exactly this signature
  Set<String> declaring (String ret, String... params) {
    Set<String> out = new LinkedHashSet<> ();
    for (Image f : files) {
      int proto = f.protoIndex (ret, params);
      if (proto < 0)
        continue;
      for (int i = 0; i < f.methodIdsSize; i++) {
        int off = f.methodIdsOff + i * 8;
        if (f.u2 (off + 2) != proto)
          continue;
        int type = f.u2 (off);
        String desc = f.type (type);
        Cls c = f.classDefOf (type) < 0 ? null : cls (desc);
        if (c == null)
          continue;
        for (Method m : c.methods) {
          if (m.takes (ret, params))
            out.add (desc);
        }
      }
    }
    return out;
  }

  // classes declaring a method with this name
  Set<String> declaringNamed (String name) {
    Set<String> out = new LinkedHashSet<> ();
    for (Image f : files) {
      int string = f.stringIndex (name);
      if (string < 0)
        continue;
      for (int i = 0; i < f.methodIdsSize; i++) {
        int off = f.methodIdsOff + i * 8;
        int type = f.u2 (off);
        if (f.u4 (off + 4) == string && f.classDefOf (type) >= 0)
          out.add (f.type (type));
      }
    }
    return out;
  }

  // for each string, the methods that load it, in one pass over all the code
  Map<String, List<Method>> usingStrings (Collection<String> wanted) {
    Map<String, List<Method>> out = new LinkedHashMap<> ();
    for (String s : wanted) out.put (s, new ArrayList<> ());
    int bad = 0;
    for (Image f : files) {
      Map<Integer, String> ids = new HashMap<> ();
      for (String s : wanted) {
        int i = f.stringIndex (s);
        if (i >= 0)
          ids.put (i, s);
      }
      if (ids.isEmpty ())
        continue;
      for (int def = 0; def < f.classDefsSize; def++) {
        int data = f.u4 (f.classDefsOff + def * 32 + 24);
        if (data == 0)
          continue;
        Cursor c = new Cursor (f, data);
        int fields = c.uleb () + c.uleb ();
        int direct = c.uleb ();
        int virtual = c.uleb ();
        for (int i = 0; i < fields * 2; i++) c.uleb ();
        int method = 0;
        for (int i = 0; i < direct + virtual; i++) {
          if (i == direct)
            method = 0;
          method += c.uleb ();
          c.uleb (); // access flags
          int code = c.uleb ();
          if (code == 0)
            continue;
          int size = f.u4 (code + 12);
          int base = code + 16;
          List<String> hits = new ArrayList<> ();
          int pc = 0;
          while (pc < size) {
            int op = f.u2 (base + pc * 2) & 0xff;
            if (op == 0x1a || op == 0x1b) {
              int idx = op == 0x1a ? f.u2 (base + pc * 2 + 2)
                                   : f.u4 (base + pc * 2 + 2);
              String s = ids.get (idx);
              if (s != null && !hits.contains (s))
                hits.add (s);
            }
            int next = f.next (base, pc);
            if (next <= pc)
              break;
            pc = next;
          }
          if (pc != size)
            bad++;
          if (hits.isEmpty ())
            continue;
          Cls owner = cls (f.type (f.u2 (f.classDefsOff + def * 32)));
          for (Method m : owner.methods) {
            if (m.codeOff == code) {
              for (String s : hits) out.get (s).add (m);
              break;
            }
          }
        }
      }
    }
    // a wrong opcode size leaves the walker off the instruction boundaries,
    // and a clean method must end exactly on its size
    if (bad > 0)
      warnings.add (bad + " methods did not decode cleanly");
    return out;
  }

  List<Insn> code (Method m) {
    List<Insn> out = new ArrayList<> ();
    if (m.codeOff == 0)
      return out;
    Image f = m.file;
    int size = f.u4 (m.codeOff + 12);
    int base = m.codeOff + 16;
    int pc = 0;
    while (pc < size) {
      Insn insn = f.decode (base, pc);
      if (insn != null)
        out.add (insn);
      int next = f.next (base, pc);
      if (next <= pc)
        break;
      pc = next;
    }
    return out;
  }

  // switch key to the types it instantiates and methods it calls, following
  // each case from its target to the first return, throw or goto
  Map<Integer, List<String>> switchCases (Method m) {
    Map<Integer, List<String>> out = new LinkedHashMap<> ();
    if (m.codeOff == 0)
      return out;
    Image f = m.file;
    int size = f.u4 (m.codeOff + 12);
    int base = m.codeOff + 16;
    for (int pc = 0; pc < size;) {
      int op = f.u2 (base + pc * 2) & 0xff;
      if (op == 0x2b || op == 0x2c) {
        int table = base + (pc + f.u4 (base + pc * 2 + 2)) * 2;
        int count = f.u2 (table + 2);
        for (int i = 0; i < count; i++) {
          boolean packed = op == 0x2b;
          int key = packed ? f.u4 (table + 4) + i : f.u4 (table + 4 + i * 4);
          int at = packed ? table + 8 + i * 4 : table + 4 + (count + i) * 4;
          List<String> refs = out.get (key);
          if (refs == null)
            out.put (key, refs = new ArrayList<> ());
          for (int p = pc + f.u4 (at); p >= 0 && p < size;) {
            Insn insn = f.decode (base, p);
            if (insn != null && insn.ends ())
              break;
            if (insn != null && (insn.isNew () || insn.isInvoke ()))
              refs.add (insn.ref);
            int next = f.next (base, p);
            if (next <= p)
              break;
            p = next;
          }
        }
      }
      int next = f.next (base, pc);
      if (next <= pc)
        break;
      pc = next;
    }
    return out;
  }

  // which fields of owner the methods store under this ContentValues key, with
  // how often. A linear register walk, so take the most common one
  Map<String, Integer> contentValueFields (
    Collection<Method> methods, String key, String owner
  ) {
    Map<String, Integer> out = new LinkedHashMap<> ();
    String field = owner + "->";
    for (Method m : methods) {
      Map<Integer, String> regs = new HashMap<> ();
      String result = null;
      for (Insn i : code (m)) {
        if (i.isString ()) {
          regs.put (i.regs[0], i.ref);
        } else if (i.isInstanceGet () && i.ref.startsWith (field)) {
          regs.put (i.regs[0], i.ref);
        } else if (i.isInvoke ()) {
          result = null;
          if (i.ref.startsWith ("Landroid/content/ContentValues;->put(")
              && i.regs.length >= 3 && key.equals (regs.get (i.regs[1]))) {
            String v = regs.get (i.regs[2]);
            if (v != null && v.startsWith (field))
              out.merge (v, 1, Integer::sum);
          } else if (i.ref.contains ("->valueOf(") && i.regs.length > 0) {
            result = regs.get (i.regs[0]); // boxing keeps the source
          }
        } else if (i.isMoveResult () && result != null) {
          regs.put (i.regs[0], result);
        } else if (i.regs.length > 0) {
          regs.remove (i.regs[0]);
        }
      }
    }
    return out;
  }

  private static final class Cursor {
    final Image f;
    int p;

    Cursor (Image f, int p) {
      this.f = f;
      this.p = p;
    }

    int uleb () {
      int v = 0;
      int shift = 0;
      while (true) {
        int x = f.b.get (p++) & 0xff;
        v |= (x & 0x7f) << shift;
        if ((x & 0x80) == 0)
          return v;
        shift += 7;
      }
    }
  }

  // one mapped dex file; all reads are by absolute offset
  private static final class Image {
    final ByteBuffer b;
    final int stringIdsSize, stringIdsOff, typeIdsSize, typeIdsOff;
    final int protoIdsSize, protoIdsOff, fieldIdsOff;
    final int methodIdsSize, methodIdsOff, classDefsSize, classDefsOff;
    private int[] defByType;

    Image (ByteBuffer b) {
      this.b = b;
      stringIdsSize = u4 (0x38);
      stringIdsOff = u4 (0x3c);
      typeIdsSize = u4 (0x40);
      typeIdsOff = u4 (0x44);
      protoIdsSize = u4 (0x48);
      protoIdsOff = u4 (0x4c);
      fieldIdsOff = u4 (0x54);
      methodIdsSize = u4 (0x58);
      methodIdsOff = u4 (0x5c);
      classDefsSize = u4 (0x60);
      classDefsOff = u4 (0x64);
    }

    int u2 (int off) {
      return b.getShort (off) & 0xffff;
    }

    int u4 (int off) {
      return b.getInt (off);
    }

    String string (int idx) {
      Cursor c = new Cursor (this, u4 (stringIdsOff + idx * 4));
      c.uleb (); // utf16 length
      ByteArrayOutputStream out = new ByteArrayOutputStream ();
      for (int p = c.p; b.get (p) != 0; p++) out.write (b.get (p));
      return new String (out.toByteArray (), StandardCharsets.UTF_8);
    }

    String type (int idx) {
      return string (u4 (typeIdsOff + idx * 4));
    }

    // string_ids and type_ids are sorted, so both are binary searches
    int stringIndex (String s) {
      int lo = 0;
      int hi = stringIdsSize - 1;
      while (lo <= hi) {
        int mid = (lo + hi) >>> 1;
        int cmp = string (mid).compareTo (s);
        if (cmp == 0)
          return mid;
        if (cmp < 0)
          lo = mid + 1;
        else
          hi = mid - 1;
      }
      return -1;
    }

    int typeIndex (String desc) {
      int string = stringIndex (desc);
      if (string < 0)
        return -1;
      int lo = 0;
      int hi = typeIdsSize - 1;
      while (lo <= hi) {
        int mid = (lo + hi) >>> 1;
        int v = u4 (typeIdsOff + mid * 4);
        if (v == string)
          return mid;
        if (v < string)
          lo = mid + 1;
        else
          hi = mid - 1;
      }
      return -1;
    }

    int protoIndex (String ret, String[] params) {
      int retType = typeIndex (ret);
      int[] types = new int[params.length];
      for (int i = 0; i < params.length; i++) {
        types[i] = typeIndex (params[i]);
        if (types[i] < 0)
          return -1;
      }
      if (retType < 0)
        return -1;
      for (int i = 0; i < protoIdsSize; i++) {
        int off = protoIdsOff + i * 12;
        if (u4 (off + 4) != retType)
          continue;
        int list = u4 (off + 8);
        if ((list == 0 ? 0 : u4 (list)) != types.length)
          continue;
        boolean same = true;
        for (int k = 0; k < types.length && same; k++)
          same = u2 (list + 4 + k * 2) == types[k];
        if (same)
          return i;
      }
      return -1;
    }

    int classDefOf (int type) {
      if (defByType == null) {
        defByType = new int[typeIdsSize];
        java.util.Arrays.fill (defByType, -1);
        for (int i = 0; i < classDefsSize; i++)
          defByType[u4 (classDefsOff + i * 32)] = i;
      }
      return defByType[type];
    }

    private List<String> typeList (int off) {
      List<String> out = new ArrayList<> ();
      if (off == 0)
        return out;
      int size = u4 (off);
      for (int i = 0; i < size; i++) out.add (type (u2 (off + 4 + i * 2)));
      return out;
    }

    Cls read (int def) {
      int off = classDefsOff + def * 32;
      Cls out = new Cls ();
      out.name = type (u4 (off));
      out.flags = u4 (off + 4);
      int sup = u4 (off + 8);
      out.superName = sup < 0 ? "" : type (sup);
      out.interfaces.addAll (typeList (u4 (off + 12)));
      int data = u4 (off + 24);
      if (data == 0)
        return out;
      Cursor c = new Cursor (this, data);
      int statics = c.uleb ();
      int instances = c.uleb ();
      int direct = c.uleb ();
      int virtual = c.uleb ();
      int idx = 0;
      for (int i = 0; i < statics + instances; i++) {
        if (i == statics)
          idx = 0;
        idx += c.uleb ();
        int flags = c.uleb ();
        int f = fieldIdsOff + idx * 8;
        out.fields.add (
          new Field (string (u4 (f + 4)), type (u2 (f + 2)), flags)
        );
      }
      for (int i = 0; i < direct + virtual; i++) {
        if (i == direct || i == 0)
          idx = 0;
        idx += c.uleb ();
        int flags = c.uleb ();
        int code = c.uleb ();
        int m = methodIdsOff + idx * 8;
        int proto = protoIdsOff + u2 (m + 2) * 12;
        out.methods.add (new Method (
          this,
          out.name,
          string (u4 (m + 4)),
          type (u4 (proto + 4)),
          typeList (u4 (proto + 8)),
          flags,
          code
        ));
      }
      return out;
    }

    private String methodRef (int idx) {
      int m = methodIdsOff + idx * 8;
      int proto = protoIdsOff + u2 (m + 2) * 12;
      return type (u2 (m)) + "->" + string (u4 (m + 4)) + "("
    + String.join ("", typeList (u4 (proto + 8))) + ")" + type (u4 (proto + 4));
    }

    private String fieldRef (int idx) {
      int f = fieldIdsOff + idx * 8;
      return type (u2 (f)) + "->" + string (u4 (f + 4)) + ":"
    + type (u2 (f + 2));
    }

    // the code unit after the instruction or payload at pc
    int next (int base, int pc) {
      int unit = u2 (base + pc * 2);
      // payloads are 4-byte aligned and are not instructions
      if ((pc & 1) == 0) {
        if (unit == 0x0100)
          return pc + 4 + u2 (base + pc * 2 + 2) * 2;
        if (unit == 0x0200)
          return pc + 2 + u2 (base + pc * 2 + 2) * 4;
        if (unit == 0x0300) {
          int width = u2 (base + pc * 2 + 2);
          int size = u4 (base + pc * 2 + 4);
          return pc + 4 + (size * width + 1) / 2;
        }
      }
      return pc + SIZE[unit & 0xff];
    }

    // null for payloads and instructions no query looks at
    Insn decode (int base, int pc) {
      int at = base + pc * 2;
      int unit = u2 (at);
      int op = unit & 0xff;
      int hi = unit >> 8;
      Insn i = new Insn ();
      i.op = op;
      if (unit == 0x0100 || unit == 0x0200 || unit == 0x0300) {
        return null;
      } else if (op == 0x1a) {
        i.regs = new int[] {hi};
        i.ref = string (u2 (at + 2));
      } else if (op == 0x1b) {
        i.regs = new int[] {hi};
        i.ref = string (u4 (at + 2));
      } else if (op == 0x22) {
        i.regs = new int[] {hi};
        i.ref = type (u2 (at + 2));
      } else if (op >= 0x52 && op <= 0x5f) {
        i.regs = new int[] {hi & 0xf, hi >> 4};
        i.ref = fieldRef (u2 (at + 2));
      } else if (op >= 0x6e && op <= 0x72) {
        int args = u2 (at + 4);
        int[] all = {
          args & 0xf, args >> 4 & 0xf, args >> 8 & 0xf, args >> 12, hi & 0xf
        };
        i.regs = java.util.Arrays.copyOf (all, hi >> 4);
        i.ref = methodRef (u2 (at + 2));
      } else if (op >= 0x74 && op <= 0x78) {
        i.regs = new int[hi];
        for (int k = 0; k < hi; k++) i.regs[k] = u2 (at + 4) + k;
        i.ref = methodRef (u2 (at + 2));
      } else if (op == 0x01 || op == 0x04 || op == 0x07 || op == 0x12) {
        i.regs = new int[] {hi & 0xf};
      } else if ((op >= 0x0a && op <= 0x0c) || (op >= 0x13 && op <= 0x19)
                 || (op >= 0x60 && op <= 0x66)) {
        i.regs = new int[] {hi};
      } else if (!i.ends ()) {
        return null;
      }
      return i;
    }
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
  private static List<ByteBuffer> mapDexes (java.io.File apk)
    throws IOException {
    List<ByteBuffer> out = new ArrayList<> ();
    try (
      FileChannel ch =
        FileChannel.open (Paths.get (apk.getPath ()), StandardOpenOption.READ)
    ) {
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

  private static byte[] inflate (java.io.File apk, String name)
    throws IOException {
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
