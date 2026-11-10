package ari.wap;

import android.content.SharedPreferences;
import android.util.Log;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

public class Hook extends XposedModule {
    private static final String TAG = "Wap";

    @Override
    public void onPackageLoaded(XposedModuleInterface.PackageLoadedParam param) {
        if (!param.isFirstPackage()) return;

        SharedPreferences prefs = getRemotePreferences("config");
        if (!prefs.getBoolean("enabled", true)) {
            Log.i(TAG, "disabled in config");
            return;
        }

        String clsName = prefs.getString("class", "X.0pp");
        String pclsName = prefs.getString("pclass", "X.1Ao");
        String methodName = prefs.getString("method", "Be2");

        try {
            ClassLoader classLoader = param.getDefaultClassLoader();
            Class<?> c = Class.forName(clsName, false, classLoader);
            Class<?> pc = Class.forName(pclsName, false, classLoader);
            Method target = null;

            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(methodName)) continue;
                if (m.getReturnType() != boolean.class) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length == 1 && p[0] == pc) {
                    target = m;
                    break;
                }
            }

            if (target == null) {
                Log.e(TAG, "method not found in " + clsName);
                return;
            }

            hook(target).intercept(chain -> true);
            Log.i(TAG, "hooked " + target);
        } catch (Throwable t) {
            Log.e(TAG, "hook failed", t);
        }
    }
}
