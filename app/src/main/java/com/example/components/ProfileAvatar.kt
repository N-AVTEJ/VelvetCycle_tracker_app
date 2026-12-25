package com.example.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalVelvetColors
import com.example.utils.ProfileAvatarHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ProfileAvatar(
    photoPath: String?,
    avatarEmoji: String?,
    photoVersion: Long,
    userName: String,
    size: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalVelvetColors.current

    val loadedBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = photoPath,
        key2 = photoVersion
    ) {
        value = if (ProfileAvatarHelper.hasSavedProfilePhoto(photoPath)) {
            withContext(Dispatchers.IO) {
                try {
                    BitmapFactory.decodeFile(File(photoPath!!).absolutePath)?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
        } else {
            null
        }
    }

    val avatarContent: @Composable () -> Unit = {
        val circleModifier = Modifier
            .size(size)
            .clip(CircleShape)

        when {
            loadedBitmap != null -> {
                Image(
                    bitmap = loadedBitmap!!,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = circleModifier.border(
                        width = 1.5.dp,
                        color = colors.pinkAccent.copy(alpha = 0.45f),
                        shape = CircleShape
                    )
                )
            }
            !avatarEmoji.isNullOrBlank() -> {
                Box(
                    modifier = circleModifier
                        .background(colors.pinkAccent.copy(alpha = 0.14f))
                        .border(
                            width = 1.5.dp,
                            color = colors.pinkAccent.copy(alpha = 0.65f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = avatarEmoji,
                        fontSize = (size.value * 0.50f).sp
                    )
                }
            }
            else -> {
                Box(
                    modifier = circleModifier.background(colors.pinkAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = ProfileAvatarHelper.getInitialLetter(userName),
                        color = Color.White,
                        fontSize = (size.value * 0.44f).sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (onClick != null) {
        Box(
            modifier = modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics {
                    if (contentDescription != null) {
                        this.contentDescription = contentDescription
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            avatarContent()
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .semantics {
                    if (contentDescription != null) {
                        this.contentDescription = contentDescription
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                avatarContent()
            }
        }
    }
}
