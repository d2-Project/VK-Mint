package com.vkmint.android.domain.impl

import com.vkmint.android.api.Fields
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.db.interfaces.IStorages
import com.vkmint.android.db.model.entity.TopicDboEntity
import com.vkmint.android.domain.FetchMode
import com.vkmint.android.domain.interfaces.IBoardInteractor
import com.vkmint.android.domain.interfaces.IOwnersRepository
import com.vkmint.android.domain.mappers.Dto2Entity.buildTopicDbo
import com.vkmint.android.domain.mappers.Dto2Entity.mapOwners
import com.vkmint.android.domain.mappers.Dto2Model.transformOwners
import com.vkmint.android.domain.mappers.Entity2Model.buildTopicFromDbo
import com.vkmint.android.model.Topic
import com.vkmint.android.model.criteria.TopicsCriteria
import com.vkmint.android.util.Utils.listEmptyIfNull
import com.vkmint.android.util.VKOwnIds
import com.vkmint.common.util.coroutines.CoroutinesUtils.andThen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlin.math.abs

class BoardInteractor(
    private val networker: INetworker,
    private val stores: IStorages,
    private val ownersRepository: IOwnersRepository
) : IBoardInteractor {
    override fun getCachedTopics(accountId: Long, ownerId: Long): Flow<List<Topic>> {
        val criteria = TopicsCriteria(accountId, ownerId)
        return stores.topics()
            .getByCriteria(criteria)
            .flatMapConcat { dbos ->
                val ids = VKOwnIds()
                for (dbo in dbos) {
                    ids.append(dbo.creatorId)
                    ids.append(dbo.updatedBy)
                }
                ownersRepository.findBaseOwnersDataAsBundle(
                    accountId,
                    ids.all,
                    FetchMode.ANY
                )
                    .map {
                        val topics: MutableList<Topic> = ArrayList(dbos.size)
                        for (dbo in dbos) {
                            topics.add(buildTopicFromDbo(dbo, it))
                        }
                        topics
                    }
            }
    }

    //public static final int ORDER_DESCENDING_UPDATE_TIME = 1;
    //public static final int ORDER_DESCENDING_CREATE_TIME = 2;
    //public static final int ORDER_ASCENDING_UPDATE_TIME = -1;
    //public static final int ORDER_ASCENDING_CREATE_TIME = -2;
    override fun getActualTopics(
        accountId: Long,
        ownerId: Long,
        count: Int,
        offset: Int
    ): Flow<List<Topic>> {
        return networker.vkDefault(accountId)
            .board()
            .getTopics(
                abs(ownerId),
                null,
                null,
                offset,
                count,
                true,
                null,
                null,
                Fields.FIELDS_BASE_OWNER
            )
            .flatMapConcat { response ->
                val dtos = listEmptyIfNull(response.items)
                val dbos: MutableList<TopicDboEntity> = ArrayList(dtos.size)
                for (dto in dtos) {
                    dbos.add(buildTopicDbo(dto))
                }
                val ownerEntities = mapOwners(response.profiles, response.groups)
                val ownerIds = VKOwnIds()
                for (dbo in dbos) {
                    ownerIds.append(dbo.creatorId)
                    ownerIds.append(dbo.updatedBy)
                }
                val owners = transformOwners(response.profiles, response.groups)
                stores.topics()
                    .store(
                        accountId,
                        ownerId,
                        dbos,
                        ownerEntities,
                        response.canAddTopics == 1,
                        response.defaultOrder,
                        offset == 0
                    )
                    .andThen(
                        ownersRepository.findBaseOwnersDataAsBundle(
                            accountId,
                            ownerIds.all,
                            FetchMode.ANY,
                            owners
                        )
                            .map {
                                val topics: MutableList<Topic> = ArrayList(dbos.size)
                                for (dbo in dbos) {
                                    topics.add(buildTopicFromDbo(dbo, it))
                                }
                                topics
                            })
            }
    }
}