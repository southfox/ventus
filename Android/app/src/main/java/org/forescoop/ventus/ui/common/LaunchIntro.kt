package org.forescoop.ventus.ui.common

import android.net.Uri
import android.provider.Settings
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.forescoop.ventus.R

private object LaunchIntroSession {
    var hasPlayed = false
}

@Composable
fun LaunchIntroOverlay() {
    val context = LocalContext.current
    val animationsOff = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var visible by rememberSaveable { mutableStateOf(!LaunchIntroSession.hasPlayed && !animationsOff) }
    LaunchedEffect(Unit) { LaunchIntroSession.hasPlayed = true }
    LaunchedEffect(visible) {
        if (visible) {
            delay(6_000)
            visible = false
        }
    }
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(0)), exit = fadeOut(tween(600))) {
        LaunchIntro(onFinish = { visible = false })
    }
}

@Composable
private fun LaunchIntro(onFinish: () -> Unit) {
    val context = LocalContext.current
    val skipLabel = stringResource(R.string.launch_intro_skip)
    var showsTitle by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(300)
        showsTitle = true
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2E3845))
            .clipToBounds()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onFinish)
            .semantics {
                contentDescription = "Ventus"
                onClick(label = skipLabel) { onFinish(); true }
            }
    ) {
        val videoWidth = maxOf(maxWidth, maxHeight * 16f / 9f)
        val videoHeight = videoWidth * 9f / 16f
        Image(
            painter = painterResource(R.drawable.launch_background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(Uri.parse("android.resource://${context.packageName}/${R.raw.launch_intro}"))
                    setOnPreparedListener { player ->
                        player.setVolume(0f, 0f)
                        player.isLooping = false
                        start()
                    }
                    setOnCompletionListener { onFinish() }
                    setOnErrorListener { _, _, _ -> onFinish(); true }
                }
            },
            onRelease = { it.stopPlayback() },
            modifier = Modifier
                .align(Alignment.Center)
                .requiredSize(videoWidth, videoHeight)
        )
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 104.dp, bottom = 20.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier
                    .size(160.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .background(Color(0xFF0A5AC8))
            )
            Text("Ventus", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
            AnimatedVisibility(visible = showsTitle, enter = fadeIn(tween(800))) {
                Text(
                    stringResource(R.string.launch_intro_tagline),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text("© 2023–2026 southfox · MIT License", color = Color.White, fontSize = 13.sp)
        }
    }
}
