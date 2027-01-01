package io.github.cheng343.calculator.easteregg;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class Reflect {
    private Reflect() {}

    static Method method(Class<?> owner, String name, Class<?>... arguments)
            throws NoSuchMethodException {
        for (Class<?> cursor = owner; cursor != null; cursor = cursor.getSuperclass()) {
            try {
                Method method = cursor.getDeclaredMethod(name, arguments);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                // Lifecycle methods can be inherited from Fragment.
            }
        }
        throw new NoSuchMethodException(owner.getName() + "." + name);
    }

    static Object call(Object target, String name, Class<?>[] types, Object... arguments)
            throws ReflectiveOperationException {
        return method(target.getClass(), name, types).invoke(target, arguments);
    }

    // This module runs in one calculator process. Cache only the profile, never a View.
    private enum Host { LEGACY, V1732, V1744, UNKNOWN }
    private static volatile Host host;

    private static Host profile(Context context) throws ReflectiveOperationException {
        if (host != null) return host;
        try {
            String version = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).versionName;
            Host result = Host.UNKNOWN;
            if ("17.2.14".equals(version) || "17.2.16".equals(version)) result = Host.LEGACY;
            else if ("17.3.2".equals(version)) result = Host.V1732;
            else if ("17.4.4".equals(version)) result = Host.V1744;
            Log.i("OnePlusEasterEgg", "Calculator " + version + ": " + result);
            host = result;
            return result;
        } catch (PackageManager.NameNotFoundException error) {
            throw new ReflectiveOperationException(error);
        }
    }

    // The controller requests the legacy d0/L1 pair except on 17.3.2 (e0/G4).
    // Resolve both through the same profile. A field name alone is not a type check.
    private static ViewGroup root(Object fragment, String fallback) throws ReflectiveOperationException {
        Object view;
        try {
            view = call(fragment, "getView", new Class<?>[0]);
        } catch (NoSuchMethodException missing) {
            view = null;
        }
        if (!(view instanceof ViewGroup)) {
            if (host == Host.V1744) fallback = "f0";
            view = rawField(fragment, fallback);
            if (!(view instanceof ViewGroup) && "d0".equals(fallback)) view = rawField(fragment, "f0");
        }
        if (!(view instanceof ViewGroup)) throw new NoSuchFieldException("Calculator root is not a ViewGroup");
        ViewGroup group = (ViewGroup) view;
        Host current = profile(group.getContext());
        if (current == Host.UNKNOWN) return null;
        return group;
    }

    static Object call(Object target, String name) throws ReflectiveOperationException {
        if ("L1".equals(name) || "G4".equals(name)) {
            if (host == Host.V1744) name = "F4"; // onClick(R.id.clr), not the equals handler J4
            else if (host == Host.V1732) name = "G4";
            else if (host == Host.LEGACY) name = "L1";
            else throw new NoSuchMethodException("No verified calculator clear action");
        }
        return call(target, name, new Class<?>[0]);
    }

    static Object field(Object target, String name) throws ReflectiveOperationException {
        if ("d0".equals(name) || "e0".equals(name)) return root(target, name);
        if (host == Host.V1744) {
            // K0 and j no longer represent the legacy display flags.
            if ("K0".equals(name)) return false;
            if ("j".equals(name)) return root(target, "f0").getResources()
                    .getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
            if ("K".equals(name)) return rawField(target, "N");
        }
        return rawField(target, name);
    }

    private static Object rawField(Object target, String name) throws ReflectiveOperationException {
        for (Class<?> cursor = target.getClass(); cursor != null; cursor = cursor.getSuperclass()) {
            try {
                Field field = cursor.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                // JADX renames are not used as DEX field names.
            }
        }
        throw new NoSuchFieldException(name);
    }
}
