package com.eblis.whenwasit.ui.components

import android.graphics.Bitmap
import androidx.annotation.ColorRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.eblis.whenwasit.R
import com.eblis.whenwasit.data.contacts.ContactPhotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The contact's photo, loaded off the main thread; null while loading or when there is none. */
@Composable
fun rememberContactPhoto(contactId: Long?, highRes: Boolean = false): Bitmap? {
    val context = LocalContext.current
    val photo by produceState(initialValue = contactId?.takeIf { !highRes }?.let(ContactPhotos::cached), contactId, highRes) {
        value = contactId?.let { id -> withContext(Dispatchers.IO) { ContactPhotos.load(context.applicationContext, id, highRes) } }
    }
    return photo
}

@Composable
fun ContactAvatar(contactId: Long?, size: Dp, modifier: Modifier = Modifier) {
    val photo = rememberContactPhoto(contactId) ?: return
    Image(
        bitmap = photo.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(CircleShape),
    )
}

/** Background highlighting how soon the date is (same colors as the original lists). */
@ColorRes
fun daysLeftColorRes(days: Int): Int? = when (days) {
    0 -> R.color.cardview_birthday
    1 -> R.color.cardview_tomorrow
    2 -> R.color.cardview_in_2_days
    3 -> R.color.cardview_in_3_days
    else -> null
}

@Composable
fun daysLeftColor(days: Int): Color? = daysLeftColorRes(days)?.let { colorResource(it) }

/** Readable text color on top of [background]. */
fun contentColorOn(background: Color): Color = if (background.luminance() > 0.5f) Color(0xDE000000) else Color.White

private val AGE_COLORS = intArrayOf(
    R.color.age1, R.color.age2, R.color.age3, R.color.age4,
    R.color.age5, R.color.age6, R.color.age7, R.color.age8,
)

/** Age in a circle colored by decade. */
@Composable
fun AgeBadge(age: Int, modifier: Modifier = Modifier) {
    val color = colorResource(AGE_COLORS[(age / 10).coerceIn(0, AGE_COLORS.size - 1)])
    Box(
        modifier = modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(age.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

/** A titled card used to group details. */
@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            content()
        }
    }
}
