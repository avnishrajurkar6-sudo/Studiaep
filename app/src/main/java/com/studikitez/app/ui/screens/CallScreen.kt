package com.studikitez.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset as ComposeOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studikitez.app.calls.CallManager
import com.studikitez.app.calls.CallParticipant
import com.studikitez.app.calls.CallState
import com.studikitez.app.data.CallInvite
import com.studikitez.app.ui.MainViewModel
import com.studikitez.app.ui.components.Avatar
import com.studikitez.app.ui.components.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun CallScreen(vm: MainViewModel, invite: CallInvite, onFinished: () -> Unit) {
  val ui by vm.ui.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val uid = ui.session.uid
  val selfName = ui.profile?.displayName ?: ui.session.name

  if (uid.isBlank()) {
    EndCard(title = "Session ended", subtitle = "Sign in again to make calls.", onDone = onFinished)
    return
  }

  fun has(permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

  // Voice calls never ask for the camera. Video calls ask for mic + camera.
  val needed = remember(invite.video) {
    buildList {
      add(Manifest.permission.RECORD_AUDIO)
      if (invite.video) add(Manifest.permission.CAMERA)
    }
  }
  var permissions by remember { mutableStateOf(needed.all { has(it) }) }
  var cameraGranted by remember { mutableStateOf(has(Manifest.permission.CAMERA)) }
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
    permissions = needed.all { has(it) }
    cameraGranted = has(Manifest.permission.CAMERA)
  }

  val manager = remember(invite.callId, uid) {
    CallManager(context, invite, uid, selfName, invite.video)
  }
  val state by manager.state.collectAsStateWithLifecycle()

  // Switch a voice call to video: ask for the camera only at that moment.
  val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    cameraGranted = granted
    if (granted) manager.enableVideo()
  }
  val beginVideoUpgrade: () -> Unit = {
    if (cameraGranted) manager.enableVideo() else cameraLauncher.launch(Manifest.permission.CAMERA)
  }

  LaunchedEffect(permissions) {
    if (permissions) manager.start()
  }
  DisposableEffect(manager) {
    onDispose { runCatching { manager.close() } }
  }

  if (!permissions) {
    Box(Modifier.fillMaxSize().background(Color(0xFF08080B)), contentAlignment = Alignment.Center) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
        PulsingAvatar(name = invite.fromName.ifBlank { "Call" }, size = 96.dp, pulsing = true)
        Spacer(Modifier.height(22.dp))
        Text(
          if (invite.video) "Microphone and camera access are needed" else "Microphone access is needed",
          color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center,
        )
        Text(
          "Calls need your microphone${if (invite.video) " and camera" else ""} to connect. Nothing is recorded.",
          color = Color.White.copy(alpha = 0.65f), textAlign = TextAlign.Center, fontSize = 12.5.sp,
          modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(20.dp))
        androidx.compose.material3.Button(
          onClick = { launcher.launch(needed.toTypedArray()) },
          shape = RoundedCornerShape(16.dp),
        ) { Text("Allow and join", fontWeight = FontWeight.Bold) }
        TextButton(onClick = onFinished) { Text("Not now", color = Color.White.copy(alpha = 0.6f)) }
      }
    }
    return
  }

  val showIncoming = invite.incoming && state.status == "ringing" && state.startedAt == 0L
  val phase = when {
    state.status == "ended" -> "ended"
    showIncoming -> "incoming"
    state.status == "active" || state.startedAt > 0L -> "active"
    else -> "connecting"
  }
  val motion = !rememberReducedMotion()
  val phaseSpec = if (motion) {
    (fadeIn(tween(320)) + scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))) togetherWith
      (fadeOut(tween(200)) + scaleOut(targetScale = 1.03f, animationSpec = tween(200)))
  } else {
    fadeIn(tween(120)) togetherWith fadeOut(tween(120))
  }

  Box(Modifier.fillMaxSize().background(Color(0xFF050507))) {
    AnimatedContent(
      targetState = phase,
      transitionSpec = { phaseSpec },
      label = "call-phase",
    ) { current ->
      when (current) {
        "ended" -> EndCard(
          title = "Call ended",
          subtitle = "The room is closed.",
          onDone = onFinished,
        )
        "incoming" -> IncomingCard(
          name = invite.fromName.ifBlank { "Learner" },
          video = invite.video,
          onAccept = { manager.accept() },
          onDecline = {
            manager.decline()
            onFinished()
          },
        )
        else -> CallBody(
          video = invite.video,
          state = state,
          title = if (invite.incoming) invite.fromName else state.participants.firstOrNull()?.name ?: invite.fromName,
          connecting = current == "connecting",
          onMute = { manager.toggleMute() },
          onCamera = { manager.toggleCamera() },
          onSpeaker = { manager.toggleSpeaker() },
          onSwitch = { manager.switchCamera() },
          onSwitchToVideo = beginVideoUpgrade,
          onEnd = {
            manager.end()
            onFinished()
          },
        )
      }
    }
  }
}

