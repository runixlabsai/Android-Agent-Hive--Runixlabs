package com.example.omniagent.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "mcp_endpoints",
    indices = [
        Index(value = ["transport_type"])
    ]
)
data class McpEndpointEntity(
    @PrimaryKey
    val id: String,

    val name: String,

    @ColumnInfo(name = "transport_type")
    val transportType: String,

    @ColumnInfo(name = "target_uri")
    val targetUri: String,

    @ColumnInfo(name = "encrypted_auth_token")
    val encryptedAuthToken: String = "",

    @ColumnInfo(name = "is_custom")
    val isCustom: Boolean = true,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "cert_pin_sha256")
    val certPinSha256: String = ""
)
