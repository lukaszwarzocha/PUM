package com.example.stacjecenypaliw.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.stacjecenypaliw.data.*
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream

/** Wczytuje zdjęcie z podanego adresu, zmniejsza je do ok. 2048 px i obraca zgodnie z EXIF. */
internal fun loadBitmap(context: Context, uri: Uri): Bitmap {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val options = BitmapFactory.Options().apply { inSampleSize = 1 }
    while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize > 2048) options.inSampleSize *= 2
    val bitmap = checkNotNull(resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) })
    val orientation = resolver.openInputStream(uri)?.use {
        android.media.ExifInterface(it).getAttributeInt(
            android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
    } ?: android.media.ExifInterface.ORIENTATION_NORMAL
    val degrees = when (orientation) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (degrees == 0f) return bitmap
    val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

internal fun jpeg(input: Bitmap): ByteArray {
    val factor = minOf(1.0,1280.0/maxOf(input.width,input.height))
    val image = Bitmap.createScaledBitmap(input,(input.width*factor).toInt().coerceAtLeast(1),
        (input.height*factor).toInt().coerceAtLeast(1),true)
    for (quality in listOf(85,70,55,40,25)) {
        val out=ByteArrayOutputStream()
        if (image.compress(Bitmap.CompressFormat.JPEG,quality,out) && out.size()<=300000) return out.toByteArray()
    }
    error("Za duże zdjęcie")
}

@Composable
internal fun Board(bytes: ByteArray) {
    val photo by produceState<Bitmap?>(null,bytes) {
        value=withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes,0,bytes.size) }
    }
    photo?.let { image ->
        var expanded by remember { mutableStateOf(false) }
        Image(image.asImageBitmap(),"Zdjęcie cennika",
            Modifier.fillMaxWidth().height(if(expanded) 360.dp else 150.dp).clickable { expanded=!expanded })
    }
}

@Composable
fun CommunityInfo(station: Station, signed: Boolean, edit: () -> Unit, login: () -> Unit) {
    val backend=FirebaseBackend.get(LocalContext.current)
    var photo by remember(station.id) { mutableStateOf<ByteArray?>(null) }
    var caption by remember(station.id) { mutableStateOf("") }
    if(backend!=null) DisposableEffect(station.id) {
        val listener=backend.database.collection("stations").document(station.id)
            .collection("photos").document("board").addSnapshotListener { snap,_ ->
                photo=snap?.takeIf { it.exists() }?.getBlob("photo")?.toBytes()
                caption=snap?.getString("author").orEmpty().let { author ->
                    val time=snap?.getTimestamp("updatedAt")?.toDate()?.toInstant()?.dateLabel().orEmpty()
                    listOf("Zdjęcie cennika",time,author).filter { it.isNotBlank() }.joinToString("  ·  ")
                }
            }
        onDispose {listener.remove()}
    }
    photo?.let {
        Text(caption,style=MaterialTheme.typography.bodySmall)
        Board(it)
    }
    if(!signed) {
        Text("Dodawanie cen i zdjęć wymaga konta.")
        OutlinedButton(onClick=login) { Text("Zaloguj się") }
        return
    }
    Button(onClick=edit,modifier=Modifier.fillMaxWidth()) { Text("Zaktualizuj cenę") }
}
