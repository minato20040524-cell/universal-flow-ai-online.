package app.nexusstudio.vickith

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.*
import androidx.compose.ui.semantics.*

/** Tempat permata kerja di layar proses. Permatanya sendiri digambar oleh latar ([LatarView]) supaya menyatu dengan cahayanya; di sini hanya ruang dan kemajuannya. */
@Composable
fun Perakitan(maju: () -> Float, m: Modifier) {
    SideEffect { Langit.maju = maju() }
    LaunchedEffect(Unit) { snapshotFlow(maju).collect { Langit.maju = it } }
    Spacer(m.onGloballyPositioned { val r = it.boundsInRoot(); Langit.wadah = Rect(r.left, r.top, r.right, r.bottom) }.semantics { contentDescription = "Video sedang disusun dari permata" })
}
