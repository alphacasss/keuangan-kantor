package id.zoldy.kantorkeuangan.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.zoldy.kantorkeuangan.R
import id.zoldy.kantorkeuangan.ui.theme.Teal100
import id.zoldy.kantorkeuangan.ui.theme.Teal700
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.85f) }

    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        launch { scale.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        delay(1400)
        onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Teal700),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = "Logo Keuangan Kantor",
            modifier = Modifier
                .scale(scale.value)
                .size(112.dp)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Keuangan Kantor",
            color = Teal100,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.alpha(alpha.value)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Catat pemasukan dan pengeluaran kantor",
            color = Teal100.copy(alpha = 0.85f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .alpha(alpha.value)
                .padding(horizontal = 32.dp)
        )
    }
}