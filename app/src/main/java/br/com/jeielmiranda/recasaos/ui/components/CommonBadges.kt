package br.com.jeielmiranda.recasaos.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.ui.theme.AmberSoft
import br.com.jeielmiranda.recasaos.ui.theme.AmberWarning
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldOnline
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldSoft
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.RoseError
import br.com.jeielmiranda.recasaos.ui.theme.RoseSoft
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.viewmodel.ConnectionStatus

@Composable
fun ConnectionStatusPill(
    status: ConnectionStatus,
    latencyMs: Long? = null,
    modifier: Modifier = Modifier
) {
    val (bg, fg, label, pulse) = when (status) {
        ConnectionStatus.ONLINE -> Quad(EmeraldSoft, EmeraldOnline, stringResource(R.string.status_online), true)
        ConnectionStatus.CONNECTING -> Quad(AmberSoft, AmberWarning, stringResource(R.string.status_connecting), true)
        ConnectionStatus.OFFLINE -> Quad(RoseSoft, RoseError, stringResource(R.string.status_offline), false)
        ConnectionStatus.NO_SERVER -> Quad(MaterialTheme.colorScheme.surfaceContainerHigh, TextSecondary, stringResource(R.string.status_offline), false)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "status_pulse")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = if (pulse) 0.45f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "dot_alpha"
    )

    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(dotAlpha)
                    .background(fg, CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (status == ConnectionStatus.ONLINE && latencyMs != null) {
                    "$label · ${latencyMs}ms"
                } else {
                    label
                },
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
fun ProtocolBadge(
    isHttps: Boolean,
    modifier: Modifier = Modifier
) {
    val fg = if (isHttps) EmeraldOnline else AmberWarning
    val bg = if (isHttps) EmeraldSoft else AmberSoft
    val icon = if (isHttps) Icons.Outlined.Lock else Icons.Outlined.LockOpen
    val text = if (isHttps) stringResource(R.string.badge_https) else stringResource(R.string.badge_http_local)

    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
fun KeyProtectedBadge(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, GraphiteBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.badge_key_protected),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
