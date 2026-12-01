# Điện thoại tự làm máy chủ (không cần Internet) — Kế hoạch triển khai

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Khi không tới được máy chủ nào (Render, LAN), máy Android của chủ sự kiện tự chạy một máy chủ signaling ngay trong app, để các máy cùng hotspot/Wi-Fi tự tìm thấy và nói chuyện mà không cần laptop.

**Architecture:** Logic máy chủ viết lại bằng Kotlin thuần trong `shared/commonMain` dưới dạng một "lõi" không đụng socket (`SignalingHostCore`: nhận chuỗi JSON vào, trả danh sách gói tin ra), kiểm thử hoàn toàn bằng `commonTest`. Phần mạng chỉ có trên Android (`shared/androidMain`, thư viện Java-WebSocket) bọc lõi đó, kèm quảng bá mDNS `_bodam._tcp`. Bộ giám sát kết nối trong `DamThoaiCallManager` quyết định khi nào bật/tắt máy chủ trên máy; máy thành viên không đổi gì, vì đã biết tự tìm máy chủ trong LAN.

**Tech Stack:** Kotlin Multiplatform, kotlinx.serialization (JsonObject), coroutines, Java-WebSocket `org.java-websocket:Java-WebSocket:1.6.0` (chỉ Android), NsdManager (mDNS).

**Spec:** Mục **Thiết kế** ngay dưới đây (chưa có tài liệu riêng). Hành vi chuẩn của máy chủ là `signaling_server.py` + bộ test `tests/` — lõi Kotlin phải trả đúng các gói tin như bản Python.

---

## Thiết kế (spec)

1. **Ai làm máy chủ:** chỉ máy **chủ sự kiện** (có mã quản trị), chỉ **Android**, chỉ khi:
   không có địa chỉ "Máy chủ riêng" có hiệu lực, công tắc "Mạng nội bộ" đang bật, và một vòng tìm máy chủ
   (Render → địa chỉ lần trước → quét LAN/mDNS) **không thấy gì**. Thành viên không bao giờ tự làm máy chủ
   (tránh mỗi máy một máy chủ riêng, không thấy nhau).
2. **Máy chủ trên máy:** nghe cổng `8765` trên mọi giao diện mạng (`0.0.0.0`), quảng bá mDNS `_bodam._tcp.`
   tên `BoDamPhone-<Build.MODEL>`. Máy chủ sự kiện tự kết nối vào `ws://127.0.0.1:8765` như một máy thường.
3. **Phạm vi giao thức:** đúng các gói tin bản Python đang xử lý — `register`, `offer`/`answer`/`ice_candidate`,
   `ptt`, `floor_request`/`floor_release`/`floor_keepalive`, `set_seat`, `kick`, `emergency`/`emergency_cancel`;
   và các gói trả về: `webrtc_config`, `user_list`, `event_info`, `floor_granted`/`floor_denied`/`floor_state`,
   `seat_assigned`, `set_seat_denied`, `kicked`, `organizer_denied`, `event_not_found`, `emergency_*`.
4. **Khác bản Python (có chủ ý):**
   - Chỉ phục vụ **một sự kiện** (PIN của chủ sự kiện). Đăng ký với PIN khác → `event_not_found`, không vào sự kiện.
   - Không lưu file trạng thái; không có `SIGNALING_TOKEN` (bỏ qua trường `token`); không có `/healthz`.
   - `webrtc_config` gửi `ice_servers: []` (không có Internet; máy trong LAN nối thẳng bằng địa chỉ nội bộ).
   - **Luôn bắt buộc chữ ký vai trò** (như `REQUIRE_SEAT_SIG=1`): máy chủ trên máy biết mã quản trị.
5. **Nhường cho máy chủ đám mây:** khi đang làm máy chủ, cứ **30 giây** kiểm tra Render (nếu công tắc "Internet" bật).
   Render sống → tắt máy chủ trên máy; mọi máy (kể cả chính nó) mất kết nối và tự tìm lại → cùng về Render.
6. **Giao diện:** màn Cài đặt → Kết nối, dòng "Máy chủ hiện tại" hiện **"Máy này đang làm máy chủ"** và
   **"N người đang kết nối"**. Banner trạng thái máy chủ không coi đây là lỗi.
7. **Giới hạn chấp nhận:** iOS không làm máy chủ (chỉ là thành viên). Chủ sự kiện thoát hẳn app thì máy chủ tắt;
   khi mở lại, máy chủ chạy lại với trạng thái trống, các máy tự đăng ký lại (giữ vai trò nhờ `seat_sig`).

## Global Constraints

