package com.vkmint.android.api.adapters

import com.vkmint.android.api.model.VKApiCommunity
import com.vkmint.android.api.model.VKApiPhoto
import com.vkmint.android.api.model.VKApiUser
import com.vkmint.android.domain.mappers.Dto2Model
import com.vkmint.common.kJson
import com.vkmint.android.link.internal.FeedbackLinkSpanFactory
import com.vkmint.android.model.FeedbackVKOfficial
import com.vkmint.android.model.FeedbackVKOfficial.ActionBrowserURL
import com.vkmint.android.model.FeedbackVKOfficial.ActionMessage
import com.vkmint.android.model.FeedbackVKOfficial.ActionURL
import com.vkmint.android.model.FeedbackVKOfficial.Attachment
import com.vkmint.android.model.FeedbackVKOfficial.ImageAdditional
import com.vkmint.android.model.FeedbackVKOfficialList
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.common.orZero
import com.vkmint.android.util.Utils
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElementOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

class FeedbackVKOfficialDtoAdapter :
    AbsDtoAdapter<FeedbackVKOfficialList>("FeedbackVKOfficialList") {

    private fun cleanText(v: String?): String? {
        if (v.isNullOrEmpty()) return v
        // Feedback payload sometimes comes as msgpack-ish binary/string mix; keep readable URL chars.
        return v.replace("\\/", "/")
            .replace("\\", "")
            .replace("&amp;", "&")
            .replace("\u0000", " ")
            .filter { it >= ' ' || it == '\n' || it == '\t' }
    }

    private fun extractCommentUrl(vararg texts: String?): String? {
        val rx =
            Regex("""https?://vk\.(?:ru|com|me)/[^\s"'<>|\]\[\\]*[?&]reply=\d+[^\s"'<>|\]\[\\]*""")
        val rx2 =
            Regex("""vk\.(?:ru|com|me)/(?:wall-?\d+_\d+|video-?\d+_\d+|clip-?\d+_\d+|photo-?\d+_\d+)[^\s"'<>|\]\[\\]*[?&]reply=\d+[^\s"'<>|\]\[\\]*""")
        val rx3 =
            Regex("""(wall|video|clip|photo)(-?\d+_\d+)\?[^\s"'<>|\]\[\\]*reply=(\d+)(?:&thread=(\d+))?""")
        for (raw in texts) {
            val t = cleanText(raw) ?: continue
            if (t.isEmpty()) continue
            val m = rx.find(t)?.value ?: rx2.find(t)?.value
            if (m != null) {
                val url = if (m.startsWith("http")) m else "https://$m"
                return url.substringBefore("|").substringBefore(" ").substringBefore("]")
            }
            val m3 = rx3.find(t)
            if (m3 != null) {
                val kind = m3.groupValues[1]
                val id = m3.groupValues[2]
                val reply = m3.groupValues[3]
                val thread = m3.groupValues.getOrNull(4).orEmpty()
                val base = "https://vk.ru/$kind$id?reply=$reply"
                return if (thread.isNotEmpty()) "$base&thread=$thread" else base
            }
        }
        return null
    }

    @Throws(Exception::class)
    override fun deserialize(
        json: JsonElement
    ): FeedbackVKOfficialList {
        if (!checkObject(json)) {
            throw Exception("$TAG error parse object")
        }
        val dtoList = FeedbackVKOfficialList()
        val root = json.jsonObject
        dtoList.items = ArrayList()

        val profiles: List<VKApiUser> =
            if (hasArray(root, "profiles")) kJson.decodeFromJsonElementOrNull(
                ListSerializer(VKApiUser.serializer()), root["profiles"]
            ).orEmpty() else emptyList()
        val groups: List<VKApiCommunity> =
            if (hasArray(root, "groups")) kJson.decodeFromJsonElementOrNull(
                ListSerializer(VKApiCommunity.serializer()), root["groups"]
            ).orEmpty() else emptyList()

        val photos: MutableList<VKApiPhoto> = ArrayList()
        if (hasArray(root, "photos")) {
            val temp = root["photos"]?.jsonArray
            for (i in temp.orEmpty()) {
                if (!checkObject(i)) {
                    continue
                }
                photos.add(kJson.decodeFromJsonElement(VKApiPhoto.serializer(), i))
            }
        }
        if (!hasArray(root, "items")) return dtoList
        for (i in root["items"]?.jsonArray.orEmpty()) {
            if (!checkObject(i)) {
                continue
            }
            val rootItem = i.jsonObject
            val dto = FeedbackVKOfficial()
            if (hasObject(rootItem, "action")) {
                val actionItem = rootItem["action"]?.jsonObject
                if ("authorize" == optString(actionItem, "type")) {
                    dto.action = ActionBrowserURL(optString(actionItem, "url"))
                } else if ("custom" == optString(
                        actionItem,
                        "type"
                    ) && optString(
                        rootItem,
                        "icon_type"
                    ) == "friend_found" && optString(
                        actionItem,
                        "url"
                    )?.contains("friends_swipe") != true
                ) {
                    dto.action = ActionURL(optString(actionItem, "url"))
                } else if ("custom" == optString(
                        actionItem,
                        "type"
                    ) && (optString(
                        actionItem,
                        "url"
                    )?.contains("/story") == true || optString(
                        actionItem,
                        "url"
                    )?.contains("/wall") == true || optString(
                        actionItem,
                        "url"
                    )?.contains("/music") == true)
                ) {
                    dto.action = ActionURL(optString(actionItem, "url"))
                } else if ("message_open" == optString(
                        actionItem,
                        "type"
                    ) && hasObject(actionItem, "context")
                ) {
                    val contextItem = actionItem["context"]?.jsonObject
                    dto.action = ActionMessage(
                        optLong(contextItem, "peer_id", 0),
                        optInt(contextItem, "conversation_message_id", 0)
                    )
                }
            }
            try {
                if (hasObject(rootItem, "action_buttons")) {
                    val actionButtons = rootItem["action_buttons"]?.jsonObject
                    for (ss1 in actionButtons.orEmpty().keys) {
                        if (checkArray(actionButtons?.get(ss1))) {
                            for (ss2 in actionButtons[ss1]?.jsonArray.orEmpty()) {
                                if (checkObject(ss2)) {
                                    val act = ss2.jsonObject
                                    if (hasObject(act, "action")) {
                                        val action = act["action"]?.jsonObject
                                        if ("hide_item" == optString(
                                                action,
                                                "type"
                                            ) && hasObject(action, "context")
                                        ) {
                                            val actionContext = action["context"]?.jsonObject
                                            dto.hideQuery = optString(actionContext, "query")
                                            if (dto.hideQuery.nonNullNoEmpty()) {
                                                break
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
            dto.iconType = optString(rootItem, "icon_type")
            val rawHeader = optString(rootItem, "header")
            val rawText = optString(rootItem, "text")
            val rawFooter = optString(rootItem, "footer")

            dto.header = rawHeader
            dto.header.nonNullNoEmpty {
                dto.header = it.replace("{date}", "")
                    .replace("'''(((?!''').)*)'''".toRegex(), "<b>$1</b>")
                    .replace("\\[vk(ontakte)?://[A-Za-z\\d/?=]+\\|([^]]+)]".toRegex(), "$2")

                try {
                    val matcher = FeedbackLinkSpanFactory.MENTIONS_AVATAR_PATTERN.find(it)
                    matcher?.let { sm ->
                        val type = sm.groupValues.getOrNull(1)
                        sm.groupValues.getOrNull(2)?.toLong()?.let { lit ->
                            dto.headerOwnerId =
                                if (type == "event" || type == "club" || type == "public") -lit else lit
                            if (dto.headerOwnerId.orZero() >= 0) {
                                for (n in profiles) {
                                    if (n.id == dto.headerOwnerId) {
                                        dto.headerOwnerAvatarUrl =
                                            Utils.firstNonEmptyString(n.photo_200, n.photo_100)
                                        break
                                    }
                                }
                            } else {
                                for (n in groups) {
                                    if (-n.id == dto.headerOwnerId) {
                                        dto.headerOwnerAvatarUrl =
                                            Utils.firstNonEmptyString(n.photo_200, n.photo_100)
                                        break
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }

            dto.text = rawText
            dto.text.nonNullNoEmpty {
                dto.text =
                    it.replace("{date}", "")
                        .replace("'''(((?!''').)*)'''".toRegex(), "<b>$1</b>")
                        .replace("\\[vk(ontakte)?://[A-Za-z\\d/?=]+\\|([^]]+)]".toRegex(), "$2")
            }
            dto.footer = rawFooter
            dto.footer.nonNullNoEmpty {
                dto.footer = it.replace("{date}", "")
                    .replace("'''(((?!''').)*)'''".toRegex(), "<b>$1</b>")
                    .replace("\\[vk(ontakte)?://[A-Za-z\\d/?=]+\\|([^]]+)]".toRegex(), "$2")
            }
            dto.time = optLong(rootItem, "date")
            dto.iconURL = optString(rootItem, "icon_url")
            val attachments: MutableList<Attachment> = ArrayList()
            if (hasObject(rootItem, "main_item")) {
                val mainItem = rootItem["main_item"]?.jsonObject
                if (hasArray(mainItem, "image_object")) {
                    val jsonPhotos2 = mainItem["image_object"]?.jsonArray
                    dto.iconURL =
                        jsonPhotos2?.get(jsonPhotos2.size - 1)?.asJsonObjectSafe?.get("url")?.asPrimitiveSafe?.content
                }
                if ("photo" == optString(mainItem, "type")) {
                    attachments.add(
                        kJson.decodeFromJsonElement(
                            Attachment.serializer(),
                            mainItem!!
                        )
                    )
                }
            }
            if (hasObject(rootItem, "additional_item")) {
                val additionalItem = rootItem["additional_item"]?.jsonObject
                if (hasArray(additionalItem, "image_object")) {
                    val array = additionalItem["image_object"]?.jsonArray
                    dto.images = ArrayList()
                    for (s in array.orEmpty()) {
                        if (!checkObject(s)) {
                            continue
                        }
                        val img: ImageAdditional =
                            kJson.decodeFromJsonElement(ImageAdditional.serializer(), s)
                        dto.images?.add(img)
                    }

                    if (hasObject(additionalItem, "action")) {
                        val actionItem = additionalItem["action"]?.jsonObject
                        if ("custom" == optString(actionItem, "type")) {
                            dto.imagesAction = ActionURL(optString(actionItem, "url"))
                        }
                    }
                }
                if ("photo" == optString(additionalItem, "type")) {
                    attachments.add(
                        kJson.decodeFromJsonElement(
                            Attachment.serializer(),
                            additionalItem!!
                        )
                    )
                }
            }
            if (hasArray(rootItem, "attachments")) {
                val temp = rootItem["attachments"]?.jsonArray
                for (a in temp.orEmpty()) {
                    if (!checkObject(a)) {
                        continue
                    }
                    attachments.add(kJson.decodeFromJsonElement(Attachment.serializer(), a))
                }
            }
            for (s in attachments) {
                if (s.type.isNullOrEmpty() || s.objectId.isNullOrEmpty() || s.type != "photo") {
                    continue
                }
                for (v in photos) {
                    if (v.owner_id.toString() + "_" + v.id == s.objectId) {
                        if (dto.attachments == null) {
                            dto.attachments = ArrayList()
                        }
                        dto.attachments?.add(Dto2Model.transform(v))
                        break
                    }
                }
            }
            // For like/comment notifications VK sometimes hides the comment link in text/html fields.
            // If we can find a wall comment link, prefer opening it (focuses the exact comment).
            val commentUrl = extractCommentUrl(
                rawHeader, rawText, rawFooter,
                dto.header, dto.text, dto.footer,
                (dto.action as? ActionURL)?.getUrl(),
                (dto.action as? ActionBrowserURL)?.getUrl(),
                rootItem.toString()
            )
            if (commentUrl != null && (dto.iconType == "like" || dto.iconType == "comment" || dto.iconType == "reply" || dto.iconType == "mention")) {
                dto.action = ActionURL(commentUrl)
            }
            dtoList.items?.add(dto)
        }
        return dtoList
    }

    companion object {
        private val TAG = FeedbackVKOfficialDtoAdapter::class.simpleName.orEmpty()
    }
}
