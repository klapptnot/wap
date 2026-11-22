package ari.wap;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

public class Hook extends XposedModule {
    private static final String TAG = "WAP";

    private static final String DEF_CLASS = "X.0qQ";
    private static final String DEF_PCLASS = "X.18H";
    private static final String DEF_METHOD = "Bpu";

    // broadcasts wait here until the app has a Context to send from
    private final List<Intent> pending = new ArrayList<>();

    @Override
    public void onPackageLoaded(XposedModuleInterface.PackageLoadedParam param) {
        if (!param.isFirstPackage()) return;

        SharedPreferences prefs = getRemotePreferences("config");
        if (!prefs.getBoolean("enabled", true)) {
            report("hook: disabled in config", 0);
            return;
        }

        String clsName = prefs.getString("class", DEF_CLASS);
        String pclsName = prefs.getString("pclass", DEF_PCLASS);
        String methodName = prefs.getString("method", DEF_METHOD);

        Set<String> enabled = Features.parseNames(
                prefs.getString(Features.KEY_ENABLED, Features.DEF_ENABLED));
        Set<String> known = Features.parseDiscovered(
                prefs.getString(Features.KEY_DISCOVERED, "")).keySet();
        boolean byDefault = prefs.getBoolean(Features.KEY_DEFAULT, false);

        try {
            ClassLoader classLoader = param.getDefaultClassLoader();
            Class<?> c = Class.forName(clsName, false, classLoader);
            Class<?> pc = Class.forName(pclsName, false, classLoader);
            Method target = null;

            // the call site owner can be a subclass of the declaring class
            for (Class<?> k = c; k != null && target == null; k = k.getSuperclass()) {
                for (Method m : k.getDeclaredMethods()) {
                    if (!m.getName().equals(methodName)) continue;
                    if (m.getReturnType() != boolean.class) continue;
                    Class<?>[] p = m.getParameterTypes();
                    if (p.length == 1 && p[0] == pc) {
                        target = m;
                        break;
                    }
                }
            }

            if (target == null) {
                report("hook: method not found in " + clsName, 2);
                return;
            }

            // each member is logged once, the method is called a lot
            Set<String> seen = Collections.synchronizedSet(new HashSet<>());
            AtomicBoolean announced = new AtomicBoolean(false);

            hook(target).intercept(chain -> {
                // the enum is initialized by now, so listing it is safe
                if (announced.compareAndSet(false, true)) announce(pc);

                Object arg = chain.getArg(0);
                String name = arg instanceof Enum ? ((Enum<?>) arg).name() : String.valueOf(arg);
                boolean force = enabled.contains(name) || (byDefault && !known.contains(name));
                if (seen.add(name)) {
                    report("feature " + name + (force ? ": forced on" : ": passed through"),
                            force ? 1 : 0);
                }
                return force ? Boolean.TRUE : chain.proceed();
            });
            report("hook: hooked " + clsName + "." + methodName
                    + ", " + enabled.size() + " enabled", 1);
        } catch (Throwable t) {
            Log.e(TAG, "hook failed", t);
            report("hook: failed, " + t.getClass().getSimpleName() + ": " + t.getMessage(), 2);
        }
    }

    // sends every enum member as NAME:index:persists
    private void announce(Class<?> e) {
        try {
            Object[] consts = e.getEnumConstants();
            if (consts == null) return;
            Field flag = persistsField(e);

            List<Features.Entry> out = new ArrayList<>();
            for (Object o : consts) {
                Enum<?> en = (Enum<?>) o;
                boolean persists = false;
                if (flag != null) {
                    try {
                        persists = flag.getBoolean(o);
                    } catch (Throwable ignored) {
                        // leave false
                    }
                }
                out.add(new Features.Entry(en.name(), en.ordinal(), persists));
            }
            send(new Intent(Features.ACTION_FEATURES)
                    .putExtra("features", Features.encodeDiscovered(out)));
        } catch (Throwable t) {
            report("hook: listing features failed, " + t.getClass().getSimpleName(), 2);
        }
    }

    // the one boolean instance field of the enum, by name first
    private static Field persistsField(Class<?> e) {
        Field only = null;
        int count = 0;
        for (Field f : e.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.getType() != boolean.class) continue;
            if (f.getName().equals("retainedUntilAppRestart")) {
                f.setAccessible(true);
                return f;
            }
            only = f;
            count++;
        }
        if (only == null || count != 1) return null;
        only.setAccessible(true);
        return only;
    }

    private static Context appContext() {
        try {
            Object app = Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication").invoke(null);
            return app instanceof Context ? (Context) app : null;
        } catch (Throwable t) {
            return null;
        }
    }

    // logcat always, module app log box when it can be reached
    private void report(String text, int kind) {
        Log.i(TAG, text);
        send(new Intent(Features.ACTION_LOG).putExtra("msg", text).putExtra("kind", kind));
    }

    private synchronized void send(Intent intent) {
        pending.add(intent.setPackage(Features.MODULE_PKG));

        Context ctx = appContext();
        if (ctx == null) return;
        for (Intent i : pending) {
            try {
                ctx.sendBroadcast(i);
            } catch (Throwable t) {
                Log.w(TAG, "broadcast failed", t);
            }
        }
        pending.clear();
    }
}