@Composable
private fun CallBody(
  video: Boolean,
  state: CallState,
  title: String,
  connecting: Boolean,
  onMute: () -> Unit,
  onCamera: () -> Unit,
  onSpeaker: () -> Unit,
  onSwitch: () -> Unit,
  onSwitchToVideo: () -> Unit,
  onEnd: () -> Unit,
) {
  val now by produceState(System.currentTimeMillis(), state.startedAt) {
    while (true) {
      value = System.currentTimeMillis()
      delay(1000)
    }
  }
  val elapsed = if (state.startedAt > 0) ((now - state.startedAt) / 1000).coerceAtLeast(0) else 0L
  val timer = String.format(java.util.Locale.US, "%02d:%02d", elapsed / 60, elapsed % 60)
  val videoActive = state.videoMode
  val remoteWithVideo = state.participants.filter { it.renderer != null }
  val showGrid = videoActive && remoteWithVideo.isNotEmpty()
  val inCall = state.startedAt > 0
  var pip by remember { mutableStateOf(ComposeOffset.Zero) }

  Column(Modifier.fillMaxSize()) {
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f)) {
        Text(
          title.ifBlank { "Call" },
          color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp,
          maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (inCall) {
            val motion = !rememberReducedMotion()
            val pulse = rememberInfiniteTransition(label = "live-dot")
            val dotAlpha by pulse.animateFloat(
              0.35f, 1f,
              infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
              label = "dot-alpha",
            )
            Box(
              Modifier.size(7.dp).clip(CircleShape)
                .background(Color(0xFF2BB673).copy(alpha = if (motion) dotAlpha else 1f))
            )
            Spacer(Modifier.width(6.dp))
          }
          Text(
            when {
              inCall && state.participants.size + 1 > 2 -> "$timer · ${state.participants.size + 1} in the room"
              inCall -> timer
              state.status == "ringing" -> if (video) "Ringing · video call" else "Ringing · voice call"
              connecting -> "Connecting…"
              else -> "Waiting for the other person…"
            },
            color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp,
          )
        }
      }
      if (state.participants.size + 1 > 2) {
        Text(
          "${state.participants.size + 1} people",
          color = Color.White.copy(alpha = 0.7f),
          fontSize = 10.5.sp,
          modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        )
      } else if (videoActive) {
        PillLabel("Video")
      } else {
        PillLabel("Voice")
      }
    }

    Box(Modifier.weight(1f).fillMaxWidth()) {
      if (showGrid) {
        val tileCount = remoteWithVideo.size
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
          remoteWithVideo.chunked(if (tileCount > 1) 2 else 1).forEach { row ->
            Row(
              Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              row.forEach { participant ->
                RemoteTile(participant, Modifier.weight(1f).fillMaxSize())
              }
              if (row.size == 1 && tileCount > 1) Spacer(Modifier.weight(1f))
            }
          }
        }
      } else {
        Column(
          Modifier.fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          PulsingAvatar(
            name = title.ifBlank { "S" },
            size = 124.dp,
            pulsing = !inCall,
          )
          Spacer(Modifier.height(20.dp))
          Text(title.ifBlank { "Call" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
          val names = state.participants.joinToString(", ") { it.name }
          if (names.isNotBlank()) {
            Text(names, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
          }
          Spacer(Modifier.height(8.dp))
          Text(
            when {
              inCall -> timer
              state.status == "ringing" -> if (video) "Ringing · video call" else "Ringing · voice call"
              connecting -> "Connecting…"
              else -> "Waiting for the other person…"
            },
            color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp, letterSpacing = 0.6.sp,
          )
        }
      }

      // Draggable local preview (video only).
      if (videoActive && state.cameraOn) {
        state.local?.let { renderer ->
          Box(
            Modifier
              .align(Alignment.TopEnd)
              .padding(14.dp)
              .offset { IntOffset(pip.x.roundToInt(), pip.y.roundToInt()) }
              .size(width = 108.dp, height = 152.dp)
              .clip(RoundedCornerShape(20.dp))
              .background(Color.Black)
              .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                  change.consume()
                  pip = ComposeOffset(
                    (pip.x + dragAmount.x).coerceIn(-340f, 0f),
                    (pip.y + dragAmount.y).coerceIn(-760f, 260f),
                  )
                }
              },
          ) {
            AndroidView(factory = { renderer }, modifier = Modifier.fillMaxSize())
            Text(
              "You",
              color = Color.White, fontSize = 9.sp,
              modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
      }

      if (state.error != null) {
        Box(Modifier.align(Alignment.BottomCenter).padding(14.dp)) {
          Text(
            state.error ?: "",
            color = Color.White, fontSize = 11.sp,
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xCCB3261E))
              .padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
    }

    Row(
      Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 22.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CallButton(
        if (state.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
        if (state.muted) "Unmute" else "Mute",
        active = state.muted, onClick = onMute,
      )
      if (videoActive) {
        CallButton(
          if (state.cameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
          if (state.cameraOn) "Camera" else "Camera off",
          active = !state.cameraOn, onClick = onCamera,
        )
      }
      CallButton(
        if (state.speaker) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
        "Speaker", active = state.speaker, onClick = onSpeaker,
      )
      if (videoActive) {
        CallButton(Icons.Rounded.Cameraswitch, "Flip", onClick = onSwitch)
      } else {
        CallButton(Icons.Rounded.Videocam, "Video", onClick = onSwitchToVideo)
      }
      CallButton(Icons.Rounded.CallEnd, "End", danger = true, onClick = onEnd)
    }
  }
}

@Composable
private fun PillLabel(text: String) {
  Text(
    text,
    color = Color.White.copy(alpha = 0.75f),
    fontSize = 10.sp,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f))
      .padding(horizontal = 10.dp, vertical = 5.dp),
  )
}

/** Avatar with two expanding ripple rings while the phone rings or waits. */
@Composable
private fun PulsingAvatar(name: String, size: androidx.compose.ui.unit.Dp, pulsing: Boolean) {
  val reduced = rememberReducedMotion()
  val ringSize = size + 56.dp
  Box(Modifier.size(ringSize), contentAlignment = Alignment.Center) {
    if (pulsing && !reduced) {
      val transition = rememberInfiniteTransition(label = "avatar-ripple")
      listOf(0, 1).forEach { index ->
        val progress by transition.animateFloat(
          initialValue = 0f, targetValue = 1f,
          animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing, delayMillis = index * 950),
          ),
          label = "ripple-$index",
        )
        Box(
          Modifier
            .size(size)
            .graphicsLayer {
              val scale = 1f + progress * 0.62f
              scaleX = scale
              scaleY = scale
              alpha = (1f - progress) * 0.42f
            }
            .clip(CircleShape)
            .background(Color(0xFF8B93FF)),
        )
      }
    }
    Box(
      Modifier.size(size + 10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.06f)),
      contentAlignment = Alignment.Center,
    ) {
      Avatar(name = name, size = size)
    }
  }
}