- Cổng: `8765` (`ServerLocator.DEFAULT_PORT`). Loại dịch vụ mDNS: `_bodam._tcp.` (như `MdnsDiscoveryManager.SERVICE_TYPE`).
- Hằng số lượt nói giống Python: `ROLE_PRIORITY = ban 3, nhom 2, tv 1`; `FLOOR_MAX_SECONDS = 60.0`; `FLOOR_STALE_SECONDS = 5.0`.
- Kênh: `ch_01` (Ban chỉ huy), `ch_general` (Kênh chung), kênh khẩn cấp `sos_<alert_id>` — dùng hằng số có sẵn trong `TeamChannels`.
- Chữ ký vai trò: dùng `SeatSignature.sign(...)` có sẵn (`shared/.../data/qr/SeatSignature.kt`), không viết lại.
- Tên trường JSON: snake_case, **đúng từng chữ** như `signaling_server.py`; app đọc bằng `SignalingModels.kt` có sẵn.
- `minSdk 24`, `targetSdk 34`. Không thêm thư viện nào vào `commonMain`.
- Build/test: `export JAVA_HOME="$HOME/.jdks/jbr-17.0.14"` (Gradle 8.14.3 không chạy được với JBR Java 25 của Android Studio).
- Lời nhắn hiện cho người dùng viết tiếng Việt có dấu; chú thích code tiếng Việt như phần còn lại của dự án.

## Review Focus

1. **Hai máy chủ cùng lúc trong một mạng** (một laptop chạy `signaling_server.py` bật sau khi điện thoại đã làm máy chủ): thành viên mới có thể vào laptop, chủ sự kiện ở máy mình → không thấy nhau. Mong đợi: khi đang làm máy chủ, lần kiểm tra 30 giây cũng quét LAN; thấy máy chủ khác thì nhường. Test: `HostingPolicyTest.nhuongKhiThayMayChuKhacTrongLan` (Task 6).
2. **Cổng 8765 đã bị chiếm** (app khác, hoặc lần chạy trước chưa đóng hẳn): mong đợi `start()` trả `false`, app báo "Không kết nối được" như cũ, không crash. Test: `AndroidLocalServerHostTest.congBiChiemThiTraFalse` (Task 5).
3. **Máy giữ lượt nói rồi rớt mạng / thoát app**: mong đợi lượt nói được trả sau ≤ 5 giây (stale) hoặc ngay khi socket đóng, cảnh báo khẩn cấp của người đó kết thúc. Test: `HostFloorTest.mayRotMangThiTraLuot`, `HostEmergencyTest.nguoiGoiThoatThiKetThuc` (Task 2, 4).
4. **Gói tin rác / thiếu trường / JSON hỏng**: mong đợi bỏ qua gói đó, kết nối vẫn sống. Test: `HostCoreTest.goiTinHongBiBoQua` (Task 1).
5. **Chủ sự kiện mất quyền khi máy đang làm máy chủ** (khôi phục quyền trên máy khác): máy chủ vẫn chạy trên máy cũ nhưng máy cũ thành thành viên. Mong đợi: máy không còn là chủ sự kiện thì tắt máy chủ của mình. Test: `HostingPolicyTest.khongConLaChuSuKienThiTat` (Task 6).

---

## Cấu trúc file

| File | Trách nhiệm |
|---|---|
| `shared/src/commonMain/kotlin/com/example/damthoai/host/HostModels.kt` (tạo) | `HostedEvent`, `HostOutbound`, hồ sơ máy (`HostProfile`), lượt nói (`HostFloor`), cảnh báo (`HostEmergency`) |
| `shared/.../host/HostPayloads.kt` (tạo) | Hàm dựng JSON trả về (một hàm cho mỗi loại gói), mỗi hàm ghi số dòng bản Python tương ứng |
| `shared/.../host/SignalingHostCore.kt` (tạo) | Bộ điều phối: `onOpen` / `onMessage` / `onClose` / `onTick`; đăng ký, danh sách thành viên, chuyển tiếp P2P |
| `shared/.../host/HostFloorControl.kt` (tạo) | Xin/nhả/giữ lượt nói, chen ngang theo vai trò, dọn lượt kẹt |
| `shared/.../host/HostAdmin.kt` (tạo) | Xác thực chủ sự kiện, giữ user_id theo device_key, chữ ký vai trò, `set_seat`, `kick` |
| `shared/.../host/HostEmergencyControl.kt` (tạo) | Cảnh báo khẩn cấp, kênh `sos_<alert_id>` |
| `shared/.../platform/LocalServerHost.kt` (tạo) | Giao diện nền tảng: bật/tắt máy chủ trên máy |
| `shared/src/androidMain/kotlin/com/example/damthoai/host/AndroidLocalServerHost.kt` (tạo) | Bọc lõi bằng Java-WebSocket, đồng hồ dọn lượt 1 giây |
| `app/src/main/java/com/example/damthoai/network/MdnsAdvertiser.kt` (tạo) | Quảng bá `_bodam._tcp.` bằng NsdManager |
| `shared/.../service/HostingPolicy.kt` (tạo) | Hàm thuần quyết định bật/tắt/nhường máy chủ |
| `shared/.../service/DamThoaiCallManager.kt` (sửa) | Bộ giám sát kết nối dùng `HostingPolicy` + `LocalServerHost` |
| `shared/.../platform/PlatformServices.kt` (sửa) | Thêm `localServerHost: LocalServerHost? = null` |
| `app/.../platform/AndroidPlatform.kt` (sửa) | Cài `AndroidLocalServerHost` |
| `shared/.../ui/screens/RemainingScreens.kt` (sửa) | Dòng "Máy này đang làm máy chủ · N người" |
| `shared/src/commonTest/kotlin/com/example/damthoai/host/*Test.kt` (tạo) | Test lõi qua `HostHarness` |
| `shared/src/androidUnitTest/kotlin/com/example/damthoai/host/AndroidLocalServerHostTest.kt` (tạo) | Test đầu–cuối qua socket thật |

