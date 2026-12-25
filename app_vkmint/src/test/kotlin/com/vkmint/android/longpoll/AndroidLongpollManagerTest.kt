package com.vkmint.android.longpoll

import com.vkmint.android.api.model.longpoll.AddMessageUpdate
import com.vkmint.android.api.model.longpoll.ReactionMessageChangeUpdate
import org.junit.Assert.assertEquals
import org.junit.Test

class AndroidLongpollManagerTest {
    private fun msg(peerId: Long, cmId: Int) = AddMessageUpdate().apply {
        this.peerId = peerId
        this.cmId = cmId
    }

    private fun reaction(peerId: Long, cmId: Int) = ReactionMessageChangeUpdate(
        event_type_of_reaction = 1,
        peerId = peerId,
        cmId = cmId,
        myReaction = 0,
        myReactionChanged = false,
        arrayReactionList = ArrayList()
    )

    @Test
    fun removeReactionMessageDuplicates_removesOnlyMatchingPeerAndCmId() {
        val messages = mutableListOf(
            msg(peerId = 100L, cmId = 1),
            msg(peerId = 100L, cmId = 2),
            msg(peerId = 200L, cmId = 1),
            msg(peerId = 100L, cmId = 3)
        )
        val reactions = listOf(
            reaction(peerId = 100L, cmId = 1),
            reaction(peerId = 100L, cmId = 3),
            reaction(peerId = 999L, cmId = 2)
        )

        AndroidLongpollManager.removeReactionMessageDuplicates(messages, reactions)

        assertEquals(2, messages.size)
        assertEquals(listOf(100L to 2, 200L to 1), messages.map { it.peerId to it.cmId })
    }

    @Test
    fun removeReactionMessageDuplicates_handlesAllRemovedWithoutIndexErrors() {
        val messages = mutableListOf(
            msg(peerId = 10L, cmId = 5),
            msg(peerId = 10L, cmId = 6)
        )
        val reactions = listOf(
            reaction(peerId = 10L, cmId = 5),
            reaction(peerId = 10L, cmId = 6)
        )

        AndroidLongpollManager.removeReactionMessageDuplicates(messages, reactions)

        assertEquals(0, messages.size)
    }
}
