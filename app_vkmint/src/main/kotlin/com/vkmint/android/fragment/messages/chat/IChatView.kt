package com.vkmint.android.fragment.messages.chat

import android.net.Uri
import androidx.annotation.StringRes
import com.vkmint.android.fragment.base.core.IErrorView
import com.vkmint.android.fragment.base.core.IToastView
import com.vkmint.android.fragment.messages.IBasicMessageListView
import com.vkmint.android.model.AttachmentEntry
import com.vkmint.android.model.Keyboard
import com.vkmint.android.model.LoadMoreState
import com.vkmint.android.model.Message
import com.vkmint.android.model.ModelsBundle
import com.vkmint.android.model.Owner
import com.vkmint.android.model.Peer
import com.vkmint.android.model.Sticker
import com.vkmint.android.model.TypingMessageOrUploadingInConversation
import com.vkmint.android.upload.UploadDestination

interface IChatView : IBasicMessageListView, IErrorView, IToastView {
    fun setupLoadUpHeaderState(@LoadMoreState state: Int)
    fun displayDraftMessageAttachmentsCount(count: Int)
    fun displayDraftMessageText(text: String?)
    fun appendMessageText(text: String?)
    fun displayToolbarTitle(text: String?)
    fun displayToolbarAvatar(peer: Peer?)
    fun displayToolbarSubtitle(text: String?)
    fun displayTypingMessageOrUploading(typingMessageOrUploadingInConversation: TypingMessageOrUploadingInConversation)
    fun hideTypingMessageOrUploading()
    fun displayTypingMessageOrUploading(owner: Owner, count: Int, action: Int)
    fun requestRecordPermissions()
    fun displayRecordingDuration(time: Long)
    fun doCloseAfterSend()
    fun scrollToUnread(position: Int, loading: Boolean)

    fun setupPrimaryButtonAsEditing(canSave: Boolean)
    fun setupPrimaryButtonAsRecording()
    fun setupPrimaryButtonAsRegular(canSend: Boolean, canStartRecording: Boolean)

    fun displayPinnedMessage(pinned: Message?, canChange: Boolean)
    fun hideInputView()

    fun goToMessageAttachmentsEditor(
        accountId: Long, messageOwnerId: Long, destination: UploadDestination,
        text: String?, attachments: ModelsBundle?, isGroupChat: Boolean
    )

    fun showErrorSendDialog(message: Message)

    fun configOptionMenu(
        canLeaveChat: Boolean,
        canChangeTitle: Boolean,
        canShowMembers: Boolean,
        chronoVisible: Boolean,
        profileVisible: Boolean,
        inviteLink: Boolean
    )

    fun goToSearchMessage(accountId: Long, peer: Peer)
    fun showImageSizeSelectDialog(streams: List<Uri>)

    fun resetUploadImages()
    fun resetInputAttachments()
    fun notifyChatResume(accountId: Long, peerId: Long, title: String?, image: String?)
    fun goToConversationAttachments(accountId: Long, peerId: Long)
    fun goToChatMembers(accountId: Long, chatId: Long)
    fun showChatMembers(accountId: Long, chatId: Long)
    fun showChatTitleChangeDialog(initialValue: String?)
    fun showUserWall(accountId: Long, peerId: Long)
    fun forwardMessagesToAnotherConversation(messages: ArrayList<Message>, accountId: Long)
    fun displayForwardTypeSelectDialog(messages: ArrayList<Message>)
    fun setEmptyTextVisible(visible: Boolean)
    fun setupRecordPauseButton(isRecording: Boolean)
    fun showEditAttachmentsDialog(attachments: MutableList<AttachmentEntry>, isGroupChat: Boolean)

    fun displayEditingMessage(message: Message?)
    fun goToMessageEdit(accountId: Long, message: Message)

    fun notifyEditAttachmentChanged(index: Int)
    fun notifyEditAttachmentRemoved(index: Int)
    fun startImagesSelection(accountId: Long, ownerId: Long)
    fun notifyEditAttachmentsAdded(position: Int, size: Int)
    fun notifyEditUploadProgressUpdate(id: Int, progress: Int)
    fun startVideoSelection(accountId: Long, ownerId: Long)
    fun startAudioSelection(accountId: Long)
    fun startDocSelection(accountId: Long)
    fun startCamera(fileUri: Uri)
    fun showDeleteForAllDialog(
        removeAllIds: ArrayList<Message>,
        editRemoveAllIds: ArrayList<Message>
    )

    fun scrollTo(position: Int)
    fun showSnackbar(@StringRes res: Int, isLong: Boolean)
    fun goToMessagesLookup(accountId: Long, peerId: Long, cmId: Int, message: Message)
    fun goToUnreadMessages(
        accountId: Long,
        cmId: Int,
        incoming: Int,
        outgoing: Int,
        unreadCount: Int,
        peer: Peer
    )

    fun convertToKeyboard(keyboard: Keyboard?)

    fun updateStickers(items: List<Sticker>)
    fun copyToClipBoard(link: String)

    fun openPollCreationWindow(accountId: Long, ownerId: Long)

    fun setupKeepScreenOn(keep: Boolean)
    fun showReactedPeers(
        accountId: Long,
        reactionId: Int?,
        cmId: Int,
        peerId: Long
    )
}