@Composable
private fun RemoteTile(participant: CallParticipant, modifier: Modifier = Modifier) {
  Box(modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFF111118))) {
    val renderer = participant.renderer
    if (renderer != null) {
      AndroidView(factory = { renderer }, modifier = Modifier.fillMaxSize())
    } else {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Avatar(name = participant.name, size = 66.dp)
      }
    }
    Text(
      participant.name,
      color = Color.White, fontSize = 10.5.sp,
      modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
        .clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.45f))
        .padding(horizontal = 7.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun CallButton(
  icon: ImageVector,
  label: String,
  active: Boolean = false,
  danger: Boolean = false,
  onClick: () -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by androidx.compose.animation.core.animateFloatAsState(
    targetValue = if (pressed) 0.86f else 1f,
    animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
    label = "call-btn-press",
  )
  val bg = when {
    danger -> Color(0xFFE23B45)
    active -> Color.White
    else -> Color.White.copy(alpha = 0.12f)
  }
  val fg = when {
    danger -> Color.White
    active -> Color(0xFF0B0B0F)
    else -> Color.White
  }
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      Modifier
        .size(54.dp)
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(CircleShape)
        .background(bg)
        .androidxClickable(interaction, onClick),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(22.dp))
    }
    Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 9.5.sp, modifier = Modifier.padding(top = 6.dp))
  }
}

