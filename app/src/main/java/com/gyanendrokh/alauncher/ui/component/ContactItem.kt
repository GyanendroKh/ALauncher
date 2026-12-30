package com.gyanendrokh.alauncher.ui.component

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.model.Contact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Everything that can be done with a contact on the home screen. */
class ContactActions(
    val call: (Contact) -> Unit = {},
    val text: (Contact) -> Unit = {},
    val open: (Contact) -> Unit = {}
)

@Composable
fun ContactItem(contact: Contact, actions: ContactActions, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .combinedClickable(
                onClickLabel = stringResource(R.string.call),
                onClick = { actions.call(contact) },
                onLongClickLabel = stringResource(R.string.open_contact),
                onLongClick = { actions.open(contact) }
            )
            .fillMaxWidth()
            .padding(vertical = 10.dp, horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = contact.number,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            modifier = Modifier.padding(horizontal = 12.dp),
            onClick = { actions.text(contact) }
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_message),
                contentDescription = stringResource(R.string.text_contact, contact.name)
            )
        }

        ContactPhoto(contact)
    }
}

/** The photo, or the first letter of the name. */
@Composable
private fun ContactPhoto(contact: Contact) {
    val context = LocalContext.current
    val photo by produceState<ImageBitmap?>(initialValue = null, context, contact.photoUri) {
        value = contact.photoUri?.let { context.loadPhoto(it) }
    }

    Box(
        modifier = Modifier
            .size(dimensionResource(R.dimen.app_icon_size))
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        when (val bitmap = photo) {
            null -> Text(
                // Screen readers already have the name.
                modifier = Modifier.clearAndSetSemantics {},
                text = contact.name.trim().take(1).uppercase(),
                style = MaterialTheme.typography.titleLarge
            )

            else -> Image(
                modifier = Modifier.fillMaxSize(),
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop
            )
        }
    }
}

private suspend fun Context.loadPhoto(uri: String): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        contentResolver.openInputStream(uri.toUri())?.use(BitmapFactory::decodeStream)
            ?.asImageBitmap()
    } catch (e: IOException) {
        Log.w("ContactItem", "Unable to load a photo", e)
        null
    } catch (e: SecurityException) {
        // The permission was just revoked.
        Log.w("ContactItem", "Unable to load a photo", e)
        null
    }
}
