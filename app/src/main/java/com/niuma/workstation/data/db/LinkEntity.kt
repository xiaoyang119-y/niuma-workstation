package com.niuma.workstation.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 一个链接卡片对应一条记录。
 */
@Entity(
    tableName = "links",
    indices = [Index("pinned"), Index("sortOrder"), Index("url"), Index("remoteKey")]
)
data class LinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val iconType: String,
    val iconData: String? = null,
    val colorSeed: String,
    val tags: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long? = null,
    val openCount: Int = 0,
    val pinned: Boolean = false,
    val sortOrder: Int = 0,

    // 云端配置相关。本地用户手动添加的链接永远是 local；
    // 用户编辑过的云端链接标记 locallyEdited，后续同步不覆盖其名称/标签等修改。
    val source: String = SOURCE_LOCAL,
    val remoteKey: String? = null,
    val locallyEdited: Boolean = false
) {
    companion object {
        const val ICON_FAVICON = "favicon"
        const val ICON_LETTER = "letter"
        const val ICON_CUSTOM = "custom"

        const val SOURCE_LOCAL = "local"
        const val SOURCE_REMOTE = "remote"
    }
}
