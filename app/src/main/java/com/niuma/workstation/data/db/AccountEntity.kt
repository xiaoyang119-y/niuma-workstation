package com.niuma.workstation.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 某个链接下保存的多个账号。密码不存明文，passwordCipher 由 Android Keystore 加密。
 */
@Entity(
    tableName = "accounts",
    indices = [Index("linkId")]
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val linkId: Long,
    val label: String = "默认账号",
    val username: String,
    val passwordCipher: String,
    val createdAt: Long = System.currentTimeMillis(),
    val lastUsedAt: Long? = null
)
