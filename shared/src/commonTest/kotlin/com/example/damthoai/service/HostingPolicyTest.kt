package com.example.damthoai.service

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
}
