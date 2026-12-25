package com.vkmint.android.fragment.search.messagessearch

import android.os.Bundle
import com.vkmint.android.Includes
import com.vkmint.android.domain.FetchMode
import com.vkmint.android.domain.Repository.messages
import com.vkmint.android.domain.interfaces.IMessagesRepository
import com.vkmint.android.fragment.search.abssearch.AbsSearchPresenter
import com.vkmint.android.fragment.search.criteria.MessageSearchCriteria
import com.vkmint.android.fragment.search.nextfrom.IntNextFrom
import com.vkmint.android.fragment.search.options.SimpleDateOption
import com.vkmint.common.getParcelableCompat
import com.vkmint.android.media.voice.IVoicePlayer
import com.vkmint.android.model.Message
import com.vkmint.android.model.Peer
import com.vkmint.android.model.VoiceMessage
import com.vkmint.android.settings.Settings
import com.vkmint.common.trimmedNonNullNoEmpty
import com.vkmint.android.util.Lookup
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.hiddenIO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MessagesSearchPresenter(
    accountId: Long,
    criteria: MessageSearchCriteria?,
    savedInstanceState: Bundle?
) : AbsSearchPresenter<IMessagesSearchView, MessageSearchCriteria, Message, IntNextFrom>(
    accountId,
    criteria,
    savedInstanceState
), IVoicePlayer.IPlayerStatusListener {
    private var mVoicePlayer: IVoicePlayer? = null
    private var mVoiceMessageLookup: Lookup?
    private val messagesInteractor: IMessagesRepository = messages
    override val initialNextFrom: IntNextFrom
        get() = IntNextFrom(0)

    override fun readParcelSaved(savedInstanceState: Bundle, key: String): MessageSearchCriteria? {
        return savedInstanceState.getParcelableCompat(key)
    }

    private fun syncVoiceLookupState() {
        val needLookup = mVoicePlayer?.isSupposedToPlay == true && guiIsReady
        if (needLookup) {
            mVoiceMessageLookup?.start()
        } else {
            mVoiceMessageLookup?.stop()
        }
    }

    override fun onPlayerStatusChange(status: Int) {
        //val voiceMessageId = mVoicePlayer.getPlayingVoiceId()
    }

    override fun onDestroyed() {
        super.onDestroyed()
        mVoicePlayer?.setCallback(null)
        mVoicePlayer?.release()
        mVoicePlayer = null
        mVoiceMessageLookup?.stop()
        mVoiceMessageLookup?.setCallback(null)
        mVoiceMessageLookup = null
    }

    private fun createVoicePlayer() {
        mVoicePlayer = Includes.voicePlayerFactory.createPlayer()
        mVoicePlayer?.setCallback(this)
    }

    override fun isAtLast(startFrom: IntNextFrom): Boolean {
        return startFrom.offset == 0
    }

    override fun doSearch(
        accountId: Long,
        criteria: MessageSearchCriteria,
        startFrom: IntNextFrom
    ): Flow<Pair<List<Message>, IntNextFrom>> {
        val offset = startFrom.offset
        val endDate =
            criteria.findOptionByKey<SimpleDateOption>(MessageSearchCriteria.KEY_END_TIME)?.timeUnix
        var dateString: String? = null
        if (endDate != null) {
            dateString = Instant.ofEpochSecond(endDate)
                .atZone(ZoneId.systemDefault())
                .format(SEARCH_DATE_FORMAT.withLocale(Utils.appLocale))
        }
        return messagesInteractor
            .searchMessages(
                accountId,
                criteria.peerId,
                dateString,
                COUNT,
                offset,
                criteria.query
            )
            .map { messages -> Pair(messages, IntNextFrom(offset + COUNT)) }
    }

    override fun instantiateEmptyCriteria(): MessageSearchCriteria {
        return MessageSearchCriteria("")
    }

    override fun canSearch(criteria: MessageSearchCriteria?): Boolean {
        return criteria?.query.trimmedNonNullNoEmpty()
    }

    fun fireMessageLongClick(message: Message) {
        appendJob(
            messagesInteractor.getConversationByIdSingle(
                accountId, message.peerId,
                FetchMode.NET
            ).fromIOToMain({
                view?.goToPeerLookup(
                    accountId,
                    Peer(message.peerId).setTitle(it.title).setAvaUrl(it.imageUrl)
                )
            }, { showError(it) })
        )
    }

    fun fireMessageClick(message: Message) {
        view?.goToMessagesLookup(
            accountId,
            message.peerId,
            message.cmId
        )
    }

    @Suppress("UNUSED_PARAMETER")
    fun fireVoicePlayButtonClick(
        voiceHolderId: Int,
        voiceMessageId: Int,
        peerId: Long,
        cmId: Int,
        voiceMessage: VoiceMessage
    ) {
        val player = mVoicePlayer ?: return
        try {
            val messageChanged = player.toggle(voiceMessageId, voiceMessage)
            if (messageChanged) {
                if (!voiceMessage.was_listened) {
                    if (!Utils.isHiddenCurrent && Settings.get().main().isMarkListenedVoice) {
                        appendJob(
                            messages.markAsListened(accountId, peerId, cmId)
                                .fromIOToMain {
                                    voiceMessage.setWasListened(true)
                                    resolveVoiceMessagePlayingState()
                                }
                        )
                    }
                }
                resolveVoiceMessagePlayingState()
            } else {
                val paused = !player.isSupposedToPlay
                val progress = player.progress
                val duration = player.duration
                val isSpeed = player.isPlaybackSpeed
                view?.bindVoiceHolderById(
                    voiceHolderId,
                    true,
                    paused,
                    progress,
                    duration,
                    false,
                    isSpeed
                )
            }
        } catch (_: Exception) {
        }
        syncVoiceLookupState()
    }

    fun fireVoicePlaybackSpeed() {
        mVoicePlayer?.togglePlaybackSpeed()
    }

    fun firePlayPositionChanged(position: Long) {
        mVoicePlayer?.setPlayPositionChanged(position)
    }

    fun fireVoiceHolderCreated(voiceMessageId: Int, voiceHolderId: Int) {
        val player = mVoicePlayer ?: return
        val currentVoiceId = player.playingVoiceId
        val play = currentVoiceId != null && currentVoiceId == voiceMessageId
        val paused = play && !player.isSupposedToPlay
        val isSpeed = player.isPlaybackSpeed
        view?.bindVoiceHolderById(
            voiceHolderId,
            play,
            paused,
            player.progress,
            player.duration,
            false,
            isSpeed
        )
    }

    fun fireTranscript(voiceMessageId: String?, peerId: Long, cmId: Int) {
        appendJob(
            messages.recogniseAudioMessage(accountId, voiceMessageId, cmId, peerId)
                .hiddenIO()
        )
    }

    internal fun resolveVoiceMessagePlayingState(anim: Boolean = false) {
        val player = mVoicePlayer ?: return
        val voiceMessageId = player.playingVoiceId
        if (voiceMessageId == null) {
            view?.disableVoicePlaying()
        } else {
            val progress = player.progress
            val duration = player.duration
            val paused = !player.isSupposedToPlay
            val isSpeed = player.isPlaybackSpeed

            view?.configNowVoiceMessagePlaying(
                voiceMessageId,
                progress,
                duration,
                paused,
                anim,
                isSpeed
            )
        }
    }

    fun refreshReactionsIfNeed() {
        if (Utils.needReloadReactionAssets(accountId)) {
            appendJob(messages.getReactionsAssets(accountId).fromIOToMain({
                if (Utils.getReactionsAssets()[accountId] == null) {
                    Utils.getReactionsAssets()[accountId] = HashMap()
                } else {
                    Utils.getReactionsAssets()[accountId]?.clear()
                }
                for (i in it) {
                    Utils.getReactionsAssets()[accountId]?.set(i.reaction_id, i)
                }
                view?.refetchReactionCache(accountId)
            }, {
                Settings.get().main().del_last_reaction_assets_sync(accountId)
                Utils.clearReactionAssets(accountId)
                if (Settings.get().main().isDeveloper_mode) {
                    showError(it)
                }
            }))
        }
    }

    companion object {
        private const val COUNT = 50
        private val SEARCH_DATE_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("ddMMyyyy")
    }

    init {
        createVoicePlayer()
        mVoiceMessageLookup = Lookup(500)
        mVoiceMessageLookup?.setCallback(object : Lookup.Callback {
            override fun onIterated() {
                resolveVoiceMessagePlayingState(true)
            }
        })
        if (canSearch(criteria)) {
            doSearch()
        }
        refreshReactionsIfNeed()
    }
}