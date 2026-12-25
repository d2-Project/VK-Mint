package com.vkmint.android.api.impl

import com.vkmint.android.api.Fields
import com.vkmint.android.api.TokenType
import com.vkmint.android.api.interfaces.IPollsApi
import com.vkmint.android.api.interfaces.providers.IServiceProvider
import com.vkmint.android.api.model.VKApiPoll
import com.vkmint.android.api.model.VKApiUser
import com.vkmint.android.api.services.IPollsService
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.checkInt
import com.vkmint.common.util.coroutines.CoroutinesUtils.emptyListFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

internal class PollsApi(accountId: Long, provider: IServiceProvider) :
    AbsApi(accountId, provider), IPollsApi {
    override fun create(
        question: String?,
        isAnonymous: Boolean?,
        isMultiple: Boolean?,
        disableUnvote: Boolean,
        backgroundId: Int?,
        ownerId: Long,
        addAnswers: List<String>
    ): Flow<VKApiPoll> {
        return provideService(IPollsService(), TokenType.USER)
            .flatMapConcat {
                it.create(
                    question,
                    integerFromBoolean(isAnonymous),
                    integerFromBoolean(isMultiple),
                    integerFromBoolean(disableUnvote),
                    backgroundId,
                    ownerId,
                    Json.encodeToString(ListSerializer(String.serializer()), addAnswers)
                )
                    .map(extractResponseWithErrorHandling())
            }
    }

    override fun deleteVote(
        ownerId: Long?,
        pollId: Int,
        answerId: Long,
        isBoard: Boolean?
    ): Flow<Boolean> {
        return provideService(IPollsService(), TokenType.USER)
            .flatMapConcat {
                it.deleteVote(ownerId, pollId, answerId, integerFromBoolean(isBoard))
                    .map(extractResponseWithErrorHandling())
                    .checkInt()
            }
    }

    override fun addVote(
        ownerId: Long,
        pollId: Int,
        answerIds: Set<Long>,
        isBoard: Boolean?
    ): Flow<Boolean> {
        return provideService(IPollsService(), TokenType.USER)
            .flatMapConcat {
                it.addVote(ownerId, pollId, join(answerIds, ","), integerFromBoolean(isBoard))
                    .map(extractResponseWithErrorHandling())
                    .checkInt()
            }
    }

    override fun getById(ownerId: Long, isBoard: Boolean?, pollId: Int): Flow<VKApiPoll> {
        return provideService(IPollsService(), TokenType.USER)
            .flatMapConcat {
                it.getById(ownerId, integerFromBoolean(isBoard), pollId)
                    .map(extractResponseWithErrorHandling())
            }
    }

    override fun getBackgrounds(): Flow<List<VKApiPoll.Background>> {
        return provideService(IPollsService(), TokenType.USER)
            .flatMapConcat {
                it.getBackgrounds()
                    .map(extractResponseWithErrorHandling())
            }
    }

    override fun getVoters(
        ownerId: Long,
        pollId: Int,
        isBoard: Int?,
        answer_ids: List<Long>, offset: Int?, count: Int?
    ): Flow<List<VKApiUser>> {
        val ids = join(answer_ids, ",") { it.toString() } ?: return emptyListFlow()
        return provideService(IPollsService(), TokenType.USER)
            .flatMapConcat { s ->
                s.getVoters(
                    ownerId,
                    pollId,
                    isBoard,
                    ids,
                    offset,
                    count,
                    Fields.FIELDS_BASE_USER,
                    null
                )
                    .map(extractResponseWithErrorHandling())
                    .map {
                        Utils.listEmptyIfNull(if (it.isEmpty()) null else it[0].users?.items)
                    }
            }
    }
}