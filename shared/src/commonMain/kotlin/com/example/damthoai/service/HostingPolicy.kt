package com.example.damthoai.service

/**
 * Quy tắc để điện thoại của chủ sự kiện tự làm máy chủ Signaling khi không có máy chủ nào,
 * và nhường lại khi máy chủ đám mây (Render) hoặc một máy chủ khác trong LAN xuất hiện.
 */
object HostingPolicy {
    /** Máy chủ chạy ngay trên máy này: chủ sự kiện kết nối tới nó như mọi máy chủ khác. */
    const val LOCAL_URL = "ws://127.0.0.1:8765"

    /** Đang làm máy chủ: cứ chừng này lại kiểm tra xem có nên nhường không. */
    const val YIELD_CHECK_MS = 30_000L

    /**
     * Có nên tự bật máy chủ trên máy này không: chỉ chủ sự kiện, không dùng máy chủ tự nhập,
     * đang bật "Mạng nội bộ", nền tảng làm được máy chủ, và đã tìm khắp nơi mà không thấy máy chủ nào.
     */
    fun shouldStartHosting(
        isOrganizer: Boolean,
        hasManualServer: Boolean,
        lanEnabled: Boolean,
        canHost: Boolean,
        searchFoundNothing: Boolean
    ): Boolean = isOrganizer && !hasManualServer && lanEnabled && canHost && searchFoundNothing

    /** Đang làm máy chủ: có nên tắt để nhường không. */
    fun shouldStopHosting(isOrganizer: Boolean, cloudAlive: Boolean, otherLanServerFound: Boolean): Boolean =
        !isOrganizer || cloudAlive || otherLanServerFound
}
