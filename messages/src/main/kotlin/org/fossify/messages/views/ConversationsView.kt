package org.fossify.messages.views

import android.annotation.SuppressLint
import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.text.TextUtils
import android.util.AttributeSet
import androidx.coordinatorlayout.widget.CoordinatorLayout
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beGoneIf
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.fadeIn
import org.fossify.commons.extensions.formatDateOrTime
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getMyContactsCursor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.underlineText
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.helpers.LOWER_ALPHA
import org.fossify.commons.helpers.MyContactsContentProvider
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.PERMISSION_READ_SMS
import org.fossify.commons.helpers.PERMISSION_SEND_SMS
import org.fossify.commons.helpers.SHORT_ANIMATION_DURATION
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.isQPlus
import org.fossify.messages.R
import org.fossify.messages.activities.NewConversationActivity
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.activities.ThreadActivity
import org.fossify.messages.adapters.ConversationsAdapter
import org.fossify.messages.adapters.SearchResultsAdapter
import org.fossify.messages.databinding.MessagesViewConversationsBinding
import org.fossify.messages.extensions.checkAndDeleteOldRecycleBinMessages
import org.fossify.messages.extensions.clearAllMessagesIfNeeded
import org.fossify.messages.extensions.clearExpiredScheduledMessages
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.conversationsDB
import org.fossify.messages.extensions.getConversations
import org.fossify.messages.extensions.getMessages
import org.fossify.messages.extensions.insertOrUpdateConversation
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.helpers.SEARCHED_MESSAGE_ID
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.THREAD_TITLE
import org.fossify.messages.models.Conversation
import org.fossify.messages.models.Events
import org.fossify.messages.models.Message
import org.fossify.messages.models.SearchResult
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * Plenty Talk's Messages tab. This is Fossify Messages' main screen (its MainActivity) as a view, so it
 * can sit in a tab under Talk's shared top bar. The loading, caching and search logic is Messages' own,
 * moved here unchanged apart from:
 *  - not being the default messaging app no longer closes the app: the tab says so and offers a button
 *  - the tab only starts loading when it is first shown ([start]), so opening Talk on Calls doesn't ask
 *    for messaging permissions
 */
class ConversationsView(context: Context, attributeSet: AttributeSet) : CoordinatorLayout(context, attributeSet) {
    private lateinit var binding: MessagesViewConversationsBinding
    private var activity: SimpleActivity? = null
    private var started = false
    private var loaded = false
    private var searchOpen = false
    private var lastSearchedText = ""
    private var storedTextColor = 0
    private var storedFontSize = 0

    /** Called by Talk with the number of unread conversations, for the tab badge. */
    var onUnreadCountChanged: ((Int) -> Unit)? = null

    override fun onFinishInflate() {
        super.onFinishInflate()
        binding = MessagesViewConversationsBinding.bind(this)
    }

    fun setupView(activity: SimpleActivity) {
        this.activity = activity
        binding.notDefaultButton.setOnClickListener { askToBeDefault() }
        binding.noConversationsPlaceholder2.setOnClickListener { launchNewConversation() }
        binding.conversationsFab.setOnClickListener { launchNewConversation() }
        setupColors()
    }

    /** First time the tab is shown: check Talk can text, then load. Safe to call more than once. */
    fun start() {
        val activity = activity ?: return
        if (started) {
            return
        }

        started = true
        activity.checkAndDeleteOldRecycleBinMessages()
        activity.clearAllMessagesIfNeeded {
            checkDefault()
        }
    }

    fun onResume() {
        val activity = activity ?: return
        setupColors()
        if (!loaded) {
            // the person may have come back from making Talk their messaging app in Android's settings
            if (started && isDefaultSmsApp()) {
                askPermissions()
            }
            return
        }

        getOrCreateConversationsAdapter().apply {
            if (storedTextColor != activity.getProperTextColor()) {
                updateTextColor(activity.getProperTextColor())
            }

            if (storedFontSize != activity.config.fontSize) {
                updateFontSize()
            }

            updateDrafts()
        }
    }

    fun onPause() {
        val activity = activity ?: return
        storedTextColor = activity.getProperTextColor()
        storedFontSize = activity.config.fontSize
    }

    fun onDestroy() {
        try {
            EventBus.getDefault().unregister(this)
        } catch (_: Exception) {
        }
    }

    fun onActivityResult(requestCode: Int, resultCode: Int) {
        if (requestCode == REQUEST_DEFAULT_SMS && resultCode == Activity.RESULT_OK) {
            askPermissions()
        } else if (requestCode == REQUEST_DEFAULT_SMS) {
            // Plenty: Android 13 and later say no to apps not from an app store until restricted settings are allowed
            activity?.let { org.plentysoftware.ui.DefaultAppGuide.afterAsking(it, org.plentysoftware.ui.DefaultAppGuide.TEXTS) }
        }
    }

