"""
Kiểm tra tự động phần cảnh báo khẩn cấp của signaling_server.py:
chủ sự kiện phát "emergency" thì máy khác nhận "emergency_alert", kết thúc thì nhận "emergency_cancelled".

Chạy:  python -m unittest discover -s tests -v
"""

import asyncio
import json
import unittest

import websockets

from test_signaling_security import ServerTestBase, srv

PIN = "123456"


class EmergencyTest(ServerTestBase):
    async def join(self, user_id, organizer=False, event_pin=PIN):
        ws = await websockets.connect(self.url)
        self.sockets.append(ws)
        msg = {
            "type": "register", "user_id": user_id, "event_pin": event_pin,
            "display_name": f"Tên {user_id}", "role_title": "Tổng đạo diễn" if organizer else "",
            "device_key": f"khoa-rieng-cua-{user_id}-0123456789",
        }
        if organizer:
            msg.update(is_organizer=True, admin_code="ADM-TEST01")
        await ws.send(json.dumps(msg))
        await self.recv_type(ws, "webrtc_config")
        return ws

    async def assert_no(self, ws, msg_type, wait=0.4):
        try:
            while True:
                msg = json.loads(await asyncio.wait_for(ws.recv(), timeout=wait))
                self.assertNotEqual(msg.get("type"), msg_type, f"không được nhận '{msg_type}'")
        except asyncio.TimeoutError:
            pass

    async def test_organizer_alert_reaches_selected_members_only(self):
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        b = await self.join("User_B")
        await boss.send(json.dumps({"type": "emergency", "alert_id": "alert_1", "target_ids": ["User_A"]}))

        alert = await self.recv_type(a, "emergency_alert")
        self.assertEqual(alert["alert_id"], "alert_1")
        self.assertEqual(alert["from_id"], "User_Boss")
        self.assertEqual(alert["from_name"], "Tên User_Boss")
        self.assertEqual(alert["from_role"], "Tổng đạo diễn")
        self.assertEqual(alert["event_pin"], PIN)
        sent = await self.recv_type(boss, "emergency_sent")
        self.assertEqual(sent["delivered"], ["User_A"])
        await self.assert_no(b, "emergency_alert")

    async def test_empty_targets_means_whole_event_but_not_other_events(self):
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        other = await self.join("User_Other", event_pin="999999")
        await boss.send(json.dumps({"type": "emergency", "alert_id": "alert_all"}))
        await self.recv_type(a, "emergency_alert")
        sent = await self.recv_type(boss, "emergency_sent")
        self.assertEqual(sent["delivered"], ["User_A"])
        await self.assert_no(other, "emergency_alert")

    async def test_member_cannot_send_emergency(self):
        await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        b = await self.join("User_B")
        await a.send(json.dumps({"type": "emergency", "alert_id": "fake", "target_ids": ["User_B"]}))
        sent = await self.recv_type(a, "emergency_sent")
        self.assertEqual(sent["reason"], "not_organizer")
        self.assertEqual(sent["delivered"], [])
        await self.assert_no(b, "emergency_alert")

    async def test_cancel_reaches_targets_and_only_sender_can_cancel(self):
        boss = await self.join("User_Boss", organizer=True)
        a = await self.join("User_A")
        await boss.send(json.dumps({"type": "emergency", "alert_id": "alert_2", "target_ids": ["User_A"]}))
        await self.recv_type(a, "emergency_alert")
        await self.recv_type(boss, "emergency_sent")

        # Người nhận không được tự huỷ cảnh báo của người khác
        await a.send(json.dumps({"type": "emergency_cancel", "alert_id": "alert_2"}))
        await asyncio.sleep(0.2)
        self.assertIn("alert_2", srv.emergencies)

        await boss.send(json.dumps({"type": "emergency_cancel", "alert_id": "alert_2"}))
        cancelled = await self.recv_type(a, "emergency_cancelled")
        self.assertEqual(cancelled["alert_id"], "alert_2")
        self.assertNotIn("alert_2", srv.emergencies)


if __name__ == "__main__":
    unittest.main(verbosity=2)
