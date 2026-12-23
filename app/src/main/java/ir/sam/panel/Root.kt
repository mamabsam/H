package ir.sam.panel

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.telephony.TelephonyManager
import android.util.Base64
import java.net.NetworkInterface

class RootShell {

    fun open(): Boolean = false

    fun run(cmd: String, t: Long = 6000): String = ""

    fun close() {}

    companion object {
        private const val M = "__E__"
    }
}

class Mem(private val sh: RootShell) {

    fun pidOf(pkg: String): Int = 0

    fun base(pid: Int, mod: String): Long = 0L

    fun read(pid: Int, addr: Long, size: Int): ByteArray =
        ByteArray(0)

    fun write(pid: Int, addr: Long, data: ByteArray): Boolean =
        false

    fun readInt(pid: Int, a: Long): Int = 0

    fun readFloat(pid: Int, a: Long): Float = 0f

    fun scan(
        pid: Int,
        from: Long,
        to: Long,
        pat: IntArray
    ): Long = 0L

    companion object {
        const val B = 4096L
    }
}

object Signatures {

    data class Sig(
        val key: String,
        val pat: String
    )

    val all = emptyList<Sig>()

    fun parse(p: String): IntArray = IntArray(0)
}

class RootBridge(private val cfg: Cfg) {

    private val sh = RootShell()

    val mem: Mem
        get() = Mem(sh)

    var pid = 0
        private set

    var ready = false
        private set

    internal val addrs = HashMap<String, Long>()

    fun addr(k: String): Long =
        addrs[k] ?: 0L

    fun hasAddrs(): Boolean =
        addrs.isNotEmpty()

    fun shell(cmd: String, t: Long = 6000): String =
        ""

    fun attach(pkg: String): Boolean {
        detach()
        return false
    }

    fun resolve(): Int = 0

    fun writeInt(key: String, v: Int): Boolean =
        false

    fun applySpeed(mul: Float): Boolean =
        false

    fun hoverStep(posAddr: Long): Boolean =
        false

    fun freeze(on: Boolean) {}

    fun readGamePrefs(pkg: String, name: String): String =
        ""

    fun writeGamePrefs(
        pkg: String,
        name: String,
        key: String,
        value: String
    ): Boolean = false

    fun readGameDatabase(
        pkg: String,
        name: String
    ): ByteArray = ByteArray(0)

    fun writeGameDatabase(
        pkg: String,
        name: String,
        data: ByteArray
    ): Boolean = false

    fun listGameFiles(
        pkg: String,
        path: String
    ): List<String> = emptyList()

    fun readGameFile(
        pkg: String,
        path: String
    ): ByteArray = ByteArray(0)

    fun writeGameFile(
        pkg: String,
        path: String,
        data: ByteArray
    ): Boolean = false

    fun detach() {
        sh.close()
        pid = 0
        ready = false
        addrs.clear()
    }
}

class NetInfo {

    fun getConnectionType(ctx: Context): String {
        return try {

            val cm = ctx.getSystemService(
                Context.CONNECTIVITY_SERVICE
            ) as ConnectivityManager

            val network = cm.activeNetwork
                ?: return "none"

            val capabilities = cm.getNetworkCapabilities(network)
                ?: return "none"

            when {

                capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_WIFI
                ) -> "wifi"

                capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_CELLULAR
                ) -> "mobile"

                capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_VPN
                ) -> "vpn"

                capabilities.hasTransport(
                    NetworkCapabilities.TRANSPORT_ETHERNET
                ) -> "ethernet"

                else -> "other"
            }

        } catch (_: Exception) {
            "unknown"
        }
    }

    fun getCarrierName(ctx: Context): String {
        return try {

            val tm = ctx.getSystemService(
                Context.TELEPHONY_SERVICE
            ) as TelephonyManager

            tm.networkOperatorName.ifBlank {
                "unknown"
            }

        } catch (_: Exception) {
            "unknown"
        }
    }

    fun getCarrierCountry(ctx: Context): String {
        return try {

            val tm = ctx.getSystemService(
                Context.TELEPHONY_SERVICE
            ) as TelephonyManager

            tm.networkCountryIso.ifBlank {
                "unknown"
            }

        } catch (_: Exception) {
            "unknown"
        }
    }

    @Suppress("DEPRECATION")
    fun getWifiInfo(ctx: Context): String {
        return try {

            val wm = ctx.applicationContext.getSystemService(
                Context.WIFI_SERVICE
            ) as WifiManager

            val info = wm.connectionInfo
                ?: return "off"

            if (info.ssid.isNullOrBlank() ||
                info.ssid == "<unknown ssid>"
            ) {
                "off"
            } else {
                "${info.ssid} ${info.linkSpeed}Mbps"
            }

        } catch (_: Exception) {
            "unknown"
        }
    }

    fun getMobileInfo(ctx: Context): String {
        return try {

            val tm = ctx.getSystemService(
                Context.TELEPHONY_SERVICE
            ) as TelephonyManager

            "${tm.networkType} ${getCarrierName(ctx)}"

        } catch (_: Exception) {
            "unknown"
        }
    }

    fun getIpAddress(): String {
        return try {

            val interfaces =
                NetworkInterface.getNetworkInterfaces()
                    ?: return "unknown"

            for (network in interfaces) {

                if (!network.isUp || network.isLoopback) {
                    continue
                }

                val addresses = network.inetAddresses

                while (addresses.hasMoreElements()) {

                    val address = addresses.nextElement()

                    if (!address.isLoopbackAddress &&
                        !address.isLinkLocalAddress &&
                        address is java.net.Inet4Address
                    ) {
                        return address.hostAddress ?: continue
                    }
                }
            }

            "unknown"

        } catch (_: Exception) {
            "unknown"
        }
    }

    fun isVpnActive(ctx: Context): Boolean {
        return try {

            val cm = ctx.getSystemService(
                Context.CONNECTIVITY_SERVICE
            ) as ConnectivityManager

            val network = cm.activeNetwork
                ?: return false

            val capabilities = cm.getNetworkCapabilities(network)
                ?: return false

            capabilities.hasTransport(
                NetworkCapabilities.TRANSPORT_VPN
            )

        } catch (_: Exception) {
            false
        }
    }

    fun isProxyActive(ctx: Context): Boolean {
        return try {

            val cm = ctx.getSystemService(
                Context.CONNECTIVITY_SERVICE
            ) as ConnectivityManager

            val network = cm.activeNetwork
                ?: return false

            val capabilities = cm.getNetworkCapabilities(network)
                ?: return false

            capabilities.hasTransport(
                NetworkCapabilities.TRANSPORT_VPN
            ) || android.net.Proxy.getDefaultHost() != null

        } catch (_: Exception) {
            false
        }
    }
}