Lõi tách nhiều file theo việc (đăng ký / lượt nói / quản trị / khẩn cấp) vì bản Python ~1000 dòng; một file Kotlin dồn hết sẽ khó đọc và khó review.

---

### Task 1: Lõi máy chủ — đăng ký, danh sách thành viên, chuyển tiếp P2P

**Files:**
- Create: `shared/src/commonMain/kotlin/com/example/damthoai/host/HostModels.kt`
- Create: `shared/src/commonMain/kotlin/com/example/damthoai/host/HostPayloads.kt`
- Create: `shared/src/commonMain/kotlin/com/example/damthoai/host/SignalingHostCore.kt`
- Test: `shared/src/commonTest/kotlin/com/example/damthoai/host/HostHarness.kt`, `HostCoreTest.kt`

**Interfaces:**
- Produces:
  - `data class HostedEvent(val pin: String, val adminCode: String, val eventName: String, val catalog: List<CatalogEntry>?)` (`CatalogEntry` có sẵn trong `SignalingModels.kt`)
  - `data class HostOutbound(val conn: Int, val text: String, val closeCode: Int? = null, val closeReason: String = "")`
  - `class SignalingHostCore(event: HostedEvent, clock: () -> Double)` với
    `fun onOpen(conn: Int)`, `fun onMessage(conn: Int, text: String): List<HostOutbound>`,
    `fun onClose(conn: Int): List<HostOutbound>`, `fun onTick(): List<HostOutbound>`, `val onlineCount: Int`
  - Bên trong lõi: `profiles: MutableMap<String, HostProfile>`, `connOf: MutableMap<String, Int>`, `userOf: MutableMap<Int, String>`;
    `internal fun broadcast(payload: JsonObject, exclude: String? = null): List<HostOutbound>`;
    `internal fun channelsOf(userId: String): Set<String>` (port `user_channels`, dòng 617) — Task 2, 3, 4 dùng.
  - Test: `class HostHarness(event: HostedEvent = HostHarness.EVENT)` với `connect(): Int`,
    `send(conn: Int, vararg pairs: Pair<String, Any?>)`, `received(conn: Int, type: String): List<JsonObject>`,
    `last(conn: Int, type: String): JsonObject`, `advance(seconds: Double)` (gọi `onTick`), `close(conn: Int)`,
    `register(userId: String, organizer: Boolean = false, extra: Map<String, Any?> = emptyMap()): Int`.
    `HostHarness.EVENT = HostedEvent("123456", "ADM-TEST01", "Đêm nhạc", null)`.

- [ ] **Step 1: Viết test thất bại** — `HostCoreTest`:
  - `dangKyNhanCauHinhVaDanhSach`: `register("User_A")` → nhận `webrtc_config` có `ice_servers` là mảng rỗng; nhận `event_info` với `event_pin = "123456"`, `event_name = "Đêm nhạc"`, `found = true`; nhận `user_list` có `users = ["User_A"]`.
  - `thanhVienMoiVaoThiMoiNguoiNhanDanhSach`: A rồi B đăng ký → `last(a, "user_list").users` chứa cả `User_A`, `User_B`; mỗi `members[i]` có đủ các khoá `user_id, display_name, role_title, is_organizer, team_role, channel_id, channel_name, conn_id`.
  - `pinKhacThiKhongVaoSuKien`: đăng ký `event_pin = "999999"`, `verify_event = true` → nhận `event_not_found` với `event_pin = "999999"`; `user_list` của A không chứa người đó.
  - `chuyenTiepOfferDungNguoiNhan`: A gửi `{"type":"offer","target_id":"User_B","sdp":"x"}` → B nhận `offer` có `from_id = "User_A"`, `sdp = "x"`; A không nhận gì thêm.
  - `ngatKetNoiThiDanhSachCapNhat`: `close(b)` → `last(a, "user_list").users == ["User_A"]`, `onlineCount == 1`.
  - `goiTinHongBiBoQua`: gửi `"không phải json"`, `"[1,2]"`, `{"type":"offer"}` khi chưa đăng ký → không trả gì, không ném lỗi; sau đó `register` vẫn chạy bình thường.
