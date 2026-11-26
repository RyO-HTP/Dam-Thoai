package com.example.damthoai.ui.screens

import org.jetbrains.compose.resources.DrawableResource
import com.example.damthoai.ui.components.AppToast
import androidx.compose.foundation.background
import io.ktor.http.encodeURLParameter
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import com.example.damthoai.util.rememberTextClipboard
import com.example.damthoai.platform.LocalPlatformUi
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.damthoai.resources.*
import com.example.damthoai.data.AppStartPrefs
import com.example.damthoai.data.Channel
import com.example.damthoai.data.Event
import com.example.damthoai.data.Member
import com.example.damthoai.data.MemberLevel
import com.example.damthoai.data.Seat
import com.example.damthoai.data.TeamChannels
import com.example.damthoai.data.TeamRole
import com.example.damthoai.data.seatFor
import com.example.damthoai.data.qr.ChannelQrLink
import com.example.damthoai.ui.channels.ChannelItemUiState
import com.example.damthoai.ui.channels.ChannelMenuSheet
import com.example.damthoai.ui.components.AvatarCircle
import com.example.damthoai.ui.components.BackButton
import com.example.damthoai.ui.components.BgVariant
import com.example.damthoai.ui.components.DamThoaiBackground
import com.example.damthoai.ui.components.DangerButton
import com.example.damthoai.ui.components.GlassCard
import com.example.damthoai.ui.components.GlassTextField
import com.example.damthoai.ui.components.IconBox
import com.example.damthoai.ui.components.KitBottomSheet
import com.example.damthoai.ui.components.KitDialog
import com.example.damthoai.ui.components.KitSwitch
import com.example.damthoai.ui.components.LevelTag
import com.example.damthoai.ui.components.PrimaryButton
import com.example.damthoai.ui.components.SecondaryButton
import com.example.damthoai.ui.components.QrCodeImage
import com.example.damthoai.ui.components.TagLabel
import com.example.damthoai.ui.event.EventMembersUiState
import com.example.damthoai.ui.event.EventMembersViewModel
import com.example.damthoai.ui.theme.AccentAmber
import com.example.damthoai.ui.theme.AccentCyan
import com.example.damthoai.ui.theme.AccentRed
import com.example.damthoai.ui.theme.ChipInk
import com.example.damthoai.ui.theme.DamThoaiTheme
import com.example.damthoai.ui.theme.DamType
import com.example.damthoai.ui.theme.DangerBrush
import com.example.damthoai.ui.theme.DangerText
import com.example.damthoai.ui.theme.GlassBg
import com.example.damthoai.ui.theme.GlassBorder
import com.example.damthoai.ui.theme.PrimaryBrush
import com.example.damthoai.ui.theme.TagNeutralBg
import com.example.damthoai.ui.theme.TextPlaceholder
import com.example.damthoai.ui.theme.TextPrimary
import com.example.damthoai.ui.theme.TextSecondary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Quản lý trạng thái kết nối đa tầng thực tế
object ConnectionManager {
    private val _internetEnabled = MutableStateFlow(true)
    val internetEnabled: StateFlow<Boolean> = _internetEnabled.asStateFlow()

    private val _localNetworkEnabled = MutableStateFlow(true)
    val localNetworkEnabled: StateFlow<Boolean> = _localNetworkEnabled.asStateFlow()

    private val _bluetoothDirectEnabled = MutableStateFlow(false)
    val bluetoothDirectEnabled: StateFlow<Boolean> = _bluetoothDirectEnabled.asStateFlow()

    fun setInternetEnabled(enabled: Boolean) { _internetEnabled.value = enabled }
    fun setLocalNetworkEnabled(enabled: Boolean) { _localNetworkEnabled.value = enabled }
    fun setBluetoothDirectEnabled(enabled: Boolean) { _bluetoothDirectEnabled.value = enabled }
}

@Composable
fun ChannelMenuRouteScreen(
    isMuted: Boolean,
    onDismiss: () -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onLeaveChannel: () -> Unit
) {
    DamThoaiBackground {
        ChannelMenuSheet(
            channelItem = ChannelItemUiState(
                channel = Channel(id = "ch_01", name = "Toàn sự kiện"),
                isMuted = isMuted
            ),
            onDismiss = onDismiss,
            onToggleMute = onToggleMute,
            onLeaveChannel = onLeaveChannel
        )
    }
}

