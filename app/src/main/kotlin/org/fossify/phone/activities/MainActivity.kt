package org.fossify.phone.activities

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.os.Handler
import android.provider.Settings
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.viewpager.widget.ViewPager
import com.google.android.material.snackbar.Snackbar
import org.fossify.commons.dialogs.ChangeViewTypeDialog
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.dialogs.PermissionRequiredDialog
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.extensions.*
import org.fossify.commons.helpers.*
import org.fossify.commons.models.FAQItem
import org.fossify.commons.models.RadioItem
import org.fossify.commons.models.contacts.Contact
import org.fossify.phone.BuildConfig
import org.fossify.phone.R
import org.fossify.phone.adapters.ViewPagerAdapter
import org.fossify.phone.databinding.ActivityMainBinding
import org.fossify.phone.dialogs.ChangeSortingDialog
import org.fossify.phone.dialogs.FilterContactSourcesDialog
import org.fossify.phone.extensions.clearMissedCalls
import org.fossify.phone.extensions.config
import org.fossify.phone.extensions.handleFullScreenNotificationsPermission
import org.fossify.phone.extensions.launchCreateNewContactIntent
import org.plentysoftware.talk.TalkTab
import org.plentysoftware.talk.settings.TalkSettingsActivity
import org.plentysoftware.talk.talkConfig
import org.plentysoftware.talk.home.NeedsYouView
import org.plentysoftware.talk.home.TalkPins
import org.plentysoftware.ui.DefaultAppGuide
import org.plentysoftware.ui.PlentyBottomBar
import org.plentysoftware.ui.PlentyPins
import org.plentysoftware.ui.PlentyTopBar
import org.plentysoftware.ui.PlentyUi
import android.view.View
import android.widget.LinearLayout
import org.plentysoftware.talk.texting.Texting
import org.fossify.phone.fragments.ContactsFragment
import org.fossify.phone.fragments.FavoritesFragment
import org.fossify.phone.fragments.MyViewPagerFragment
import org.fossify.phone.fragments.RecentsFragment
import org.fossify.phone.helpers.OPEN_DIAL_PAD_AT_LAUNCH
import org.fossify.phone.helpers.RecentsHelper
import org.fossify.phone.helpers.tabsList
import org.fossify.phone.models.Events
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class MainActivity : SimpleActivity() {
    override var isSearchBarEnabled = false

    private val binding by viewBinding(ActivityMainBinding::inflate)

    private var launchedDialer = false
    // read in onCreate: settings can't be read before the screen is set up
    private var tabs = listOf<TalkTab>()
    private var storedFontSize = 0
    private var storedStartNameWithSurname = false
    var cachedContacts = ArrayList<Contact>()

    // Plenty's top and bottom bars, pinned people and Needs you
    private lateinit var topBar: PlentyTopBar
    private lateinit var bottomBar: PlentyBottomBar
    private lateinit var pins: TalkPins
    private lateinit var barPins: PlentyPins
    private val pagePins = HashMap<TalkTab, PlentyPins>()
    private var needsYou: NeedsYouView? = null
    private var query = ""

    private var waitingForWelcome = false

    /** Asks for what the app needs to work: to be the phone app (Talk, Phone) or the contacts permission. */
    private fun firstChecks() {
        if (!org.plentysoftware.talk.Flavour.calls) {
            // Plenty Messages and Plenty Contacts don't make calls: never ask to be the phone app
            checkContactPermissions()
        } else if (isDefaultDialer()) {
            checkContactPermissions()

            if (!config.wasOverlaySnackbarConfirmed && !Settings.canDrawOverlays(this)) {
                val snackbar = Snackbar.make(
                    binding.mainHolder,
                    R.string.allow_displaying_over_other_apps,
                    Snackbar.LENGTH_INDEFINITE
                ).setAction(R.string.ok) {
                    config.wasOverlaySnackbarConfirmed = true
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                }

                snackbar.setBackgroundTint(getProperBackgroundColor().darkenColor())
                snackbar.setTextColor(getProperTextColor())
                snackbar.setActionTextColor(getProperTextColor())
                snackbar.show()
            }

            handleFullScreenNotificationsPermission { granted ->
                if (!granted) {
                    toast(org.fossify.commons.R.string.notifications_disabled)
                }
            }
        } else {
            launchSetDefaultDialerIntent()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tabs = talkConfig.shownTabs
        setContentView(binding.root)
        appLaunched(BuildConfig.APPLICATION_ID)
        setupBars()

        EventBus.getDefault().register(this)
        launchedDialer = savedInstanceState?.getBoolean(OPEN_DIAL_PAD_AT_LAUNCH) ?: false

        // The first time: welcome, privacy, backup and server screens first; asking to be the phone app waits.
        if (org.plentysoftware.welcome.PlentyWelcome.maybeShow(this)) {
            waitingForWelcome = true
        } else {
            firstChecks()
        }

        if (org.plentysoftware.talk.Flavour.calls && isQPlus() && (config.blockUnknownNumbers || config.blockHiddenNumbers)) {
            setDefaultCallerIdApp()
        }

        Contact.sorting = config.sorting
    }

    override fun onResume() {
        super.onResume()
        // Plenty Talk and Plenty Contacts: once, how to make this the app that opens contact cards (Android has no
        // default contacts app setting). Talk only offers it once it's the phone app, so the two don't pile up.
        if (!waitingForWelcome && org.plentysoftware.welcome.PlentyWelcome.done(this) &&
            (org.plentysoftware.talk.Flavour.NAME == "contacts" || (org.plentysoftware.talk.Flavour.NAME == "talk" && isDefaultDialer()))
        ) {
            org.plentysoftware.ui.DefaultAppGuide.offerOnce(this, org.plentysoftware.ui.DefaultAppGuide.CONTACTS)
        }
        if (waitingForWelcome && org.plentysoftware.welcome.PlentyWelcome.done(this)) {
            waitingForWelcome = false
            firstChecks()
        }
        if (tabs != talkConfig.shownTabs) {
            // tabs were turned on or off in settings
            recreate()
            return
        }
        // Plenty Connect: send what changed, at most every 15 minutes
        org.plentysoftware.talk.TalkSync.maybeSync(this)
        org.plentysoftware.talk.TalkBackup.maybeDaily(this)
        colourBars()

        updateTextColors(binding.mainHolder)
        getAllFragments().forEach {
            it?.setupColors(getProperTextColor(), getProperPrimaryColor(), getProperPrimaryColor())
        }
        getConversationsView()?.onResume()
        // texting may have been turned on or off while away: the Messages tab's buttons follow
        if (getCurrentTab() == TalkTab.MESSAGES) tabChanged()

        val configStartNameWithSurname = config.startNameWithSurname
        if (storedStartNameWithSurname != configStartNameWithSurname) {
            getContactsFragment()?.startNameWithSurnameChanged(configStartNameWithSurname)
            storedStartNameWithSurname = config.startNameWithSurname
        }

        if (!topBar.isSearching) {
            refreshItems(true)
        }

        val configFontSize = config.fontSize
        if (storedFontSize != configFontSize) {
            getAllFragments().forEach {
                it?.fontSizeChanged()
            }
        }

        checkShortcuts()
        Handler().postDelayed({
            getRecentsFragment()?.refreshItems()
        }, 2000)
    }

    override fun onPause() {
        super.onPause()
        getConversationsView()?.onPause()
        talkConfig.lastTab = getCurrentTab()
        storedStartNameWithSurname = config.startNameWithSurname
        config.lastUsedViewPagerPage = binding.viewPager.currentItem
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        super.onActivityResult(requestCode, resultCode, resultData)
        // the app can work without being the default phone app too
        getConversationsView()?.onActivityResult(requestCode, resultCode)
        if (requestCode == REQUEST_CODE_SET_DEFAULT_DIALER) {
            checkContactPermissions()
            // Android 15 says no to apps not from an app store until restricted settings are allowed
            if (resultCode != Activity.RESULT_OK) DefaultAppGuide.afterAsking(this, DefaultAppGuide.PHONE)
        } else if (requestCode == REQUEST_CODE_SET_DEFAULT_CALLER_ID && resultCode != Activity.RESULT_OK) {
            toast(R.string.must_make_default_caller_id_app, length = Toast.LENGTH_LONG)
            baseConfig.blockUnknownNumbers = false
            baseConfig.blockHiddenNumbers = false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(OPEN_DIAL_PAD_AT_LAUNCH, launchedDialer)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshItems()
    }

    override fun onBackPressedCompat(): Boolean {
        return if (topBar.isSearching) {
            topBar.clearSearch()
            true
        } else {
            false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        getConversationsView()?.onDestroy()
        EventBus.getDefault().unregister(this)
    }

    // ------------------------------------------------------------------ the bars

    private fun setupBars() {
        pins = TalkPins(this)
        topBar = PlentyTopBar(this)
        binding.mainTop.addView(topBar)
        topBar.enableSearch(getString(tabs.first().searchHint)) { text ->
            query = text
            searchCurrentTab(text)
        }
        barPins = PlentyPins(this, onBar = true).apply { setPadding(0, PlentyUi.dp(context, 4), 0, 0) }
        topBar.slot.addView(barPins)
        wirePins(barPins, TalkPins.Mode.CALL)

        bottomBar = PlentyBottomBar(this)
        binding.mainBottom.addView(bottomBar)
        bottomBar.setTabs(tabs.map { PlentyBottomBar.Tab(it.name, it.icon, getString(it.label)) })
        bottomBar.visibility = if (tabs.size > 1) View.VISIBLE else View.GONE
        // with no bottom bar (Plenty Contacts), keep the list clear of the phone's navigation bar
        if (tabs.size <= 1) setupEdgeToEdge(padBottomSystem = listOf(binding.mainHolder))
        bottomBar.onSelect = { id -> TalkTab.valueOf(id).let { binding.viewPager.currentItem = tabs.indexOf(it) } }
        // tapping the open tab again goes back to the top
        bottomBar.onReselect = { firstList(binding.viewPager.findViewWithTag<View>(null) ?: binding.viewPager)?.smoothScrollToPosition(0) }
        PlentyUi.placeFab(binding.mainDialpadButton, bottomBar)
        tabChanged()
    }

    private fun firstList(view: View): androidx.recyclerview.widget.RecyclerView? {
        val page = (0 until binding.viewPager.childCount).map { binding.viewPager.getChildAt(it) }
            .firstOrNull { binding.viewPager.adapter?.isViewFromObject(it, it) == true && it.isShown && it.left == binding.viewPager.scrollX } ?: view
        fun find(v: View): androidx.recyclerview.widget.RecyclerView? = when (v) {
            is androidx.recyclerview.widget.RecyclerView -> if (v.isShown) v else null
            is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
            else -> null
        }
        return find(page)
    }

    private fun wirePins(view: PlentyPins, mode: TalkPins.Mode) {
        view.onTap = { pin -> pins.contact(pin)?.let { pins.tap(it, mode) } }
        view.onHold = { pin -> pins.contact(pin)?.let { c -> pins.menu(c, view) { showPins() } } }
    }

    /** The header above a tab's list: pinned people on the page's own background, then Needs you on Calls. */
    fun headerFor(tab: TalkTab): View? {
        val pinsView = PlentyPins(this, onBar = false).apply {
            setPadding(PlentyUi.dp(context, 8), PlentyUi.dp(context, 8), PlentyUi.dp(context, 8), 0)
            pagePins[tab] = this
            wirePins(this, when (tab) {
                TalkTab.CALLS -> TalkPins.Mode.CALL
                TalkTab.MESSAGES -> TalkPins.Mode.TEXT
                else -> TalkPins.Mode.OPEN
            })
        }
        if (tab != TalkTab.CALLS) return pinsView
        return android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            addView(pinsView)
            addView(NeedsYouView(this@MainActivity).also { needsYou = it })
        }
    }

    private fun showPins() {
        val list = pins.asPins()
        val add = getString(R.string.talk_add_pin)
        val onAdd = { pins.add(binding.root) { showPins() } }
        // pinned people sit at the top of every tab, on the page's own background (not in the top bar)
        barPins.visibility = View.GONE
        pagePins.values.forEach { it.show(list, add, onAdd) }
        pagePins.values.forEach { if (topBar.isSearching) it.visibility = View.GONE }
    }

    private fun colourBars() {
        topBar.colour()
        bottomBar.colour()
        binding.root.setBackgroundColor(getProperBackgroundColor())
        val bar = org.plentysoftware.theme.PlentyTheme.shownBarColor(this)
        window.setStatusBarAppearance(bar)
        window.setNavigationBarAppearance(if (bottomBar.visibility == View.VISIBLE) bar else getProperBackgroundColor())
        val button = org.plentysoftware.theme.PlentyTheme.buttonColor(this)
        binding.mainDialpadButton.backgroundTintList = android.content.res.ColorStateList.valueOf(button)
        binding.mainDialpadButton.imageTintList = android.content.res.ColorStateList.valueOf(org.plentysoftware.theme.PlentyTheme.onColor(button))
        showPins()
    }

    /** The title, actions, search hint and + button follow the open tab. */
    private fun tabChanged() {
        val tab = getCurrentTab()
        topBar.setTitle(getString(tab.label))
        topBar.searchField?.hint = getString(tab.searchHint)
        topBar.searchField?.contentDescription = getString(tab.searchHint)
        topBar.clearActions()
        if (tab == TalkTab.CALLS || tab == TalkTab.CONTACTS) {
            topBar.addAction(org.fossify.commons.R.drawable.plenty_ic_filter, getString(R.string.talk_filter)) { showFilterDialog() }
        }
        if (tab == TalkTab.CONTACTS) {
            topBar.addAction(org.fossify.commons.R.drawable.plenty_ic_sort, getString(R.string.talk_sort)) { showSortingDialog(showCustomSorting = false) }
        }
        // Messages: Archive and Recycle bin are buttons of their own, not a menu with one thing in it, and only while
        // Talk is the phone's texting app (otherwise the tab only asks to turn texting on, and there's nothing in them)
        val texting = tab == TalkTab.MESSAGES && Texting.isDefaultTexting(this)
        if (texting && Texting.archiveAvailable(this)) {
            topBar.addAction(org.fossify.commons.R.drawable.plenty_ic_archive, getString(R.string.talk_archived)) { Texting.openArchived(this) }
        }
        if (texting && Texting.recycleBinOn(this)) {
            topBar.addAction(org.fossify.commons.R.drawable.plenty_ic_bin, getString(R.string.talk_recycle_bin)) { Texting.openRecycleBin(this) }
        }
        topBar.addAction(org.fossify.commons.R.drawable.ic_settings_cog_vector, getString(R.string.talk_settings_button)) { launchSettings() }

        val fab = binding.mainDialpadButton
        when (tab) {
            TalkTab.CALLS -> {
                fab.beVisibleIf(org.plentysoftware.talk.Flavour.calls)
                fab.setImageResource(R.drawable.ic_dialpad_vector)
                fab.contentDescription = getString(R.string.dialpad)
                fab.setOnClickListener { launchDialpad() }
            }
            // Messages has its own + button (new message) inside the tab
            TalkTab.MESSAGES -> fab.beGone()
            TalkTab.CONTACTS -> {
                fab.beVisible()
                fab.setImageResource(org.fossify.commons.R.drawable.ic_plus_vector)
                fab.contentDescription = getString(R.string.talk_new_contact)
                fab.setOnClickListener { launchCreateNewContactIntent() }
            }
        }
        // buttons are filled with the accent exactly as chosen, the icon in black or white
        val buttonColour = org.plentysoftware.theme.PlentyTheme.buttonColor(this)
        fab.backgroundTintList = android.content.res.ColorStateList.valueOf(buttonColour)
        fab.imageTintList = android.content.res.ColorStateList.valueOf(org.plentysoftware.theme.PlentyTheme.onColor(buttonColour))
        if (bottomBar.selected != tab.name) bottomBar.select(tab.name)
        showPins()
    }

    private fun checkContactPermissions() {
        handlePermission(PERMISSION_READ_CONTACTS) {
            initFragments()
            pins.load { showPins() }
        }
    }

    @SuppressLint("NewApi")
    private fun checkShortcuts() {
        val appIconColor = config.appIconColor
        if (org.plentysoftware.talk.Flavour.calls && isNougatMR1Plus() && config.lastHandledShortcutColor != appIconColor) {
            val launchDialpad = getLaunchDialpadShortcut(appIconColor)

            try {
                shortcutManager.dynamicShortcuts = listOf(launchDialpad)
                config.lastHandledShortcutColor = appIconColor
            } catch (ignored: Exception) {
            }
        }
    }

    @SuppressLint("NewApi")
    private fun getLaunchDialpadShortcut(appIconColor: Int): ShortcutInfo {
        val newEvent = getString(R.string.dialpad)
        val drawable = resources.getDrawable(R.drawable.shortcut_dialpad)
        (drawable as LayerDrawable).findDrawableByLayerId(R.id.shortcut_dialpad_background).applyColorFilter(appIconColor)
        val bmp = drawable.convertToBitmap()

        val intent = Intent(this, DialpadActivity::class.java)
        intent.action = Intent.ACTION_VIEW
        return ShortcutInfo.Builder(this, "launch_dialpad")
            .setShortLabel(newEvent)
            .setLongLabel(newEvent)
            .setIcon(Icon.createWithBitmap(bmp))
            .setIntent(intent)
            .build()
    }

    private fun initFragments() {
        binding.viewPager.offscreenPageLimit = (tabs.size - 1).coerceAtLeast(1)
        binding.viewPager.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrollStateChanged(state: Int) {}

            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}

            override fun onPageSelected(position: Int) {
                getAllFragments().forEach {
                    it?.finishActMode()
                }
                getConversationsView()?.finishActMode()
                when (tabs[position]) {
                    TalkTab.MESSAGES -> getConversationsView()?.start()
                    TalkTab.CALLS -> clearMissedCalls()
                    else -> {}
                }
                if (query.isNotEmpty()) topBar.clearSearch()
                tabChanged()
            }
        })

        binding.viewPager.onGlobalLayout {
            Handler().postDelayed({
                // open Calls if we got here by tapping a missed call notification
                val start = talkConfig.startTab ?: talkConfig.lastTab
                val wantedTab = if (intent.action == Intent.ACTION_VIEW && TalkTab.CALLS in tabs) TalkTab.CALLS else start
                selectTab(if (wantedTab in tabs) wantedTab else tabs.first())
            }, 100L)
        }

        if (org.plentysoftware.talk.Flavour.calls && config.openDialPadAtLaunch && !launchedDialer) {
            launchDialpad()
            launchedDialer = true
        }
        storedStartNameWithSurname = config.startNameWithSurname
    }

    private fun selectTab(tab: TalkTab) {
        if (tab !in tabs) return
        binding.viewPager.currentItem = tabs.indexOf(tab)
        tabChanged()
    }

    private fun searchCurrentTab(text: String) {
        when (getCurrentTab()) {
            TalkTab.MESSAGES -> if (text.isEmpty()) getConversationsView()?.onSearchClosed() else getConversationsView()?.onSearchQueryChanged(text)
            else -> getCurrentFragment()?.onSearchQueryChanged(text)
        }
        // while searching, pinned people and Needs you step aside
        needsYou?.let { if (text.isNotEmpty()) it.visibility = View.GONE else it.refresh() }
        showPins()
    }

    private fun updateUnreadBadge(count: Int) {
        bottomBar.setBadge(TalkTab.MESSAGES.name, count)
    }

    private fun refreshItems(openLastTab: Boolean = false) {
        if (isDestroyed || isFinishing) {
            return
        }

        binding.apply {
            if (viewPager.adapter == null) {
                viewPager.adapter = ViewPagerAdapter(this@MainActivity, tabs)
                viewPager.currentItem = if (openLastTab) config.lastUsedViewPagerPage.coerceIn(0, tabs.lastIndex) else 0
                viewPager.onGlobalLayout {
                    refreshFragments()
                }
            } else {
                refreshFragments()
            }
        }
    }

    private fun launchDialpad() {
        Intent(applicationContext, DialpadActivity::class.java).apply {
            startActivity(this)
        }
    }

    fun refreshFragments() {
        cacheContacts()
        getContactsFragment()?.refreshItems()
        getRecentsFragment()?.refreshItems()
        needsYou?.refresh()
        pins.load { showPins() }
        getConversationsView()?.apply {
            if (onUnreadCountChanged == null) {
                onUnreadCountChanged = { updateUnreadBadge(it) }
            }
        }
    }

    /** The Calls and Contacts tabs (Fossify Phone's own fragments). */
    private fun getAllFragments(): ArrayList<MyViewPagerFragment<*>?> = arrayListOf(getRecentsFragment(), getContactsFragment())

    private fun getCurrentTab(): TalkTab = tabs.getOrElse(binding.viewPager.currentItem) { tabs.first() }

    private fun getCurrentFragment(): MyViewPagerFragment<*>? = when (getCurrentTab()) {
        TalkTab.CALLS -> getRecentsFragment()
        TalkTab.CONTACTS -> getContactsFragment()
        else -> null
    }

    private fun getContactsFragment(): ContactsFragment? = findViewById(R.id.contacts_fragment)

    private fun getRecentsFragment(): RecentsFragment? = findViewById(R.id.recents_fragment)

    private fun getConversationsView() = Texting.tab(binding.root)

    private fun launchSettings() {
        hideKeyboard()
        startActivity(Intent(applicationContext, TalkSettingsActivity::class.java))
    }

    private fun showSortingDialog(showCustomSorting: Boolean) {
        ChangeSortingDialog(this, showCustomSorting) {
            getContactsFragment()?.refreshItems {
                if (query.isNotEmpty()) getCurrentFragment()?.onSearchQueryChanged(query)
            }
        }
    }

    private fun showFilterDialog() {
        FilterContactSourcesDialog(this) {
            getContactsFragment()?.refreshItems {
                if (query.isNotEmpty()) getCurrentFragment()?.onSearchQueryChanged(query)
            }
            getRecentsFragment()?.refreshItems {
                if (query.isNotEmpty()) getCurrentFragment()?.onSearchQueryChanged(query)
            }
        }
    }

    fun cacheContacts() {
        val privateCursor = getMyContactsCursor(favoritesOnly = false, withPhoneNumbersOnly = true)
        ContactsHelper(this).getContacts(getAll = true, showOnlyContactsWithNumbers = true) { contacts ->
            if (SMT_PRIVATE !in config.ignoredContactSources) {
                val privateContacts = MyContactsContentProvider.getContacts(this, privateCursor)
                if (privateContacts.isNotEmpty()) {
                    contacts.addAll(privateContacts)
                    contacts.sort()
                }
            }

            try {
                cachedContacts.clear()
                cachedContacts.addAll(contacts)
            } catch (ignored: Exception) {
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun refreshCallLog(event: Events.RefreshCallLog) {
        getRecentsFragment()?.refreshItems()
        needsYou?.refresh()
    }
}