- [ ] **Step 2: Chạy test, xác nhận thất bại**
  Run: `./gradlew :shared:testDebugUnitTest --tests "com.example.damthoai.host.HostCoreTest"`
  Expected: FAIL — `Unresolved reference: SignalingHostCore`.
- [ ] **Step 3: Cài đặt** — port đúng hành vi các hàm Python: `handle_register` (dòng 428–578, bỏ phần token/lưu file), `members_of` (165), `event_info_payload` (334), `notify_user_list` (413), `route_peer_message` (580), nhánh `finally` của `signaling_handler` (902). Mỗi hàm dựng JSON trong `HostPayloads.kt` ghi chú `// signaling_server.py: <tên hàm>`. `conn_id` tăng mỗi socket mới như Python. `PIN != event.pin` → gửi `event_not_found` (nếu `verify_event`) và lưu hồ sơ với `event_pin = ""` (không nằm trong `user_list`).
- [ ] **Step 4: Chạy test, xác nhận qua**
  Run: lệnh ở Step 2. Expected: PASS (6 test).
- [ ] **Step 5: Commit**
  `git add shared/src/commonMain/kotlin/com/example/damthoai/host shared/src/commonTest/kotlin/com/example/damthoai/host && git commit -m "Loi may chu tren dien thoai: dang ky, danh sach, chuyen tiep P2P"`

### Task 2: Lượt nói (floor control) và PTT

**Files:**
- Create: `shared/src/commonMain/kotlin/com/example/damthoai/host/HostFloorControl.kt`
- Modify: `shared/.../host/SignalingHostCore.kt` (gọi vào floor ở `onMessage`, `onClose`, `onTick`)
- Test: `shared/src/commonTest/kotlin/com/example/damthoai/host/HostFloorTest.kt`

**Interfaces:**
- Consumes: `SignalingHostCore.channelsOf`, `broadcast`, `HostHarness` (Task 1).
- Produces: `internal class HostFloorControl(core: SignalingHostCore, clock: () -> Double)` với
  `request(userId, data): List<HostOutbound>`, `release(userId, channelId): List<HostOutbound>`,
  `keepalive(userId, channelId)`, `watchdog(): List<HostOutbound>`,
  `releaseAllOf(userId: String, keepChannels: Set<String> = emptySet()): List<HostOutbound>` — Task 3, 4 dùng.

- [ ] **Step 1: Viết test thất bại** — `HostFloorTest`:
  - `xinLuotKhiTrongThiDuoc`: thành viên `ch_general` gửi `floor_request{channel_id:"ch_general", keepalive:true}` → nhận `floor_granted{channel_id:"ch_general"}`; mọi người trong sự kiện nhận `floor_state{channel_id:"ch_general", holder_id:"User_A", preempted_id:null, reason:""}`.
  - `nguoiThuHaiCungCapThiBan`: A giữ lượt, B (cùng cấp `tv`) xin → B nhận `floor_denied{holder_id:"User_A", reason:"busy"}`.
  - `capCaoHonDuocChenNgang`: A (`tv`) giữ `ch_general`, chủ sự kiện (`ban`) xin → được; `floor_state.preempted_id = "User_A"`, `reason = "preempted"`.
  - `kenhKhongThuocVeThiTuChoi`: thành viên xin `ch_01` → `floor_denied{reason:"not_member", holder_id:null}`.
  - `quaSauMuoiGiayThiThuHoi`: giữ lượt, `advance(60.0)` → `floor_state{holder_id:null, reason:"timeout"}`.
  - `mayRotMangThiTraLuot`: giữ lượt có `keepalive:true`, không gửi `floor_keepalive`, `advance(5.0)` → `reason:"stale"`; trường hợp khác: `close(a)` → `floor_state{holder_id:null}` gửi ngay.
  - `nhaLuotChiNguoiGiu`: B gửi `floor_release` kênh A đang giữ → không đổi gì; A gửi → `reason:"released"`.
  - `pttChuyenTiepTrongSuKien`: port test hành vi `relay_ptt` (dòng 731): gói `ptt` của A tới B kèm `from_id`.
