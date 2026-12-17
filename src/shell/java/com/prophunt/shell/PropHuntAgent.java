package com.prophunt.shell;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;

/**
 * JVM Attach entrypoint allowing live hot-reloading of com.prophunt.hot.* without restarting Minecraft.
 */
public class PropHuntAgent {
    public static void premain(String agentArgs, Instrumentation inst) {
        bootstrap("premain", agentArgs, inst);
    }

    public static void agentmain(String agentArgs, Instrumentation inst) {
        bootstrap("agentmain", agentArgs, inst);
    }

    private static synchronized void bootstrap(String mode, String agentArgs, Instrumentation inst) {
        try {
            ClassLoader knotLoader = findKnotClassLoader(inst);
            if (knotLoader == null) {
                System.err.println("[PropHuntAgent] Failed to find KnotClassLoader in " + mode);
                return;
            }
            Class<?> bridgeCls = Class.forName("com.prophunt.shell.PropHuntBridge", true, knotLoader);
            Method loadHot = bridgeCls.getMethod("loadHotJar", String.class, String.class);
            loadHot.invoke(null, agentArgs, "hot-attach:" + mode);
        } catch (Throwable t) {
            System.err.println("[PropHuntAgent] Bootstrap error: " + t);
            t.printStackTrace(System.err);
        }
    }

    private static ClassLoader findKnotClassLoader(Instrumentation inst) {
        if (inst != null) {
            for (Class<?> cls : inst.getAllLoadedClasses()) {
                String name = cls.getName();
                if ("com.prophunt.shell.PropHuntBridge".equals(name)
                        || "net.minecraft.class_310".equals(name)
                        || "net.minecraft.server.MinecraftServer".equals(name)) {
                    ClassLoader cl = cls.getClassLoader();
                    if (cl != null) return cl;
                }
            }
            for (Class<?> cls : inst.getAllLoadedClasses()) {
                ClassLoader cl = cls.getClassLoader();
                if (cl != null && cl.getClass().getName().contains("KnotClassLoader")) {
                    return cl;
                }
            }
        }
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            ClassLoader cl = t.getContextClassLoader();
            if (cl != null && cl.getClass().getName().contains("KnotClassLoader")) {
                return cl;
            }
        }
        return null;
    }
}
