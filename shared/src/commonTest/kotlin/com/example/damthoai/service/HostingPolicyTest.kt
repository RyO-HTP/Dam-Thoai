package com.example.damthoai.service

import com.example.damthoai.platform.DiscoveredServer
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HostingPolicyTest {

    @Test
    fun chuSuKienKhongThayMayChuThiBat() {
        assertTrue(HostingPolicy.shouldStartHosting(true, false, true, true, true))
    }

    @Test
    fun thanhVienKhongBaoGioBat() {
        assertFalse(HostingPolicy.shouldStartHosting(false, false, true, true, true))
    }

    @Test
    fun coMayChuRiengThiKhongBat() {
        assertFalse(HostingPolicy.shouldStartHosting(true, true, true, true, true))
    }

    @Test
    fun tatMangNoiBoThiKhongBat() {
        assertFalse(HostingPolicy.shouldStartHosting(true, false, false, true, true))
    }

    @Test
    fun iosKhongBat() {
        assertFalse(HostingPolicy.shouldStartHosting(true, false, true, false, true))
    }

    @Test
    fun vanTimThayMayChuThiKhongBat() {
        assertFalse(HostingPolicy.shouldStartHosting(true, false, true, true, false))
    }

    @Test
    fun nhuongKhiRenderSongLai() {
        assertTrue(HostingPolicy.shouldStopHosting(true, cloudAlive = true, otherLanServerFound = false))
    }

    @Test
    fun nhuongKhiThayMayChuKhacTrongLan() {
        assertTrue(HostingPolicy.shouldStopHosting(true, cloudAlive = false, otherLanServerFound = true))
    }

    @Test
    fun khongConLaChuSuKienThiTat() {
        assertTrue(HostingPolicy.shouldStopHosting(false, false, false))
    }

    @Test
    fun binhThuongThiGiu() {
        assertFalse(HostingPolicy.shouldStopHosting(true, false, false))
    }

    // --- Máy chủ LAN nào đáng để nhường (bộ canh 30 giây) ---

    private val ownIps = setOf("192.168.43.1")
    private val ownName = "BoDamPhone-Pixel 7"

    @Test
    fun boQuaDichVuCuaChinhMinhTheoTen() {
        val s = DiscoveredServer(ownName, "192.168.43.77", 8765, pin = "123456")
        assertFalse(HostingPolicy.isBetterLanServer(s, ownName, ownIps, "123456"))
        // NSD đổi tên khi trùng: "... (2)"
        val renamed = DiscoveredServer("$ownName (2)", "192.168.43.77", 8765, pin = "123456")
        assertFalse(HostingPolicy.isBetterLanServer(renamed, ownName, ownIps, "123456"))
    }

    @Test
    fun boQuaIpCuaChinhMinh() {
        val s = DiscoveredServer("BoDamPhone-Khac", "192.168.43.1", 8765, pin = "123456")
        assertFalse(HostingPolicy.isBetterLanServer(s, ownName, ownIps, "123456"))
    }

    @Test
    fun boQuaIpv6VaLoopback() {
        for (host in listOf("fe80::1%wlan0", "::1", "127.0.0.1", "localhost")) {
            val s = DiscoveredServer("BoDamLaptop", host, 8765)
            assertFalse(HostingPolicy.isBetterLanServer(s, ownName, ownIps, "123456"), host)
        }
    }

    @Test
    fun boQuaDienThoaiChuSuKienKhac() {
        val other = DiscoveredServer("BoDamPhone-Galaxy", "192.168.43.50", 8765, pin = "999999")
        assertFalse(HostingPolicy.isBetterLanServer(other, ownName, ownIps, "123456"))
        val noPin = DiscoveredServer("BoDamPhone-Galaxy", "192.168.43.50", 8765)
        assertFalse(HostingPolicy.isBetterLanServer(noPin, ownName, ownIps, "123456"))
    }

    @Test
    fun nhanDienThoaiCungSuKien() {
        val s = DiscoveredServer("BoDamPhone-Galaxy", "192.168.43.50", 8765, pin = "123456")
        assertTrue(HostingPolicy.isBetterLanServer(s, ownName, ownIps, "123456"))
    }

    @Test
    fun nhanMayChuLaptop() {
        // signaling_server.py phục vụ mọi mã sự kiện, không có TXT pin
        val s = DiscoveredServer("BoDamServer", "192.168.43.20", 8765)
        assertTrue(HostingPolicy.isBetterLanServer(s, ownName, ownIps, "123456"))
    }

    @Test
    fun nhanRaMayChuCuaChinhMinh() {
        assertTrue(HostingPolicy.isOwnServerUrl(HostingPolicy.LOCAL_URL, ownIps))
        assertTrue(HostingPolicy.isOwnServerUrl("ws://192.168.43.1:8765", ownIps))
        assertFalse(HostingPolicy.isOwnServerUrl("ws://192.168.43.50:8765", ownIps))
        assertFalse(HostingPolicy.isOwnServerUrl("wss://damthoai-signaling.onrender.com", ownIps))
    }
}
