package com.example.damthoai.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log

/**
 * Phát sóng mDNS "_bodam._tcp." để máy khác trong LAN tự tìm thấy điện thoại này khi làm máy chủ.
 * Lỗi phát sóng chỉ ghi log, không làm hỏng máy chủ.
 */
class MdnsAdvertiser(context: Context) {

    companion object {
        private const val TAG = "MdnsAdvertiser"
        private const val SERVICE_TYPE = "_bodam._tcp."
    }

    private val nsdManager: NsdManager =
        context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager

    private var listener: NsdManager.RegistrationListener? = null

    @Synchronized
    fun register(port: Int) {
        unregister()
        val info = NsdServiceInfo().apply {
            serviceName = "BoDamPhone-${Build.MODEL}"
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(registeredService: NsdServiceInfo) {
                Log.d(TAG, "Đã phát sóng mDNS: ${registeredService.serviceName}")
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "Lỗi phát sóng mDNS: mã lỗi $errorCode")
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "Đã dừng phát sóng mDNS.")
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "Lỗi dừng phát sóng mDNS: mã lỗi $errorCode")
            }
        }
        try {
            nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
            listener = l
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khi gọi registerService: ${e.message}", e)
        }
    }

    @Synchronized
    fun unregister() {
        val l = listener ?: return
        listener = null
        try {
            nsdManager.unregisterService(l)
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khi hủy đăng ký mDNS: ${e.message}")
        }
    }
}