private fun Modifier.androidxClickable(
  interaction: MutableInteractionSource,
  onClick: () -> Unit,
): Modifier = this.clickable(
  interactionSource = interaction,
  indication = null,
  onClick = onClick,
)

@Composable
private fun IncomingCard(name: String, video: Boolean, onAccept: () -> Unit, onDecline: () -> Unit) {
  val reduced = rememberReducedMotion()
  val acceptPulse = rememberInfiniteTransition(label = "accept-pulse")
  val acceptScale by acceptPulse.animateFloat(
    initialValue = 1f, targetValue = if (reduced) 1f else 1.08f,
    animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "accept-scale",
  )
  Box(
    Modifier.fillMaxSize().background(Color(0xFF0B0B14)),
  ) {
    Column(
      Modifier.fillMaxSize().padding(30.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      PulsingAvatar(name = name, size = 118.dp, pulsing = true)
      Spacer(Modifier.height(24.dp))
      Text(
        name.ifBlank { "Learner" },
        color = Color.White, fontWeight = FontWeight.Black, fontSize = 28.sp, textAlign = TextAlign.Center,
      )
      Text(
        if (video) "Incoming video call" else "Incoming voice call",
        color = Color(0xFF8B93FF), fontSize = 12.sp, letterSpacing = 2.sp,
        modifier = Modifier.padding(top = 6.dp),
      )
      Spacer(Modifier.height(56.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier.size(66.dp).clip(CircleShape).background(Color(0xFFE23B45))
              .androidxClickable(remember { MutableInteractionSource() }, onDecline),
            contentAlignment = Alignment.Center,
          ) { Icon(Icons.Rounded.CallEnd, contentDescription = "Decline", tint = Color.White, modifier = Modifier.size(28.dp)) }
          Text("Decline", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier.size(66.dp)
              .graphicsLayer { scaleX = acceptScale; scaleY = acceptScale }
              .clip(CircleShape).background(Color(0xFF2BB673))
              .androidxClickable(remember { MutableInteractionSource() }, onAccept),
            contentAlignment = Alignment.Center,
          ) { Icon(Icons.Rounded.Call, contentDescription = "Accept", tint = Color.White, modifier = Modifier.size(28.dp)) }
          Text("Accept", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
        }
      }
    }
  }
}

@Composable
private fun EndCard(title: String, subtitle: String, onDone: () -> Unit) {
  val reduced = rememberReducedMotion()
  val enter = remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
  LaunchedEffect(Unit) {
    if (!reduced) enter.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
  }
  Box(Modifier.fillMaxSize().background(Color(0xFF060608)), contentAlignment = Alignment.Center) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.graphicsLayer {
        val v = enter.value
        alpha = v
        scaleX = 0.86f + 0.14f * v
        scaleY = 0.86f + 0.14f * v
      },
    ) {
      Box(
        Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFE23B45).copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Rounded.CallEnd, contentDescription = null, tint = Color(0xFFE23B45), modifier = Modifier.size(30.dp))
      }
      Spacer(Modifier.height(16.dp))
      Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
      Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
      Spacer(Modifier.height(18.dp))
      androidx.compose.material3.Button(onClick = onDone, shape = RoundedCornerShape(16.dp)) { Text("Done") }
    }
  }
}
