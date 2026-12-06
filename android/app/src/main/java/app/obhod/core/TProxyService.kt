package app.obhod.core

/**
 * JNI bridge to the bundled hev-socks5-tunnel (tun2socks) shared library.
 *
 * The native code (hev-jni.c) registers these methods by looking up the class
 * "app/obhod/core/TProxyService" in JNI_OnLoad, so neither the package nor the
 * class name may change without also passing a new -DPKGNAME/-DCLSNAME to ndk-build.
 */
object TProxyService {
    init {
        System.loadLibrary("hev-socks5-tunnel")
    }

    /** Starts the tunnel. [configPath] is a YAML file, [fd] the VPN tun descriptor. */
    external fun TProxyStartService(configPath: String, fd: Int): Boolean

    external fun TProxyStopService(): Boolean

    external fun TProxyIsRunning(): Boolean

    /** Returns [txPackets, txBytes, rxPackets, rxBytes]. */
    external fun TProxyGetStats(): LongArray
}