    fun finishActMode() {
        (binding.conversationsList.adapter as? ConversationsAdapter)?.finishActMode()
    }

    fun setupColors() {
        val activity = activity ?: return
        activity.updateTextColors(this)
        binding.searchHolder.setBackgroundColor(activity.getProperBackgroundColor())
        val primary = activity.getProperPrimaryColor()
        binding.noConversationsPlaceholder2.setTextColor(primary)
        binding.noConversationsPlaceholder2.underlineText()
        binding.conversationsFastscroller.updateColors(primary)
        binding.conversationsProgressBar.setIndicatorColor(primary)
        binding.conversationsProgressBar.trackColor = primary.adjustAlpha(LOWER_ALPHA)
        binding.notDefaultButton.setBackgroundColor(primary)
        binding.notDefaultButton.setTextColor(primary.getContrastColor())
    }

    // ------------------------------------------------------------------ default messaging app

    private fun isDefaultSmsApp(): Boolean {
        val activity = activity ?: return false
        return if (isQPlus()) {
            val roleManager = activity.getSystemService(RoleManager::class.java)
            roleManager?.isRoleAvailable(RoleManager.ROLE_SMS) == true && roleManager.isRoleHeld(RoleManager.ROLE_SMS)
        } else {
            Telephony.Sms.getDefaultSmsPackage(activity) == activity.packageName
        }
    }

    private fun checkDefault() {
        if (isDefaultSmsApp()) {
            askPermissions()
        } else {
            showNotDefault(true)
        }
    }

    private fun askToBeDefault() {
        val activity = activity ?: return
        val intent = if (isQPlus()) {
            val roleManager = activity.getSystemService(RoleManager::class.java)
            if (roleManager?.isRoleAvailable(RoleManager.ROLE_SMS) != true) {
                activity.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                return
            }
            roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
        } else {
            Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, activity.packageName)
        }

        try {
            activity.startActivityForResult(intent, REQUEST_DEFAULT_SMS)
        } catch (_: Exception) {
            activity.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
    }

    private fun showNotDefault(show: Boolean, permissionsMissing: Boolean = false) {
        binding.notDefaultHolder.beVisibleIf(show)
        binding.mainNestedScrollview.beGoneIf(show)
        binding.conversationsFab.beGoneIf(show)
        if (show) {
            binding.notDefaultText.setText(
                if (permissionsMissing) R.string.plenty_messages_permission_text else R.string.plenty_messages_not_default_text
            )
            binding.notDefaultButton.setOnClickListener {
                if (permissionsMissing) askPermissions() else askToBeDefault()
            }
        }
    }

