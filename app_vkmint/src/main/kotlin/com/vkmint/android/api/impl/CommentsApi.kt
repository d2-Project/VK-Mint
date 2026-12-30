package com.vkmint.android.api.impl

import com.vkmint.android.Constants
import com.vkmint.android.api.TokenType
import com.vkmint.android.api.exceptions.ApiException
import com.vkmint.android.api.interfaces.ICommentsApi
import com.vkmint.android.api.interfaces.providers.IServiceProvider
import com.vkmint.android.api.model.response.CustomCommentsResponse
import com.vkmint.android.api.services.ICommentsService
import com.vkmint.common.orZero
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map

internal class CommentsApi(accountId: Long, provider: IServiceProvider) :
    AbsApi(accountId, provider), ICommentsApi {
    override fun get(
        sourceType: String?,
        ownerId: Long,
        sourceId: Int,
        offset: Int?,
        count: Int?,
        sort: String?,
        startCommentId: Int?,
        threadComment: Int?,
        accessKey: String?,
        fields: String?
    ): Flow<CustomCommentsResponse> {
        val threadId = threadComment.orZero()
        return provideService(ICommentsService(), TokenType.USER)
            .flatMapConcat {
                it.get(
                    "var comment_id = 0;\n" +
                            "if(Args.comment_id != null){ comment_id = parseInt(Args.comment_id); }\n" +
                            "if(comment_id == null){ comment_id = 0; }\n" +
                            "var owner_id = 0;\n" +
                            "if(Args.owner_id != null){ owner_id = parseInt(Args.owner_id); }\n" +
                            "if(owner_id == null){ owner_id = 0; }\n" +
                            "var source_id = 0;\n" +
                            "if(Args.source_id != null){ source_id = parseInt(Args.source_id); }\n" +
                            "if(source_id == null){ source_id = 0; }\n" +
                            "var start_comment_id = 0;\n" +
                            "if(Args.start_comment_id != null){ start_comment_id = parseInt(Args.start_comment_id); }\n" +
                            "if(start_comment_id == null){ start_comment_id = 0; }\n" +
                            "var offset = 0;\n" +
                            "if(Args.offset != null){ offset = parseInt(Args.offset); }\n" +
                            "if(offset == null){ offset = 0; }\n" +
                            "var count = 20;\n" +
                            "if(Args.count != null){ count = parseInt(Args.count); }\n" +
                            "if(count == null){ count = 20; }\n" +
                            "var sort = \"asc\";\n" +
                            "if(Args.sort != null){ sort = Args.sort; }\n" +
                            "var access_key = Args.access_key;\n" +
                            "var source_type = Args.source_type;\n" +
                            "var fields = Args.fields;\n" +
                            "\n" +
                            "var positive_group_id = owner_id;\n" +
                            "if(owner_id < 0){ positive_group_id = 0 - owner_id; }\n" +
                            "\n" +
                            "var admin_level = 0;\n" +
                            "if(owner_id < 0){\n" +
                            "    var g = API.groups.getById({\"v\":\"" + Constants.API_VERSION + "\",\"group_id\":positive_group_id,\"fields\":\"admin_level\"});\n" +
                            "    if(g != null){\n" +
                            "        if(g.groups != null){\n" +
                            "            if(g.groups.length > 0){\n" +
                            "                if(g.groups[0] != null){\n" +
                            "                    if(g.groups[0].admin_level != null){ admin_level = parseInt(g.groups[0].admin_level); }\n" +
                            "                }\n" +
                            "            }\n" +
                            "        }\n" +
                            "    }\n" +
                            "    if(admin_level == null){ admin_level = 0; }\n" +
                            "}\n" +
                            "\n" +
                            "var result = null;\n" +
                            "if(source_type == \"post\"){\n" +
                            "    var post_params = {\"v\":\"" + Constants.API_VERSION + "\",\"owner_id\":owner_id, \n" +
                            "        \"post_id\":source_id, \n" +
                            "        \"need_likes\":\"1\", \n" +
                            "        \"offset\":offset, \n" +
                            "        \"count\":count, \n" +
                            "        \"sort\":sort, \n" +
                            "        \"preview_length\":\"0\", \n" +
                            "        \"extended\":\"1\",\n" +
                            "        \"thread_items_count\":\"10\",\n" +
                            "        \"fields\":fields\n" +
                            "    };\n" +
                            "    if(start_comment_id > 0){ post_params.start_comment_id = start_comment_id; }\n" +
                            "    if(comment_id > 0){ post_params.comment_id = comment_id; }\n" +
                            "    result = API.wall.getComments(post_params);\n" +
                            "}\n" +
                            "\n" +
                            "if(source_type == \"photo\"){\n" +
                            "    result = API.photos.getComments({\"v\":\"" + Constants.API_VERSION + "\",\"owner_id\":owner_id, \n" +
                            "        \"photo_id\":source_id, \n" +
                            "        \"need_likes\":\"1\", \n" +
                            "        \"start_comment_id\":start_comment_id, \n" +
                            "        \"offset\":offset, \n" +
                            "        \"count\":count, \n" +
                            "        \"sort\":sort, \n" +
                            "        \"extended\":\"1\",\n" +
                            "        \"fields\":fields,\n" +
                            "        \"access_key\":access_key});\n" +
                            "}\n" +
                            "\n" +
                            "if(source_type == \"video\"){\n" +
                            "    result = API.video.getComments({\"v\":\"" + Constants.API_VERSION + "\",\"owner_id\":owner_id, \n" +
                            "        \"video_id\":source_id, \n" +
                            "        \"need_likes\":\"1\", \n" +
                            "        \"start_comment_id\":start_comment_id, \n" +
                            "        \"offset\":offset, \n" +
                            "        \"count\":count, \n" +
                            "        \"sort\":sort, \n" +
                            "        \"extended\":\"1\",\n" +
                            "        \"fields\":fields\n" +
                            "    });\n" +
                            "}\n" +
                            "\n" +
                            "if(source_type == \"topic\"){\n" +
                            "    var topic_params = {\"v\":\"" + Constants.API_VERSION + "\",\"group_id\":positive_group_id, \n" +
                            "        \"topic_id\":source_id, \n" +
                            "        \"need_likes\":\"1\", \n" +
                            "        \"offset\":offset, \n" +
                            "        \"count\":count, \n" +
                            "        \"sort\":sort, \n" +
                            "        \"extended\":\"1\"};\n" +
                            "    if(start_comment_id > 0){ topic_params.start_comment_id = start_comment_id; }\n" +
                            "    result = API.board.getComments(topic_params);\n" +
                            "}\n" +
                            "\n" +
                            "var first_id = 0;\n" +
                            "if(source_type == \"post\"){\n" +
                            "   var first_params = {\"v\":\"" + Constants.API_VERSION + "\",\"owner_id\":owner_id, \"post_id\":source_id, \"count\":1, \"sort\":\"asc\"};\n" +
                            "   if(comment_id > 0){ first_params.comment_id = comment_id; }\n" +
                            "   var first = API.wall.getComments(first_params);\n" +
                            "   if(first != null){ if(first.items != null){ if(first.items.length != null){ if(first.items.length > 0){ if(first.items[0] != null){ if(first.items[0].id != null){ first_id = parseInt(first.items[0].id); } } } } } }\n" +
                            "}\n" +
                            "if(source_type == \"photo\"){\n" +
                            "   var firstp = API.photos.getComments({\"v\":\"" + Constants.API_VERSION + "\",\"owner_id\":owner_id, \"photo_id\":source_id, \"count\":1, \"sort\":\"asc\", \"access_key\":access_key});\n" +
                            "   if(firstp != null){ if(firstp.items != null){ if(firstp.items.length != null){ if(firstp.items.length > 0){ if(firstp.items[0] != null){ if(firstp.items[0].id != null){ first_id = parseInt(firstp.items[0].id); } } } } } }\n" +
                            "}\n" +
                            "if(source_type == \"video\"){\n" +
                            "   var firstv = API.video.getComments({\"v\":\"" + Constants.API_VERSION + "\",\"owner_id\":owner_id, \"video_id\":source_id, \"count\":1, \"sort\":\"asc\"});\n" +
                            "   if(firstv != null){ if(firstv.items != null){ if(firstv.items.length != null){ if(firstv.items.length > 0){ if(firstv.items[0] != null){ if(firstv.items[0].id != null){ first_id = parseInt(firstv.items[0].id); } } } } } }\n" +
                            "}\n" +
                            "\n" +
                            "var last_id = 0;\n" +
                            "if(source_type == \"post\"){\n" +
                            "    var last_params = {\"v\":\"" + Constants.API_VERSION + "\",\"owner_id\":owner_id, \"post_id\":source_id, \"count\":1, \"sort\":\"desc\"};\n" +
                            "    if(comment_id > 0){ last_params.comment_id = comment_id; }\n" +
                            "    var last = API.wall.getComments(last_params);\n" +
                            "    if(last != null){ if(last.items != null){ if(last.items.length != null){ if(last.items.length > 0){ if(last.items[0] != null){ if(last.items[0].id != null){ last_id = parseInt(last.items[0].id); } } } } } }\n" +
                            "}\n" +
                            "if(source_type == \"photo\"){\n" +
                            "    var lastp = API.photos.getComments({\"v\":\"" + Constants.API_VERSION + "\",\"owner_id\":owner_id, \"photo_id\":source_id, \"count\":1, \"sort\":\"desc\"});\n" +
                            "    if(lastp != null){ if(lastp.items != null){ if(lastp.items.length != null){ if(lastp.items.length > 0){ if(lastp.items[0] != null){ if(lastp.items[0].id != null){ last_id = parseInt(lastp.items[0].id); } } } } } }\n" +
                            "}\n" +
                            "if(source_type == \"video\"){\n" +
                            "    var lastv = API.video.getComments({\"v\":\"" + Constants.API_VERSION + "\",\"owner_id\":owner_id, \"video_id\":source_id, \"count\":1, \"sort\":\"desc\"});\n" +
                            "    if(lastv != null){ if(lastv.items != null){ if(lastv.items.length != null){ if(lastv.items.length > 0){ if(lastv.items[0] != null){ if(lastv.items[0].id != null){ last_id = parseInt(lastv.items[0].id); } } } } } }\n" +
                            "}\n" +
                            "\n" +
                            "return {\"main\": result, \n" +
                            "    \"first_id\": first_id, \n" +
                            "    \"last_id\": last_id, \n" +
                            "    \"admin_level\": admin_level};",
                    sourceType,
                    ownerId,
                    sourceId,
                    offset,
                    count,
                    sort,
                    startCommentId,
                    threadId,
                    accessKey,
                    fields
                )
                    .map { response ->
                        // execute may succeed at the transport level while board.getComments fails.
                        if (sourceType == "topic") {
                            response.executeErrors?.filterNotNull()?.firstOrNull()?.let { e ->
                                throw ApiException(e)
                            }
                        }
                        extractResponseWithErrorHandling<CustomCommentsResponse>()(response).also { r ->
                            if (sourceType == "topic") {
                                val main =
                                    checkNotNull(r.main) { "VK returned no topic comments response" }
                                check(
                                    !main.comments.isNullOrEmpty() || main.count == 0 ||
                                            (offset ?: 0) >= main.count
                                ) {
                                    "VK returned an empty topic page before the end"
                                }
                            }
                        }
                    }
            }
    }
}