- [ ] **Step 2: Chạy test, xác nhận thất bại** — `--tests "com.example.damthoai.host.HostFloorTest"`; Expected: FAIL.
- [ ] **Step 3: Cài đặt** — port `handle_floor_request` (638), `handle_floor_release` (677), `release_floor` (683), `handle_floor_keepalive` (691), `floor_watchdog` (699; ở đây gọi từ `onTick`), `release_floors_of` (720), `relay_ptt` (731), `floor_state_payload` (628). Khoá lượt nói chỉ là `channelId` (một sự kiện). Hằng số theo Global Constraints.
- [ ] **Step 4: Chạy test, xác nhận qua** — Expected: PASS (8 test), `HostCoreTest` vẫn PASS.
- [ ] **Step 5: Commit** — `git commit -m "Loi may chu tren dien thoai: luot noi va PTT"`

### Task 3: Quản trị — chủ sự kiện, giữ ID, chữ ký vai trò, đổi vai trò, xoá người

**Files:**
- Create: `shared/src/commonMain/kotlin/com/example/damthoai/host/HostAdmin.kt`
- Modify: `shared/.../host/SignalingHostCore.kt`
- Test: `shared/src/commonTest/kotlin/com/example/damthoai/host/HostAdminTest.kt`

**Interfaces:**
- Consumes: `HostFloorControl.releaseAllOf`, `broadcast`, `SeatSignature.sign(adminCode, pin, teamRole, channelId)`.
- Produces: `internal class HostAdmin(core: SignalingHostCore)` với `verifyOrganizer(userId, data): Pair<Boolean, List<HostOutbound>>`, `claimUserId(userId, deviceKey): Boolean`, `enforceSeat(userId): List<HostOutbound>`, `setSeat(userId, data): List<HostOutbound>`, `kick(userId, data): List<HostOutbound>`.

- [ ] **Step 1: Viết test thất bại** — `HostAdminTest` (mỗi test port từ test Python cùng tên ý nghĩa):
  - `dungMaQuanTriLaChuSuKien` / `saiMaVaoNhuThanhVien`: `admin_code = "ADM-TEST01"` → `is_organizer = true` trong `user_list`; `"ADM-SAI000"` → nhận `organizer_denied{reason:"bad_code"}`, vẫn ở sự kiện với `is_organizer = false`.
  - `khoiPhucTrenMayMoiThiMayCuMatQuyen`: port `verify_organizer` nhánh `restore` → máy cũ nhận `organizer_denied{reason:"revoked"}`.
  - `taoSuKienTrungPinBiBao`: port `test_new_event_with_taken_pin_is_told_to_pick_another` → `organizer_denied{reason:"pin_taken"}` khi `new_event = true` và mã khác.
  - `keGiaMaoKhongChiemDuocId`: port `test_thief_cannot_take_over_online_user` → socket thứ hai cùng `user_id` khác `device_key` bị đóng với `closeCode = 4009`, lý do `"user_id taken"` (`CLOSE_USER_ID_TAKEN`, dòng 73); `user_id` dài quá / rỗng → `4002` `"bad user_id"` (`CLOSE_BAD_REQUEST`).
  - `tuKhaiTruongBanBiHa`: port `test_self_declared_truong_ban_is_downgraded` → nhận `seat_assigned{team_role:"tv", channel_id:"ch_general", reason:"unverified"}`.
  - `qrCoChuKyGiuVaiTro`: `team_role:"nhom"`, `channel_id:"ch_02"`, `seat_sig = SeatSignature.sign("ADM-TEST01","123456","nhom","ch_02")` → không nhận `seat_assigned`.
  - `doiVaiTroGuiKemChuKy`: chủ sự kiện `set_seat` → người kia nhận `seat_assigned` có `sig` = chữ ký đúng.
  - `doiVaiTroKenhKhongHopLeBiTuChoi`: port `test_set_seat_rejects_unknown_command_and_sos_channels` với `HostedEvent(catalog = listOf(CatalogEntry("ch_02","Sân khấu")))`.
  - `xoaNguoiKhoiSuKien`: port `handle_kick` (743) → người bị xoá nhận `kicked`, biến khỏi `user_list`, không đăng ký lại được (`banned`).
- [ ] **Step 2: Chạy test, xác nhận thất bại** — `--tests "com.example.damthoai.host.HostAdminTest"`; Expected: FAIL.
- [ ] **Step 3: Cài đặt** — port `claim_user_id` (89, giữ trong bộ nhớ, không cần băm), `reject` (102), `verify_organizer` (368), `seat_verified` / `enforce_seat` (212–245, **luôn bắt buộc**), `seat_assigned_payload` (247), `catalog_fix` / `apply_catalog_fix` (263–300), `handle_set_seat` (848), `handle_kick` (743), `kicked_payload` (346). Chữ ký dùng `SeatSignature.sign`.
- [ ] **Step 4: Chạy test, xác nhận qua** — Expected: PASS; test Task 1–2 vẫn PASS.
- [ ] **Step 5: Commit** — `git commit -m "Loi may chu tren dien thoai: chu su kien, chu ky vai tro, doi vai tro, xoa nguoi"`

### Task 4: Cảnh báo khẩn cấp và kênh SOS