    // while SEND_SMS and READ_SMS permissions are mandatory, READ_CONTACTS is optional.
    // If we don't have it, we just won't be able to show the contact name in some cases
    private fun askPermissions() {
        val activity = activity ?: return
        activity.handlePermission(PERMISSION_READ_SMS) { readSms ->
            if (!readSms) {
                showNotDefault(true, permissionsMissing = true)
                return@handlePermission
            }

            activity.handlePermission(PERMISSION_SEND_SMS) { sendSms ->
                if (!sendSms) {
                    showNotDefault(true, permissionsMissing = true)
                    return@handlePermission
                }

                activity.handlePermission(PERMISSION_READ_CONTACTS) {
                    activity.handleNotificationPermission { }
                    showNotDefault(false)
                    initMessenger()
                    try {
                        EventBus.getDefault().register(this)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun initMessenger() {
        val activity = activity ?: return
        loaded = true
        binding.conversationsFab.beVisible()
        storedTextColor = activity.getProperTextColor()
        storedFontSize = activity.config.fontSize
        getCachedConversations()
    }

    // ------------------------------------------------------------------ Messages' loading, unchanged

    private fun getCachedConversations() {
        val activity = activity ?: return
        ensureBackgroundThread {
            val conversations = try {
                activity.conversationsDB.getNonArchived().toMutableList() as ArrayList<Conversation>
            } catch (_: Exception) {
                ArrayList()
            }

            val archived = try {
                activity.conversationsDB.getAllArchived()
            } catch (_: Exception) {
                listOf()
            }

            activity.runOnUiThread {
                setupConversations(conversations, cached = true)
                getNewConversations((conversations + archived).toMutableList() as ArrayList<Conversation>)
            }
            conversations.forEach {
                activity.clearExpiredScheduledMessages(it.threadId)
            }
        }
    }

    private fun getNewConversations(cachedConversations: ArrayList<Conversation>) {
        val activity = activity ?: return
        val privateCursor = activity.getMyContactsCursor(favoritesOnly = false, withPhoneNumbersOnly = true)
        ensureBackgroundThread {
            val privateContacts = MyContactsContentProvider.getSimpleContacts(activity, privateCursor)
            val conversations = activity.getConversations(privateContacts = privateContacts)

            conversations.forEach { clonedConversation ->
                val threadIds = cachedConversations.map { it.threadId }
                if (!threadIds.contains(clonedConversation.threadId)) {
                    activity.conversationsDB.insertOrUpdate(clonedConversation)
                    cachedConversations.add(clonedConversation)
                }
            }

            cachedConversations.forEach { cachedConversation ->
                val threadId = cachedConversation.threadId

                val isTemporaryThread = cachedConversation.isScheduled
                val isConversationDeleted = !conversations.map { it.threadId }.contains(threadId)
                if (isConversationDeleted && !isTemporaryThread) {
                    activity.conversationsDB.deleteThreadId(threadId)
                }

                val newConversation = conversations.find { it.phoneNumber == cachedConversation.phoneNumber }
                if (isTemporaryThread && newConversation != null) {
                    // delete the original temporary thread and move any scheduled messages to the new thread
                    activity.conversationsDB.deleteThreadId(threadId)
                    activity.messagesDB.getScheduledThreadMessages(threadId).forEach { message ->
                        activity.messagesDB.insertOrUpdate(message.copy(threadId = newConversation.threadId))
                    }
                    activity.insertOrUpdateConversation(newConversation, cachedConversation)
                }
            }

            cachedConversations.forEach { cachedConv ->
                val conv = conversations.find {
                    it.threadId == cachedConv.threadId && !Conversation.areContentsTheSame(old = cachedConv, new = it)
                }
                if (conv != null) {
                    activity.insertOrUpdateConversation(conv)
                }
            }

            val allConversations = activity.conversationsDB.getNonArchived() as ArrayList<Conversation>
            activity.runOnUiThread {
                setupConversations(allConversations)
            }

            if (activity.config.appRunCount == 1) {
                conversations.map { it.threadId }.forEach { threadId ->
                    val messages = activity.getMessages(threadId, includeScheduledMessages = false)
                    messages.chunked(30).forEach { currentMessages ->
                        activity.messagesDB.insertMessages(*currentMessages.toTypedArray())
                    }
                }
            }
        }
    }

    private fun getOrCreateConversationsAdapter(): ConversationsAdapter {
        val activity = activity!!
        var currAdapter = binding.conversationsList.adapter
        if (currAdapter == null) {
            activity.hideKeyboard()
            currAdapter = ConversationsAdapter(
                activity = activity,
                recyclerView = binding.conversationsList,
                onRefresh = { notifyDatasetChanged() },
                itemClick = { handleConversationClick(it) }
            )

            binding.conversationsList.adapter = currAdapter
            if (activity.areSystemAnimationsEnabled) {
                binding.conversationsList.scheduleLayoutAnimation()
            }
        }
        return currAdapter as ConversationsAdapter
    }

    private fun setupConversations(conversations: ArrayList<Conversation>, cached: Boolean = false) {
        val activity = activity ?: return
        val sortedConversations = conversations
            .sortedWith(
                compareByDescending<Conversation> {
                    activity.config.pinnedConversations.contains(it.threadId.toString())
                }.thenByDescending { it.date }
            ).toMutableList() as ArrayList<Conversation>

        if (cached && activity.config.appRunCount == 1) {
            // there are no cached conversations on the first run so we show the
            // loading placeholder and progress until we are done loading from telephony
            showOrHideProgress(conversations.isEmpty())
        } else {
            showOrHideProgress(false)
            showOrHidePlaceholder(conversations.isEmpty())
        }

        onUnreadCountChanged?.invoke(conversations.count { !it.read })

        try {
            getOrCreateConversationsAdapter().apply {
                updateConversations(sortedConversations) {
                    if (!cached) {
                        showOrHidePlaceholder(currentList.isEmpty())
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun showOrHideProgress(show: Boolean) {
        if (show) {
            binding.conversationsProgressBar.show()
            binding.noConversationsPlaceholder.beVisible()
            binding.noConversationsPlaceholder.text = context.getString(R.string.loading_messages)
        } else {
            binding.conversationsProgressBar.hide()
            binding.noConversationsPlaceholder.beGone()
        }
    }

    private fun showOrHidePlaceholder(show: Boolean) {
        binding.conversationsFastscroller.beGoneIf(show)
        binding.noConversationsPlaceholder.beVisibleIf(show)
        binding.noConversationsPlaceholder.text = context.getString(R.string.no_conversations_found)
        binding.noConversationsPlaceholder2.beVisibleIf(show)
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun notifyDatasetChanged() {
        getOrCreateConversationsAdapter().notifyDataSetChanged()
    }

    private fun handleConversationClick(any: Any) {
        val activity = activity ?: return
        Intent(activity, ThreadActivity::class.java).apply {
            val conversation = any as Conversation
            putExtra(THREAD_ID, conversation.threadId)
            putExtra(THREAD_TITLE, conversation.title)
            activity.startActivity(this)
        }
    }

    fun launchNewConversation() {
        val activity = activity ?: return
        activity.hideKeyboard()
        activity.startActivity(Intent(activity, NewConversationActivity::class.java))
    }

    // ------------------------------------------------------------------ search

    fun onSearchQueryChanged(text: String) {
        if (!loaded) {
            return
        }

        if (text.isNotEmpty()) {
            searchOpen = true
            if (binding.searchHolder.alpha < 1f) {
                binding.searchHolder.fadeIn()
            }
            searchTextChanged(text)
        } else {
            onSearchClosed()
        }
    }

    fun onSearchClosed() {
        if (!searchOpen) {
            return
        }

        searchOpen = false
        binding.searchHolder.animate()
            .alpha(0f)
            .setDuration(SHORT_ANIMATION_DURATION)
            .withEndAction {
                binding.searchHolder.beGone()
                lastSearchedText = ""
            }.start()
    }

    private fun searchTextChanged(text: String) {
        val activity = activity ?: return
        lastSearchedText = text
        binding.searchPlaceholder2.beGoneIf(text.length >= 2)
        if (text.length >= 2) {
            ensureBackgroundThread {
                val searchQuery = "%$text%"
                val messages = activity.messagesDB.getMessagesWithText(searchQuery)
                val conversations = activity.conversationsDB.getConversationsWithText(searchQuery)
                if (text == lastSearchedText) {
                    showSearchResults(messages, conversations, text)
                }
            }
        } else {
            binding.searchPlaceholder.beVisible()
            binding.searchResultsList.beGone()
        }
    }

    private fun showSearchResults(messages: List<Message>, conversations: List<Conversation>, searchedText: String) {
        val activity = activity ?: return
        val searchResults = ArrayList<SearchResult>()
        conversations.forEach { conversation ->
            val date = (conversation.date * 1000L).formatDateOrTime(context = activity, hideTimeOnOtherDays = true, showCurrentYear = true)
            searchResults.add(
                SearchResult(
                    messageId = -1,
                    title = conversation.title,
                    snippet = conversation.phoneNumber,
                    date = date,
                    threadId = conversation.threadId,
                    photoUri = conversation.photoUri
                )
            )
        }

        messages.sortedByDescending { it.id }.forEach { message ->
            var recipient = message.senderName
            if (recipient.isEmpty() && message.participants.isNotEmpty()) {
                recipient = TextUtils.join(", ", message.participants.map { it.name })
            }

            val date = (message.date * 1000L).formatDateOrTime(context = activity, hideTimeOnOtherDays = true, showCurrentYear = true)
            searchResults.add(
                SearchResult(
                    messageId = message.id,
                    title = recipient,
                    snippet = message.body,
                    date = date,
                    threadId = message.threadId,
                    photoUri = message.senderPhotoUri
                )
            )
        }

        activity.runOnUiThread {
            binding.searchResultsList.beVisibleIf(searchResults.isNotEmpty())
            binding.searchPlaceholder.beVisibleIf(searchResults.isEmpty())

            val currAdapter = binding.searchResultsList.adapter
            if (currAdapter == null) {
                SearchResultsAdapter(activity, searchResults, binding.searchResultsList, searchedText) {
                    activity.hideKeyboard()
                    Intent(activity, ThreadActivity::class.java).apply {
                        putExtra(THREAD_ID, (it as SearchResult).threadId)
                        putExtra(THREAD_TITLE, it.title)
                        putExtra(SEARCHED_MESSAGE_ID, it.messageId)
                        activity.startActivity(this)
                    }
                }.apply {
                    binding.searchResultsList.adapter = this
                }
            } else {
                (currAdapter as SearchResultsAdapter).updateItems(searchResults, searchedText)
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun refreshConversations(@Suppress("unused") event: Events.RefreshConversations) {
        if (loaded) {
            getCachedConversations()
        }
    }

    companion object {
        const val REQUEST_DEFAULT_SMS = 4701
    }
}
