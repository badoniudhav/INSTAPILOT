package com.example.ui.components

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ai.VideoFrameExtractor
import com.example.model.Reel
import com.example.model.ReelStatus
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.InstaPilotGradients
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderBrush = if (highlightBorder) {
        InstaPilotGradients.VioletGlowBorder
    } else {
        Brush.linearGradient(listOf(GlassBorderSubtle, GlassBorderSubtle.copy(alpha = 0.4f)))
    }
    Card(
        modifier = modifier.border(1.dp, borderBrush, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ReelStatusBadge(status: ReelStatus, modifier: Modifier = Modifier) {
    val (fg, bg) = when (status) {
        ReelStatus.PENDING -> AmberWarning to AmberContainer
        ReelStatus.SCHEDULED -> ElectricBlue to BlueContainer
        ReelStatus.PUBLISHED -> EmeraldSuccess to EmeraldContainer
        ReelStatus.FAILED -> CoralError to CoralContainer
    }
    StatusPill(text = status.label.uppercase(), color = fg, containerColor = bg, modifier = modifier)
}

@Composable
fun ReelThumbnailView(
    videoUri: String,
    thumbnailResKey: String?,
    frameExtractor: VideoFrameExtractor,
    modifier: Modifier = Modifier
) {
    var extractedBitmap by remember(videoUri, thumbnailResKey) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(videoUri, thumbnailResKey) {
        if (!videoUri.startsWith("demo://") && thumbnailResKey.isNullOrBlank()) {
            extractedBitmap = frameExtractor.extractThumbnail(videoUri, thumbnailResKey)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF100F1C)),
        contentAlignment = Alignment.Center
    ) {
        when {
            extractedBitmap != null -> {
                Image(
                    bitmap = extractedBitmap!!.asImageBitmap(),
                    contentDescription = "Reel thumbnail",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            thumbnailResKey == "img_reel_travel" -> {
                Image(
                    painter = painterResource(id = R.drawable.img_reel_travel),
                    contentDescription = "Travel sample reel thumbnail",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            thumbnailResKey == "img_reel_tech" || videoUri.startsWith("demo://") -> {
                Image(
                    painter = painterResource(id = R.drawable.img_reel_tech),
                    contentDescription = "Studio sample reel thumbnail",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = "Video placeholder",
                    tint = VioletPrimary.copy(alpha = 0.8f),
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
fun VideoPreviewDialog(
    reel: Reel,
    frameExtractor: VideoFrameExtractor,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    val mediaPlayer = remember { MediaPlayer() }
    var isPrepared by remember { mutableStateOf(false) }

    DisposableEffect(reel.videoUri) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(CardSurfaceDark)
                    .border(1.dp, GlassBorderSubtle, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = reel.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${reel.category} • ${reel.durationSec}s • ${reel.fileSizeMb} MB",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close preview", tint = TextPrimary)
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (reel.videoUri.startsWith("demo://")) {
                        ReelThumbnailView(
                            videoUri = reel.videoUri,
                            thumbnailResKey = reel.thumbnailResKey,
                            frameExtractor = frameExtractor,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "Demo Mode Sample Preview — Upload your own MP4 from Reel Library for live video playback",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else if (playerError != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = CoralError, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(playerError!!, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                TextureView(ctx).apply {
                                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                        override fun onSurfaceTextureAvailable(
                                            surface: android.graphics.SurfaceTexture,
                                            width: Int,
                                            height: Int
                                        ) {
                                            try {
                                                mediaPlayer.reset()
                                                val uri = Uri.parse(reel.videoUri)
                                                if (uri.scheme == "file" && uri.path != null) {
                                                    mediaPlayer.setDataSource(uri.path)
                                                } else {
                                                    mediaPlayer.setDataSource(ctx, uri)
                                                }
                                                mediaPlayer.setSurface(Surface(surface))
                                                mediaPlayer.isLooping = true
                                                mediaPlayer.setOnPreparedListener { mp ->
                                                    isPrepared = true
                                                    mp.start()
                                                    isPlaying = true
                                                }
                                                mediaPlayer.setOnErrorListener { _, _, _ ->
                                                    playerError = "Unable to decode video stream."
                                                    true
                                                }
                                                mediaPlayer.prepareAsync()
                                            } catch (e: Exception) {
                                                playerError = e.localizedMessage ?: "Playback unavailable"
                                            }
                                        }

                                        override fun onSurfaceTextureSizeChanged(s: android.graphics.SurfaceTexture, w: Int, h: Int) {}
                                        override fun onSurfaceTextureDestroyed(s: android.graphics.SurfaceTexture): Boolean = true
                                        override fun onSurfaceTextureUpdated(s: android.graphics.SurfaceTexture) {}
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (isPrepared) {
                                        if (mediaPlayer.isPlaying) {
                                            mediaPlayer.pause()
                                            isPlaying = false
                                        } else {
                                            mediaPlayer.start()
                                            isPlaying = true
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isPrepared) {
                                        val nextMute = !isMuted
                                        val vol = if (nextMute) 0f else 1f
                                        mediaPlayer.setVolume(vol, vol)
                                        isMuted = nextMute
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                if (!reel.aiCaption.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = reel.aiCaption,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

fun formatTimeHm(hour: Long, minute: Long): String {
    val h = hour.toInt().coerceIn(0, 23)
    val m = minute.toInt().coerceIn(0, 59)
    val amPm = if (h >= 12) "PM" else "AM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return String.format(Locale.US, "%02d:%02d %s", h12, m, amPm)
}

fun formatEpochDateTime(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Not scheduled"
    val sdf = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
    return sdf.format(Date(epochMs))
}
