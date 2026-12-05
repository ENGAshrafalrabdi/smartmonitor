package com.smartmonitor

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Dark = Color(0xFF14213D)
private val Gray = Color(0xFF5F6B7A)
private val Blue = Color(0xFF1565C0)

private const val DEV_NAME = "Eng. Ashrafalrabadi"
private const val DEV_PHONE = "+967730181971"
private const val DEV_EMAIL = "ashrafalrabadi2016@gmail.com"

private fun open(ctx: Context, intent: Intent) {
    runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
fun AboutScreen() {
    val ctx = LocalContext.current
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }
            .getOrNull() ?: "1.0"
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B2A5B), Color(0xFF1565C0), Color(0xFF00838F))
                )
            )
    ) {
        // زخارف الخلفية
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White.copy(alpha = 0.06f), size.width * 0.65f,
                Offset(size.width * 0.95f, size.height * 0.05f))
            drawCircle(Color.White.copy(alpha = 0.05f), size.width * 0.5f,
                Offset(size.width * 0.02f, size.height * 0.88f))
            drawCircle(Color.White.copy(alpha = 0.04f), size.width * 0.25f,
                Offset(size.width * 0.85f, size.height * 0.6f))
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // الشعار
            Box(
                Modifier.size(128.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(96.dp)) {
                    val k = size.width / 96f
                    val shield = Path().apply {
                        moveTo(48f * k, 16f * k)
                        lineTo(74f * k, 26f * k)
                        lineTo(74f * k, 48f * k)
                        cubicTo(74f * k, 63f * k, 63f * k, 73f * k, 48f * k, 80f * k)
                        cubicTo(33f * k, 73f * k, 22f * k, 63f * k, 22f * k, 48f * k)
                        lineTo(22f * k, 26f * k)
                        close()
                    }
                    drawPath(shield, Color.White)
                    val check = Path().apply {
                        moveTo(36f * k, 48f * k)
                        lineTo(45f * k, 57f * k)
                        lineTo(61f * k, 39f * k)
                    }
                    drawPath(
                        check, Blue,
                        style = Stroke(width = 6f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("المراقب الذكي", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("الإصدار $version", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)

            Spacer(Modifier.height(24.dp))

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("من نحن", color = Dark, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "تطبيق مجاني يساعدك على معرفة استهلاك كل تطبيق للإنترنت، والتحكم في " +
                            "اتصاله بالواي فاي أو بيانات الهاتف. لا يجمع أي بيانات، ولا يرسل " +
                            "شيئاً خارج جهازك.",
                        color = Gray, fontSize = 14.sp, lineHeight = 22.sp
                    )

                    HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Color(0xFFE3E8EF))

                    Text("تواصل معنا", color = Dark, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))

                    ContactRow("👤", "المطوّر", DEV_NAME)
                    ContactRow("📞", "الهاتف", DEV_PHONE) {
                        open(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$DEV_PHONE")))
                    }
                    ContactRow("✉️", "البريد الإلكتروني", DEV_EMAIL) {
                        open(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$DEV_EMAIL")))
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "© 2026 Eng. Ashrafalrabadi",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ContactRow(icon: String, label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFE3F2FD)),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 20.sp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = Gray, fontSize = 12.sp)
            Text(
                value,
                color = Dark,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(textDirection = TextDirection.Ltr),
                textAlign = TextAlign.Right,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
