package com.vkmint.android.api.impl

import com.vkmint.android.api.TokenType
import com.vkmint.android.api.interfaces.IAccountApi
import com.vkmint.android.api.interfaces.IAccountApis
import com.vkmint.android.api.interfaces.IAudioApi
import com.vkmint.android.api.interfaces.IBoardApi
import com.vkmint.android.api.interfaces.ICommentsApi
import com.vkmint.android.api.interfaces.IDatabaseApi
import com.vkmint.android.api.interfaces.IDocsApi
import com.vkmint.android.api.interfaces.IFaveApi
import com.vkmint.android.api.interfaces.IFriendsApi
import com.vkmint.android.api.interfaces.IGroupsApi
import com.vkmint.android.api.interfaces.ILikesApi
import com.vkmint.android.api.interfaces.IMessagesApi
import com.vkmint.android.api.interfaces.INewsfeedApi
import com.vkmint.android.api.interfaces.INotificationsApi
import com.vkmint.android.api.interfaces.IOtherApi
import com.vkmint.android.api.interfaces.IPagesApi
import com.vkmint.android.api.interfaces.IPhotosApi
import com.vkmint.android.api.interfaces.IPollsApi
import com.vkmint.android.api.interfaces.IStatusApi
import com.vkmint.android.api.interfaces.IStoreApi
import com.vkmint.android.api.interfaces.IStoriesShortVideosApi
import com.vkmint.android.api.interfaces.IUsersApi
import com.vkmint.android.api.interfaces.IUtilsApi
import com.vkmint.android.api.interfaces.IVideoApi
import com.vkmint.android.api.interfaces.IWallApi
import com.vkmint.android.api.interfaces.providers.IServiceProvider
import com.vkmint.android.api.interfaces.providers.IVKRestProvider
import com.vkmint.android.api.rest.IServiceRest
import com.vkmint.android.api.rest.SimplePostHttp
import com.vkmint.android.exception.TokenTypeInvalidException
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.settings.ISettings
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlowThrowable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class VKApies private constructor(
    accountId: Long,
    useCustomToken: Boolean,
    customAccessToken: String?,
    provider: IVKRestProvider
) : IAccountApis {
    private val messagesApi: IMessagesApi
    private val photosApi: IPhotosApi
    private val friendsApi: IFriendsApi
    private val docsApi: IDocsApi
    private val wallApi: IWallApi
    private val newsfeedApi: INewsfeedApi
    private val commentsApi: ICommentsApi
    private val notificationsApi: INotificationsApi
    private val videoApi: IVideoApi
    private val boardApi: IBoardApi
    private val usersApi: IUsersApi
    private val groupsApi: IGroupsApi
    private val accountApi: IAccountApi
    private val databaseApi: IDatabaseApi
    private val audioApi: IAudioApi
    private val statusApi: IStatusApi
    private val likesApi: ILikesApi
    private val pagesApi: IPagesApi
    private val storeApi: IStoreApi
    private val faveApi: IFaveApi
    private val pollsApi: IPollsApi
    private val utilsApi: IUtilsApi
    private val storiesApi: IStoriesShortVideosApi
    private val otherApi: IOtherApi
    override fun messages(): IMessagesApi {
        return messagesApi
    }

    override fun photos(): IPhotosApi {
        return photosApi
    }

    override fun friends(): IFriendsApi {
        return friendsApi
    }

    override fun wall(): IWallApi {
        return wallApi
    }

    override fun docs(): IDocsApi {
        return docsApi
    }

    override fun newsfeed(): INewsfeedApi {
        return newsfeedApi
    }

    override fun comments(): ICommentsApi {
        return commentsApi
    }

    override fun notifications(): INotificationsApi {
        return notificationsApi
    }

    override fun video(): IVideoApi {
        return videoApi
    }

    override fun board(): IBoardApi {
        return boardApi
    }

    override fun users(): IUsersApi {
        return usersApi
    }

    override fun groups(): IGroupsApi {
        return groupsApi
    }

    override fun account(): IAccountApi {
        return accountApi
    }

    override fun database(): IDatabaseApi {
        return databaseApi
    }

    override fun audio(): IAudioApi {
        return audioApi
    }

    override fun status(): IStatusApi {
        return statusApi
    }

    override fun likes(): ILikesApi {
        return likesApi
    }

    override fun stories(): IStoriesShortVideosApi {
        return storiesApi
    }

    override fun pages(): IPagesApi {
        return pagesApi
    }

    override fun store(): IStoreApi {
        return storeApi
    }

    override fun fave(): IFaveApi {
        return faveApi
    }

    override fun polls(): IPollsApi {
        return pollsApi
    }

    override fun utils(): IUtilsApi {
        return utilsApi
    }

    override fun other(): IOtherApi {
        return otherApi
    }

    companion object {
        private val lock = Any()
        private val APIS: MutableMap<Long, VKApies> = HashMap(1)
        fun create(accountId: Long, accessToken: String?, provider: IVKRestProvider): VKApies {
            return VKApies(accountId, true, accessToken, provider)
        }

        fun get(accountId: Long, provider: IVKRestProvider): VKApies {
            var apies: VKApies? = null
            synchronized(lock) {
                apies = APIS[accountId]
                if (apies == null) {
                    apies = VKApies(accountId, false, null, provider)
                    APIS[accountId] = apies
                }
            }
            return apies!!
        }

        fun remove(accountId: Long) {
            synchronized(lock) {
                APIS.remove(accountId)
            }
        }
    }

    init {
        val restProvider: IServiceProvider = object : IServiceProvider {
            override fun <T : IServiceRest> provideService(
                accountId: Long,
                serviceClass: T,
                @TokenType vararg tokenTypes: Int
            ): Flow<T> {
                return provideRest(
                    accountId,
                    *tokenTypes
                ).map {
                    serviceClass.addon(it)
                    serviceClass
                }
            }

            fun provideRest(aid: Long, @TokenType vararg tokenPolicy: Int): Flow<SimplePostHttp> {
                return if (aid == ISettings.IAccountsSettings.INVALID_ID) {
                    toFlowThrowable(UnsupportedOperationException("Please select account!"))
                } else if (useCustomToken) {
                    if (customAccessToken.nonNullNoEmpty()) {
                        provider.provideCustomRest(aid, customAccessToken)
                    } else {
                        toFlowThrowable(UnsupportedOperationException("Invalid custom access_token!"))
                    }
                } else {
                    val isCommunity = aid < 0
                    when {
                        isCommunity && Utils.intValueIn(TokenType.COMMUNITY, *tokenPolicy)
                                || !isCommunity && Utils.intValueIn(
                            TokenType.USER,
                            *tokenPolicy
                        ) -> {
                            provider.provideNormalRest(aid)
                        }

                        else -> {
                            toFlowThrowable(
                                TokenTypeInvalidException(
                                    aid,
                                    TokenType.getString(*tokenPolicy)
                                )
                            )
                        }
                    }
                }
            }
        }
        accountApi = AccountApi(accountId, restProvider)
        audioApi = AudioApi(accountId, restProvider)
        boardApi = BoardApi(accountId, restProvider)
        commentsApi = CommentsApi(accountId, restProvider)
        databaseApi = DatabaseApi(accountId, restProvider)
        docsApi = DocsApi(accountId, restProvider)
        faveApi = FaveApi(accountId, restProvider)
        friendsApi = FriendsApi(accountId, restProvider)
        groupsApi = GroupsApi(accountId, restProvider)
        likesApi = LikesApi(accountId, restProvider)
        messagesApi = MessagesApi(accountId, restProvider)
        newsfeedApi = NewsfeedApi(accountId, restProvider)
        notificationsApi = NotificationsApi(accountId, restProvider)
        pagesApi = PagesApi(accountId, restProvider)
        photosApi = PhotosApi(accountId, restProvider)
        pollsApi = PollsApi(accountId, restProvider)
        statusApi = StatusApi(accountId, restProvider)
        storeApi = StoreApi(accountId, restProvider)
        usersApi = UsersApi(accountId, restProvider)
        utilsApi = UtilsApi(accountId, restProvider)
        videoApi = VideoApi(accountId, restProvider)
        wallApi = WallApi(accountId, restProvider)
        storiesApi = StoriesShortVideosApi(accountId, restProvider)
        otherApi = OtherApi(accountId, provider)
    }
}