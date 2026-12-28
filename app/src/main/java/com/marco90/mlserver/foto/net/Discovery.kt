package com.marco90.mlserver.foto.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.provider.Settings
import com.marco90.mlserver.foto.data.AppLog

/**
 * Annuncio in rete locale (DNS-SD / mDNS, come stampanti e Chromecast): mentre il server FTP è
 * acceso il telefono si presenta come `_mlfilemanager._tcp`, così MLFoto lo trova da sola.
 */
object Discovery {
    private const val TYPE_ML = "_mlfilemanager._tcp"

    private fun deviceName(ctx: Context): String =
        Settings.Global.getString(ctx.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() }
            ?: "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    /** Nome del telefono da mettere nel saluto FTP, per chi lo trova senza mDNS. */
    @Volatile var bannerName: String = ""
        private set

    // ---------- Annuncio (lato server) ----------

    private var regListener: NsdManager.RegistrationListener? = null

    fun register(ctx: Context, port: Int) {
        unregister(ctx)
        bannerName = deviceName(ctx)
        val nsd = ctx.getSystemService(NsdManager::class.java) ?: return
        val info = NsdServiceInfo().apply {
            serviceName = deviceName(ctx)
            serviceType = TYPE_ML
            setPort(port)
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(s: NsdServiceInfo) {
                AppLog.i("Rete", "Annunciato in rete come «${s.serviceName}»")
            }
            override fun onRegistrationFailed(s: NsdServiceInfo, code: Int) { AppLog.w("Rete", "Annuncio in rete non riuscito ($code)") }
            override fun onServiceUnregistered(s: NsdServiceInfo) {}
            override fun onUnregistrationFailed(s: NsdServiceInfo, code: Int) {}
        }
        try {
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
            regListener = l
        } catch (e: Exception) { AppLog.w("Rete", "Annuncio in rete non riuscito: ${e.message}") }
    }

    fun unregister(ctx: Context) {
        val l = regListener ?: return
        regListener = null
        try { ctx.getSystemService(NsdManager::class.java)?.unregisterService(l) } catch (_: Exception) { }
    }
}