@Composable
fun MultiLevelConnectionScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val internetEnabled by ConnectionManager.internetEnabled.collectAsStateWithLifecycle()
    val localNetworkEnabled by ConnectionManager.localNetworkEnabled.collectAsStateWithLifecycle()
    val bluetoothDirectEnabled by ConnectionManager.bluetoothDirectEnabled.collectAsStateWithLifecycle()

    MultiLevelConnectionContent(
        onBack = onBack,
        modifier = modifier,
        internetEnabled = internetEnabled,
        localNetworkEnabled = localNetworkEnabled,
        bluetoothDirectEnabled = bluetoothDirectEnabled,
        onInternetChange = ConnectionManager::setInternetEnabled,
        onLocalNetworkChange = ConnectionManager::setLocalNetworkEnabled,
        onBluetoothDirectChange = ConnectionManager::setBluetoothDirectEnabled
    )
}

@Composable
private fun MultiLevelConnectionContent(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    internetEnabled: Boolean,
    localNetworkEnabled: Boolean,
    bluetoothDirectEnabled: Boolean,
    onInternetChange: (Boolean) -> Unit,
    onLocalNetworkChange: (Boolean) -> Unit,
    onBluetoothDirectChange: (Boolean) -> Unit
) {
    var signalingUrl by remember { mutableStateOf(AppStartPrefs.getManualServerUrl()) }
    val pal = com.example.damthoai.ui.theme.Pal

    Column(
        modifier
            .fillMaxSize()
            .background(pal.groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        com.example.damthoai.ui.components.IosNavBar(title = "Kết nối", onBack = onBack, backLabel = "Cài đặt")
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            com.example.damthoai.ui.components.IosSectionHeader("Đường truyền")
            com.example.damthoai.ui.components.IosGroup {
                ConnectionLayerRow("Internet", "4G/5G hoặc Wi-Fi qua máy chủ", internetEnabled, onInternetChange)
                ConnectionLayerRow("Mạng nội bộ", "Wi-Fi hoặc hotspot, tự tìm máy cùng mạng", localNetworkEnabled, onLocalNetworkChange)
                ConnectionLayerRow("Bluetooth / Wi-Fi Direct", "Ngang hàng 30–100 m khi không có mạng", bluetoothDirectEnabled, onBluetoothDirectChange, showDivider = false)
            }
            com.example.damthoai.ui.components.IosSectionFooter("App tự chuyển giữa các đường truyền khi mạng yếu.")

            com.example.damthoai.ui.components.IosSectionHeader("Máy chủ riêng")
            com.example.damthoai.ui.components.IosGroup {
                com.example.damthoai.ui.components.IosTextFieldRow(
                    value = signalingUrl,
                    onValueChange = { signalingUrl = it },
                    label = "Địa chỉ WebSocket",
                    placeholder = "Để trống để tự động",
                )
                com.example.damthoai.ui.components.IosRow(
                    title = "Lưu địa chỉ",
                    titleColor = pal.tint,
                    showDivider = false,
                    onClick = {
                        // Nhập địa chỉ = dùng riêng server đó; để trống = tự động (máy chủ đám mây/LAN)
                        com.example.damthoai.service.DamThoaiCallManager.getInstance().setServerUrl(signalingUrl)
                        signalingUrl = AppStartPrefs.getManualServerUrl()
                        AppToast.show("Đã lưu địa chỉ máy chủ")
                    }
                )
            }
            com.example.damthoai.ui.components.IosSectionFooter("Chỉ nhập khi dùng máy chủ riêng, ví dụ ws://192.168.1.8:8765.")
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ConnectionLayerRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showDivider: Boolean = true
) {
    com.example.damthoai.ui.components.IosRow(
        title = title,
        subtitle = description,
        showDivider = showDivider,
        onClick = { onCheckedChange(!checked) },
        trailing = { KitSwitch(checked = checked, onCheckedChange = onCheckedChange) }
    )
}

@Preview
@Composable
private fun ChannelMenuRouteScreenPreview() {
    DamThoaiTheme { ChannelMenuRouteScreen(false, {}, {}, {}) }
}

@Preview
@Composable
private fun MultiLevelConnectionScreenPreview() {
    DamThoaiTheme {
        MultiLevelConnectionContent(
            onBack = {},
            internetEnabled = true,
            localNetworkEnabled = true,
            bluetoothDirectEnabled = false,
            onInternetChange = {},
            onLocalNetworkChange = {},
            onBluetoothDirectChange = {}
        )
    }
}

