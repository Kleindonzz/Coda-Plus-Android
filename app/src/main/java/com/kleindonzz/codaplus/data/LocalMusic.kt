package com.kleindonzz.codaplus.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore

/** 本地音乐：读取系统媒体库音频（需 READ_MEDIA_AUDIO 权限）。 */
object LocalMusic {
    fun query(context: Context): List<Track> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sort = "${MediaStore.Audio.Media.TITLE} ASC"
        val result = mutableListOf<Track>()
        runCatching {
            context.contentResolver.query(collection, projection, selection, null, sort)
                ?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val uri = ContentUris.withAppendedId(collection, id)
                        val albumId = cursor.getLong(albumIdCol)
                        result += Track(
                            id = "local-$id",
                            title = cursor.getString(titleCol).orEmpty(),
                            artist = cursor.getString(artistCol).orEmpty(),
                            album = cursor.getString(albumCol).orEmpty(),
                            coverUrl = "content://media/external/audio/albumart/$albumId",
                            durationMs = cursor.getLong(durCol),
                            provider = "local",
                            streamUrl = uri.toString(),
                        )
                    }
                }
        }
        return result
    }
}
