package com.xiaode.community.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * YUNX_DISCLAIMER_V1 —— 云析 YunX 免责声明 + 开源协议
 *
 * 用户要求：「使用这个工具之前，必须要先搞一下免责声明，以及开源协议」
 *
 * 设计：
 *   首次点击「云析 YunX」→ 弹此面板
 *   勾选「我已阅读并同意」→ 记住到 SharedPreferences，以后不再弹
 */
@Composable
fun YunXDisclaimerDialog(
    onAgree: () -> Unit,
    onCancel: () -> Unit,
) {
    var checked by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()

    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            // 标题
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(17.dp))
                        .background(Color(0xFFF3E8FF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("☁", fontSize = 17.sp, color = Color(0xFF3CC9A4))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("云析 YunX", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B1F23))
                    Text("网盘快速下载 · 第三方开源应用", fontSize = 10.5.sp, color = Color(0xFF9CA3AF))
                }
            }

            Spacer(Modifier.height(14.dp))

            // 内容区
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 330.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF8F9FB))
                    .verticalScroll(scroll)
                    .padding(13.dp),
            ) {
                Txt("一、免责声明")
                TxtBody("「云析 YunX」为第三方独立开源应用，由原作者 CYQawa 开发维护，\n" +
                        "与小德社区无任何隶属关系。小德社区仅提供快捷入口，\n" +
                        "不参与其开发、运营，亦不对其功能、内容及稳定性负责。")

                Spacer(Modifier.height(10.dp))
                Txt("二、使用风险自担")
                TxtBody("1. 该应用可解析第三方网盘与视频平台的分享链接。\n" +
                        "2. 下载内容之版权归原作者所有，请在下载后 24 小时内删除。\n" +
                        "3. 请勿将下载内容用于商业用途或二次传播。\n" +
                        "4. 使用网盘账号登录存在被平台风控的风险\n" +
                        "   （原作者亦提示：不建议使用百度网盘）。\n" +
                        "5. 使用本入口所产生的一切后果，由使用者自行承担。")

                Spacer(Modifier.height(10.dp))
                Txt("三、开源协议")
                TxtBody("「云析 YunX」基于 GNU AGPL-3.0 协议开源。\n" +
                        "• 原作者：CYQawa\n" +
                        "• 项目地址：github.com/CYQawa/YunX\n" +
                        "• 开源协议：GNU Affero General Public License v3.0\n\n" +
                        "本项目完全免费开源。若你是付费获得的，请立即退款——\n" +
                        "任何收费版本均为他人二次打包，与原作者无关。\n\n" +
                        "小德社区未修改、未内置其任何源代码，\n" +
                        "仅以系统跳转方式调用，本体仍遵循 MIT 协议。")

                Spacer(Modifier.height(10.dp))
                Txt("四、支持平台")
                TxtBody("网盘：夸克 / UC / 迅雷 / 百度 / 123 / 139 / 115 /\n" +
                        "　　　光鸭 / 蓝奏云 / 蓝奏云优享版\n" +
                        "视频：抖音 / 快手 / 微博 / AcFun / 哔哩哔哩 /\n" +
                        "　　　小红书 / Pixiv")
            }

            Spacer(Modifier.height(14.dp))

            // 勾选
            Row(
                Modifier.fillMaxWidth().clickable { checked = !checked }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(19.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (checked) Color(0xFF3CC9A4) else Color.Transparent)
                        .then(
                            if (!checked) Modifier
                                .border(1.5.dp, Color(0xFFD6DCE3), RoundedCornerShape(5.dp))
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) Text("✓", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    "我已阅读并同意上述声明",
                    fontSize = 12.5.sp,
                    color = if (checked) Color(0xFF3A3F45) else Color(0xFF8A939E),
                )
            }

            Spacer(Modifier.height(14.dp))

            // 按钮
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFFF7F8FA))
                        .clickable { onCancel() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("取消", fontSize = 14.sp, color = Color(0xFF6B7280))
                }
                Box(
                    Modifier.weight(1f).height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (checked) Color(0xFF3CC9A4) else Color(0xFFE3D5F7))
                        .clickable(enabled = checked) { if (checked) onAgree() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "继续",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (checked) Color.White else Color(0xFFBDB3CC),
                    )
                }
            }
        }
    }
}

@Composable
private fun Txt(s: String) {
    Text(s, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2D3339))
}

@Composable
private fun TxtBody(s: String) {
    Spacer(Modifier.height(4.dp))
    Text(s, fontSize = 11.5.sp, color = Color(0xFF6B7683), lineHeight = 17.sp)
}