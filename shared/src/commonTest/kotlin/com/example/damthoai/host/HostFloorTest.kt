package com.example.damthoai.host

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HostFloorTest {
    private fun HostHarness.xin(conn: Int, channel: String = "ch_general") =
        send(conn, "type" to "floor_request", "channel_id" to channel, "keepalive" to true)

    private fun HostHarness.states(conn: Int) = received(conn, "floor_state")

    @Test
    fun xinLuotKhiTrongThiDuoc() {
        val h = HostHarness()
        val a = h.register("User_A")
        val b = h.register("User_B")
        h.xin(a)

        assertEquals("ch_general", h.last(a, "floor_granted")["channel_id"]!!.jsonPrimitive.content)
        for (c in listOf(a, b)) {
            val s = h.last(c, "floor_state")
            assertEquals("ch_general", s["channel_id"]!!.jsonPrimitive.content)
            assertEquals("User_A", s["holder_id"]!!.jsonPrimitive.content)
            assertEquals(JsonNull, s["preempted_id"])
            assertEquals("", s["reason"]!!.jsonPrimitive.content)
        }
    }

    @Test
    fun nguoiThuHaiCungCapThiBan() {
        val h = HostHarness()
        val a = h.register("User_A")
        val b = h.register("User_B")
        h.xin(a)
        h.xin(b)

        val d = h.last(b, "floor_denied")
        assertEquals("User_A", d["holder_id"]!!.jsonPrimitive.content)
        assertEquals("busy", d["reason"]!!.jsonPrimitive.content)
        assertTrue(h.received(b, "floor_granted").isEmpty())
    }

    @Test
    fun capCaoHonDuocChenNgang() {
        val h = HostHarness()
        val a = h.register("User_A")
        // Trưởng nhóm (nhom) nằm trong kênh chung của nhóm mình, cấp cao hơn tv
        val o = h.register("Chu_SK", organizer = true, extra = mapOf("team_role" to "nhom"))
        h.xin(a)
        h.xin(o)

        assertEquals("ch_general", h.last(o, "floor_granted")["channel_id"]!!.jsonPrimitive.content)
        val s = h.last(a, "floor_state")
        assertEquals("Chu_SK", s["holder_id"]!!.jsonPrimitive.content)
        assertEquals("User_A", s["preempted_id"]!!.jsonPrimitive.content)
        assertEquals("preempted", s["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun kenhKhongThuocVeThiTuChoi() {
        val h = HostHarness()
        val a = h.register("User_A")
        h.xin(a, "ch_01")

        val d = h.last(a, "floor_denied")
        assertEquals("not_member", d["reason"]!!.jsonPrimitive.content)
        assertEquals(JsonNull, d["holder_id"])
    }

    @Test
    fun quaSauMuoiGiayThiThuHoi() {
        val h = HostHarness()
        val a = h.register("User_A")
        val b = h.register("User_B")
        h.send(a, "type" to "floor_request", "channel_id" to "ch_general") // không keepalive
        h.advance(59.0)
        assertEquals(1, h.states(b).size)
        h.advance(1.0)

        val s = h.last(b, "floor_state")
        assertEquals(JsonNull, s["holder_id"])
        assertEquals("timeout", s["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun mayRotMangThiTraLuot() {
        val h = HostHarness()
        val a = h.register("User_A")
        val b = h.register("User_B")
        h.xin(a)
        h.advance(4.0)
        h.send(a, "type" to "floor_keepalive", "channel_id" to "ch_general")
        h.advance(4.0) // mới 4 giây từ lần báo cuối
        assertEquals(1, h.states(b).size)
        h.advance(1.0)
        assertEquals("stale", h.last(b, "floor_state")["reason"]!!.jsonPrimitive.content)

        // Ngắt kết nối: nhả ngay
        val c = h.register("User_C")
        h.xin(c)
        h.close(c)
        val s = h.last(b, "floor_state")
        assertEquals(JsonNull, s["holder_id"])
        assertEquals("left", s["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun nhaLuotChiNguoiGiu() {
        val h = HostHarness()
        val a = h.register("User_A")
        val b = h.register("User_B")
        h.xin(a)
        val before = h.states(b).size
        h.send(b, "type" to "floor_release", "channel_id" to "ch_general")
        assertEquals(before, h.states(b).size)

        h.send(a, "type" to "floor_release", "channel_id" to "ch_general")
        val s = h.last(b, "floor_state")
        assertEquals(JsonNull, s["holder_id"])
        assertEquals("released", s["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun pttChuyenTiepTrongSuKien() {
        val h = HostHarness()
        val a = h.register("User_A")
        val b = h.register("User_B")
        val x = h.register("User_X", extra = mapOf("event_pin" to "999999"))
        h.send(a, "type" to "ptt", "channel_id" to "ch_general", "talking" to true, "sender_id" to "gia_mao")

        val p = h.last(b, "ptt")
        assertEquals("User_A", p["sender_id"]!!.jsonPrimitive.content)
        assertEquals("ch_general", p["channel_id"]!!.jsonPrimitive.content)
        assertTrue(p["talking"]!!.jsonPrimitive.boolean)
        assertTrue(h.received(a, "ptt").isEmpty())
        assertTrue(h.received(x, "ptt").isEmpty())
    }
}