**Files:**
- Create: `shared/src/commonMain/kotlin/com/example/damthoai/host/HostEmergencyControl.kt`
- Modify: `shared/.../host/SignalingHostCore.kt` (`channelsOf` cộng thêm kênh `sos_` đang mở; `onClose` kết thúc cảnh báo của người rời)
- Test: `shared/src/commonTest/kotlin/com/example/damthoai/host/HostEmergencyTest.kt`

**Interfaces:**
- Consumes: `HostFloorControl.release`, `broadcast`.
- Produces: `internal class HostEmergencyControl(core: SignalingHostCore)` với `send(userId, data)`, `cancel(userId, data)`, `endAllFrom(userId)`, `sosChannelsOf(userId): Set<String>` (đều trả `List<HostOutbound>` trừ hàm cuối).

- [ ] **Step 1: Viết test thất bại** — port 1-1 bảy test trong `tests/test_emergency.py` (bỏ phần "sự kiện khác", thay bằng: người đăng ký PIN khác không nhận cảnh báo):
  `chiNguoiDuocChonNhan`, `danhSachRongLaCaSuKien`, `thanhVienKhongGuiDuoc`, `chiNguoiGuiDuocKetThuc`, `kenhSosChoNoiXuyenVaiTro`, `ketThucThiDongKenhSosVaTraLuot`, `nguoiGoiThoatThiKetThuc` — cùng giá trị trường (`alert_id`, `from_id`, `from_name`, `from_role`, `delivered`, `reason`) như bản Python.
- [ ] **Step 2: Chạy test, xác nhận thất bại** — `--tests "com.example.damthoai.host.HostEmergencyTest"`; Expected: FAIL.
- [ ] **Step 3: Cài đặt** — port `handle_emergency` (781), `handle_emergency_cancel` (825), `end_emergency` (834), `sos_channel` (612).
- [ ] **Step 4: Chạy test, xác nhận qua** — Expected: PASS; toàn bộ `com.example.damthoai.host.*` PASS.
- [ ] **Step 5: Commit** — `git commit -m "Loi may chu tren dien thoai: canh bao khan cap"`

### Task 5: Chạy máy chủ thật trên Android (socket + mDNS)

**Files:**
- Create: `shared/src/commonMain/kotlin/com/example/damthoai/platform/LocalServerHost.kt`
- Create: `shared/src/androidMain/kotlin/com/example/damthoai/host/AndroidLocalServerHost.kt`
- Create: `app/src/main/java/com/example/damthoai/network/MdnsAdvertiser.kt`
- Modify: `gradle/libs.versions.toml` (thêm `java-websocket = "1.6.0"`), `shared/build.gradle.kts` (`androidMain.dependencies`), `shared/.../platform/PlatformServices.kt`, `app/.../platform/AndroidPlatform.kt`
- Test: `shared/src/androidUnitTest/kotlin/com/example/damthoai/host/AndroidLocalServerHostTest.kt` (thêm `implementation(libs.java.websocket)` cho `androidUnitTest` nếu cần client trong test)

**Interfaces:**
- Consumes: `SignalingHostCore`, `HostedEvent`, `HostOutbound` (Task 1).
- Produces:
  ```kotlin
  interface LocalServerHost {
      /** Bật máy chủ cho [event] ở [port]; false nếu không mở được cổng. Đang chạy thì tắt bản cũ trước. */
      suspend fun start(event: HostedEvent, port: Int = ServerLocator.DEFAULT_PORT): Boolean
      suspend fun stop()
      val running: StateFlow<Boolean>
      /** Số máy đang kết nối (để hiện "N người"). */
      val clients: StateFlow<Int>
  }
  ```
  `PlatformServices(..., localServerHost: LocalServerHost? = null)`; Android: `AndroidLocalServerHost(advertise: (port: Int) -> Unit, unadvertise: () -> Unit)`; `MdnsAdvertiser(context).register(port)` / `.unregister()`.

- [ ] **Step 1: Viết test thất bại** — `AndroidLocalServerHostTest` (JVM, socket thật trên `127.0.0.1`, cổng trống lấy bằng `ServerSocket(0)`):
  - `dangKyQuaSocketNhanDanhSach`: `start(HostHarness.EVENT, port)` == `true`; client Java-WebSocket gửi `register` → nhận `webrtc_config` rồi `user_list`; `clients.value == 1`.
  - `congBiChiemThiTraFalse`: giữ cổng bằng `ServerSocket(port)` → `start(...)` == `false`, `running.value == false`.
  - `tatThiDongMoiKetNoi`: `stop()` → client nhận `onClose`; `running.value == false`; `start` lại cùng cổng được ngay (`setReuseAddr(true)`).
  - `donLuotKetTheoDongHo`: giữ lượt có `keepalive`, chờ thật 6 giây → client nhận `floor_state{reason:"stale"}` (đồng hồ 1 giây gọi `onTick`).
