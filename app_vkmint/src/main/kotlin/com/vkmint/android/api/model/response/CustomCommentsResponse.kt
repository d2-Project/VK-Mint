package com.vkmint.android.api.model.response

import com.vkmint.android.api.adapters.CustomCommentsResponseDtoAdapter
import com.vkmint.android.api.model.VKApiComment
import com.vkmint.android.api.model.VKApiCommunity
import com.vkmint.android.api.model.VKApiPoll
import com.vkmint.android.api.model.VKApiUser
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable(with = CustomCommentsResponseDtoAdapter::class)
class CustomCommentsResponse {
    // Parse manually in CustomCommentsResponseAdapter
    var main: Main? = null
    var firstId: Int? = null
    var lastId: Int? = null
    var admin_level: Int? = null

    @Serializable
    class Main {
        @SerialName("count")
        var count = 0

        @SerialName("items")
        var comments: List<VKApiComment>? = null

        @SerialName("profiles")
        var profiles: List<VKApiUser>? = null

        @SerialName("groups")
        var groups: List<VKApiCommunity>? = null

        @SerialName("poll")
        var poll: VKApiPoll? = null

        @SerialName("can_post")
        var can_post: Boolean = true
    }
}
