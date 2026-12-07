package dev.imabad.theatrical.client;

import dev.architectury.platform.Platform;

/**
 * Soft Iris/Oculus detection. When a shaderpack is active, custom core shaders are bypassed.
 */
public final class IrisCompat {

    private static final boolean IRIS_LOADED = Platform.isModLoaded("iris") || Platform.isModLoaded("oculus");

    private IrisCompat() {
    }

    public static boolean isShadersActive() {
        if (!IRIS_LOADED) {
            return false;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance = api.getMethod("getInstance").invoke(null);
            Object active = api.getMethod("isShaderPackInUse").invoke(instance);
            return Boolean.TRUE.equals(active);
        } catch (Throwable t) {
            return false;
        }
    }
}