- [ ] **Step 2: Chạy test, xác nhận thất bại** — `./gradlew :shared:testDebugUnitTest --tests "com.example.damthoai.host.AndroidLocalServerHostTest"`; Expected: FAIL.
- [ ] **Step 3: Cài đặt** — lớp con `WebSocketServer(InetSocketAddress(port))`: `onOpen/onMessage/onClose` gọi lõi rồi gửi mọi `HostOutbound` (có `closeCode` thì `conn.close(code, reason)`); mọi lời gọi lõi chạy trên **một** luồng (`Dispatchers.Default.limitedParallelism(1)`) vì lõi không an toàn đa luồng; `start()` chờ `onStart` hoặc `onError` (lỗi bind → `false`); đồng hồ `onTick` mỗi 1 giây; `setConnectionLostTimeout(20)` như `ping_interval=20` của Python. `MdnsAdvertiser` dùng `NsdManager.registerService` với `serviceType = "_bodam._tcp."`, tên `BoDamPhone-${Build.MODEL}`.
- [ ] **Step 4: Chạy test, xác nhận qua** — Expected: PASS (4 test). Rồi `./gradlew :app:assembleDebug` build được.
- [ ] **Step 5: Commit** — `git commit -m "Chay may chu tren dien thoai Android (Java-WebSocket + mDNS)"`

### Task 6: Bộ giám sát kết nối tự bật / nhường máy chủ, và giao diện

**Files:**
- Create: `shared/src/commonMain/kotlin/com/example/damthoai/service/HostingPolicy.kt`
- Modify: `shared/.../service/DamThoaiCallManager.kt` (`startConnectionSupervisor`, `stayConnectedUntilDropped`, `leaveEvent`, xử lý `OrganizerDenied`)
- Modify: `shared/.../network/ServerLocator.kt` (`excludeHosts`), `shared/.../platform/PlatformServices.kt` (`LanProbe.ownLanIps`), `app/.../network/AndroidLanProbe.kt`
- Modify: `shared/.../ui/screens/RemainingScreens.kt` (dòng "Máy chủ hiện tại"), `shared/.../ui/components/ServerStatusBanner.kt` nếu banner coi `127.0.0.1` là bất thường
- Test: `shared/src/commonTest/kotlin/com/example/damthoai/service/HostingPolicyTest.kt`, `app/src/test/java/com/example/damthoai/ServerLocatorTest.kt`

**Interfaces:**
- Consumes: `LocalServerHost` (Task 5), `ServerLocator.locate`, `ServerLocator.isServerAlive`, `DamThoaiCallManager.manualServerUrl()`, `AppStartPrefs.isInternetEnabled()/isLocalNetworkEnabled()/isOrganizer()/getAdminCode()/getCatalog()`.
- Produces:
  ```kotlin
  object HostingPolicy {
      const val LOCAL_URL = "ws://127.0.0.1:8765"
      const val YIELD_CHECK_MS = 30_000L
      fun shouldStartHosting(isOrganizer: Boolean, hasManualServer: Boolean, lanEnabled: Boolean, canHost: Boolean, searchFoundNothing: Boolean): Boolean
      /** Đang làm máy chủ: có nên tắt để nhường không. */
      fun shouldStopHosting(isOrganizer: Boolean, cloudAlive: Boolean, otherLanServerFound: Boolean): Boolean
  }
  ```
  `DamThoaiCallManager.hostingLocally: StateFlow<Boolean>`, `hostedClients: StateFlow<Int>` (lấy từ `localServerHost`, null → `false`/`0`).

- [ ] **Step 1: Viết test thất bại** — `HostingPolicyTest`:
  - `chuSuKienKhongThayMayChuThiBat`: `(true, false, true, true, true)` → `true`.
  - `thanhVienKhongBaoGioBat`: `isOrganizer=false` → `false`.
  - `coMayChuRiengThiKhongBat`, `tatMangNoiBoThiKhongBat`, `iosKhongBat` (`canHost=false`), `vanTimThayMayChuThiKhongBat` (`searchFoundNothing=false`) → `false`.
  - `nhuongKhiRenderSongLai`: `shouldStopHosting(true, cloudAlive=true, false)` → `true`.
  - `nhuongKhiThayMayChuKhacTrongLan`: `shouldStopHosting(true, false, otherLanServerFound=true)` → `true`.
  - `khongConLaChuSuKienThiTat`: `shouldStopHosting(false, false, false)` → `true`.
  - `binhThuongThiGiu`: `shouldStopHosting(true, false, false)` → `false`.
- [ ] **Step 2: Chạy test, xác nhận thất bại** — `--tests "com.example.damthoai.service.HostingPolicyTest"`; Expected: FAIL.
- [ ] **Step 3: Cài đặt `HostingPolicy`** (hai hàm là phép AND/OR của các tham số như test mô tả).
- [ ] **Step 4: Nối vào bộ giám sát** — trong vòng lặp `startConnectionSupervisor`, sau khi `locate` trả `null` và **trước** khi báo `NotFound`: nếu `shouldStartHosting(...)` thì `localServerHost.start(HostedEvent(pin, adminCode, eventName, catalog?.map { CatalogEntry(it.id, it.name) }))`, rồi `connectTo(HostingPolicy.LOCAL_URL)`; thành công thì `continue`. Trong `stayConnectedUntilDropped`, khi URL đang dùng là `LOCAL_URL`: thay vòng giữ thức Render bằng vòng mỗi `YIELD_CHECK_MS` kiểm tra `isServerAlive(cloudUrl)` (nếu Internet bật) và `locate(emptyList(), searchLan = true, excludeHosts = ownLanIps)` — **bắt buộc loại chính máy mình**, vì mDNS sẽ thấy dịch vụ máy này đang quảng bá và máy sẽ "nhường cho chính nó" rồi bật lại liên tục. Thêm tham số `excludeHosts: Set<String> = emptySet()` vào `ServerLocator.locate`/`locateOnLan` (bỏ kết quả mDNS hoặc quét cổng có host thuộc tập này) và `fun ownLanIps(): Set<String> = emptySet()` (có thân mặc định, để `IosLanProbe` và các bản giả trong test không phải sửa) vào `LanProbe` trong `PlatformServices.kt`; Android: các IPv4 nội bộ mà `AndroidLanProbe.lanScanTargets` đang tính (`ownIps`). Test thêm vào `app/src/test/java/com/example/damthoai/ServerLocatorTest.kt`: `boQuaMayChuCuaChinhMinhTrenMdns` — mDNS giả phát `DiscoveredServer("BoDamPhone-X", "192.168.43.1", 8765)`, `excludeHosts = setOf("192.168.43.1")` → `locate` trả `null`. `shouldStopHosting` → `localServerHost.stop()` (socket của mọi máy đóng, bộ giám sát tự tìm lại). `leaveEvent()` và nhánh `OrganizerDenied` gọi `localServerHost?.stop()`. **Không** lưu `LOCAL_URL` vào `setLastServerUrl`.
- [ ] **Step 5: Giao diện** — `ServerStatus.Connected(LOCAL_URL)` hiển thị tiêu đề "Máy này đang làm máy chủ", phụ đề "Không có Internet · $hostedClients người đang kết nối"; banner không hiện cảnh báo cho trạng thái này.
- [ ] **Step 6: Chạy toàn bộ test + build** —
  Run: `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :shared:compileKotlinIosSimulatorArm64 :shared:testDebugUnitTest :app:testDebugUnitTest -q && python -m unittest discover -s tests`
  Expected: không lỗi; Python vẫn `OK` (không đổi máy chủ Python).
- [ ] **Step 7: Commit** — `git commit -m "Chu su kien tu lam may chu khi khong co Internet, nhuong lai khi co Render"`

### Task 7: Thử thật trên hai điện thoại và tài liệu

**Files:**
- Modify: `readme.md` (mục mới "Không có Internet")

- [ ] **Step 1: Thử 2 máy Android, không SIM data, không Wi-Fi có Internet** — máy A (chủ sự kiện) bật hotspot, máy B vào hotspot đó. Kiểm và ghi kết quả từng dòng:
  1. A tạo/vào sự kiện → trong ≤ 20 giây màn Kết nối của A hiện "Máy này đang làm máy chủ".
  2. B nhập PIN → vào được, A thấy "1 người đang kết nối", hai bên thấy nhau trong danh sách.
  3. Giữ PTT hai chiều → nghe được tiếng (WebRTC trong LAN, không STUN).
  4. A gọi khẩn cấp B → B rung, trả lời, nói được qua kênh SOS.
  5. A tắt màn hình 2 phút → B vẫn nói/nghe được (dịch vụ nền `DamThoaiCallService` giữ máy chủ).
  6. A bật lại dữ liệu di động → trong ≤ 60 giây cả A và B chuyển sang Render (màn Kết nối hiện `wss://...onrender.com`).
  7. Lặp lại 1–3 khi **B** là máy phát hotspot và A là máy vào hotspot.
- [ ] **Step 2: Ghi `readme.md`** — mục "Không có Internet": cách dùng (chủ sự kiện là máy Android, mọi máy chung hotspot/Wi-Fi), giới hạn (iOS không làm máy chủ; chủ sự kiện thoát app thì mất kết nối; chỉ một sự kiện), và kết quả thử ở Step 1.
- [ ] **Step 3: Commit** — `git commit -m "Tai lieu che do khong co Internet"`
